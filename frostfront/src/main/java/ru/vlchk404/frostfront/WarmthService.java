package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerRespawnEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player warmth: state, damage, effects and the action-bar HUD.
 * Ticked once a second; every climate probe is done once per player per tick.
 */
public final class WarmthService implements Listener {

    public static final class PState {
        double warmth = 100.0;
        int wetTicks = 0;
        int frostDamageTicks = 0;
        long lastDamageMs = 0;
        double lastAir = 0;
        double lastEff = 0;
        double lastClothes = 0;
        double lastHeat = 0;
        boolean sheltered = false;
        boolean roofed = false;
        String effectKey = "";
        boolean handsCold = false;
        Location lastLoc = null;
        double moveSpeed = 0; // blocks per second, smoothed
        int breathCounter = 0;
    }

    /** Everything the climate tells us about a player's spot, sampled once per tick. */
    private record Env(double air, double heat, boolean sheltered, boolean roofed,
                       double depth, double oasis, double nearby) {
    }

    private static final double FIRE_HEAT = 3.0;

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final Climate climate;
    private final Clothing clothing;
    private final Cutscene cutscene;
    private final HandWarmer handWarmer;
    private final HearthMagic hearthMagic;
    private final Map<UUID, PState> states = new ConcurrentHashMap<>();
    private int secondCounter = 0;

    public WarmthService(JavaPlugin plugin, Config cfg, FrostFrontState state, Climate climate,
                         Clothing clothing, Cutscene cutscene, HandWarmer handWarmer, HearthMagic hearthMagic) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.climate = climate;
        this.clothing = clothing;
        this.cutscene = cutscene;
        this.handWarmer = handWarmer;
        this.hearthMagic = hearthMagic;
    }

    public int secondCounter() { return secondCounter; }

    public PState stateOf(Player p) {
        return states.computeIfAbsent(p.getUniqueId(), k -> newState());
    }

    public void reset(Player p) {
        states.put(p.getUniqueId(), newState());
    }

    private PState newState() {
        PState s = new PState();
        s.warmth = cfg.startWarmth;
        return s;
    }

    // ---- perception ----

    private Env env(Player p) {
        World w = p.getWorld();
        Location loc = p.getLocation();
        Climate.Shelter shelter = climate.shelter(w, loc);
        return new Env(
                climate.airTemp(w, loc, FrostLevel.of(state.effectiveLevel())),
                climate.heatFromBlocks(w, loc),
                shelter.sheltered(),
                shelter.roofed(),
                climate.depthBonus(loc),
                state.oasisBonus(w, loc),
                nearbyPlayersWarmth(p));
    }

    /** Clothing warmth on the four armour slots plus held items, reduced when wet. */
    private double clothesWarmth(Player p, PState s) {
        double w = clothing.warmthOf(p) + clothing.heldWarmth(p);
        return s.wetTicks > 0 ? w * cfg.wetClothesFactor : w;
    }

    /** Effective felt temperature: air + wind + clothes + heat − wet. */
    private double feltTemp(PState s, Env e, double clothes) {
        double wind = e.sheltered() ? 0 : FrostLevel.of(state.effectiveLevel()).wind;
        double wet = s.wetTicks > 0 ? cfg.wetPenalty : 0;
        double room = e.sheltered() ? cfg.roomBonus : 0;
        return e.air() + wind + clothes + e.heat() + e.nearby() + wet + room + e.depth() + e.oasis();
    }

    /** Warmth from items held by other players within the configured radius (closer = stronger). */
    public double nearbyPlayersWarmth(Player self) {
        if (!cfg.nearbyHeldEnabled) return 0;
        double best = 0;
        var loc = self.getLocation();
        for (Player other : Bukkit.getOnlinePlayers()) {
            if (other == self || !other.getWorld().equals(self.getWorld())) continue;
            double dist = other.getLocation().distance(loc);
            if (dist > cfg.nearbyHeldRadius) continue;
            double w = nearbyHeldItemWarmth(other);
            if (w <= 0) continue;
            double k = 1.0 - dist / cfg.nearbyHeldRadius; // 1 at 0 blocks, 0 at edge
            double val = w * (cfg.nearbyHeldFalloff + (1.0 - cfg.nearbyHeldFalloff) * k);
            if (val > best) best = val;
        }
        return best;
    }

    private double nearbyHeldItemWarmth(Player p) {
        double best = 0;
        for (ItemStack it : new ItemStack[]{p.getInventory().getItemInMainHand(), p.getInventory().getItemInOffHand()}) {
            if (it == null || it.getType().isAir()) continue;
            if (!cfg.nearbyHeldIncludeWarmer && clothing.isHandWarmer(it)) continue;
            best = Math.max(best, clothing.itemHeldWarmth(it));
        }
        return best;
    }

    // ---- tick ----

    public void tick() {
        secondCounter++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isOnline() || p.isDead()) continue;
            PState s = stateOf(p);
            Env e = env(p);

            // Wetness: water, or rain in a warm-enough biome while exposed to the sky.
            // (Snow in cold biomes does not soak the player; drying is twice as fast by a fire.)
            if (p.isInWater() || rainWets(p, e)) {
                s.wetTicks = cfg.wetSeconds * 20;
            } else if (s.wetTicks > 0) {
                s.wetTicks = Math.max(0, s.wetTicks - (e.heat() >= FIRE_HEAT ? 40 : 20));
            }

            double clothes = clothesWarmth(p, s);
            double eff = feltTemp(s, e, clothes);

            s.sheltered = e.sheltered();
            s.roofed = e.roofed();
            s.lastAir = e.air();
            s.lastEff = eff;
            s.lastClothes = clothes;
            s.lastHeat = e.heat();

            // Movement (blocks per second), smoothed.
            if (s.lastLoc != null && s.lastLoc.getWorld() == p.getWorld()) {
                double d = s.lastLoc.distance(p.getLocation());
                s.moveSpeed = s.moveSpeed * 0.5 + Math.min(d, 15) * 0.5;
            }
            s.lastLoc = p.getLocation();

            handWarmer.tick(p, e.heat());

            boolean fullFlame = clothing.isFullFlame(p);
            int lvl = Math.max(0, Math.min(5, state.effectiveLevel()));
            s.warmth = WarmthMath.nextWarmth(cfg, s.warmth, lvl, eff, clothes, e.heat(), e.sheltered(),
                    e.depth(), fullFlame, p.isSprinting(), s.moveSpeed > 0.5,
                    cfg.elytraEnabled && p.isGliding());

            // Hearth charm: when warmth would hit zero, spend a charge instead of freezing.
            if (s.warmth <= 0 && hearthMagic.trySave(p)) {
                s.warmth = cfg.charmRestore;
            }

            // Hands freeze at high frost levels without a charged warmer, unless standing by a fire.
            boolean hasWarmer = handWarmer.hasActive(p);
            s.handsCold = lvl >= cfg.handsFromLevel && !hasWarmer
                    && (!cfg.handsOnlyWhenCold || e.heat() < FIRE_HEAT);

            applyEffects(p, s);
            sendHud(p, s);
            breath(p, s, eff);
        }
    }

    private boolean rainWets(Player p, Env e) {
        if (!p.getWorld().hasStorm() || e.roofed()) return false;
        try {
            // rain (not snow) only falls in biomes warmer than 0.15
            return p.getWorld().getHighestBlockAt(p.getLocation()).getTemperature() > 0.15;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean hasColdEffects(String key) {
        return key.equals("hypo") || key.equals("frost") || key.equals("dead");
    }

    private void applyEffects(Player p, PState s) {
        double w = s.warmth;
        String key = w >= cfg.chilly ? "" : w >= cfg.hypothermia ? "chilly"
                : w >= cfg.frostbite ? "hypo" : w > cfg.dead ? "frost" : "dead";

        if (!key.equals(s.effectKey)) {
            String old = s.effectKey;
            s.effectKey = key;
            if (hasColdEffects(old) && !hasColdEffects(key)) {
                p.removePotionEffect(PotionEffectType.SLOWNESS);
                p.removePotionEffect(PotionEffectType.MINING_FATIGUE);
            }
            switch (key) {
                case "hypo" -> {
                    p.sendMessage("§bТы переохладился. Найди тепло.");
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_FREEZE, 0.8f, 1.0f);
                }
                case "frost" -> p.sendMessage("§cОбморожение! Срочно к огню.");
                case "dead" -> p.sendMessage("§4Ты замёрз насмерть.");
                default -> { }
            }
        }

        // Re-apply every tick: a 3 s effect must not lapse while the stage holds.
        boolean freezing = key.equals("frost") || key.equals("dead");
        if (key.equals("hypo")) {
            applyPot(p, PotionEffectType.SLOWNESS, cfg.hypoSlow);
            applyPot(p, PotionEffectType.MINING_FATIGUE, cfg.hypoFatigue);
        } else if (freezing) {
            applyPot(p, PotionEffectType.SLOWNESS, cfg.frostSlow);
            applyPot(p, PotionEffectType.MINING_FATIGUE, cfg.frostFatigue);
        }

        if (freezing) {
            s.frostDamageTicks += 20; // tick() runs once a second
            if (s.frostDamageTicks >= cfg.frostDamageEvery) {
                s.frostDamageTicks = 0;
                double dmg = key.equals("dead") ? cfg.deadDamage : cfg.frostDamage;
                long now = System.currentTimeMillis();
                if (now - s.lastDamageMs > 500) {
                    s.lastDamageMs = now;
                    p.damage(dmg, DamageSource.builder(DamageType.FREEZE).build());
                }
            }
        } else {
            s.frostDamageTicks = 0;
        }

        if (s.handsCold) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 60,
                    cfg.handsFatigueAmplifier, true, false, true));
        }
    }

    private void applyPot(Player p, PotionEffectType type, int amp) {
        if (type == null) return;
        p.addPotionEffect(new PotionEffect(type, 60, Math.max(0, amp), true, false, true));
    }

    /** Breath vapour on cold air. */
    private void breath(Player p, PState s, double eff) {
        if (!cfg.breathEnabled || eff > cfg.breathMinTemp) return;
        if (s.sheltered && eff > -10) return;
        s.breathCounter++;
        if (s.breathCounter < Math.max(1, cfg.breathInterval / 20)) return;
        s.breathCounter = 0;
        var eye = p.getEyeLocation();
        var at = eye.clone().add(eye.getDirection().multiply(0.5)).add(0, -0.25, 0);
        p.getWorld().spawnParticle(org.bukkit.Particle.WHITE_SMOKE, at, 2, 0.05, 0.05, 0.05, 0.01);
    }

    private void sendHud(Player p, PState s) {
        String bar = "§f" + fmt(s.lastAir) + "° §7| ощущ. " + colorFor(s.lastEff) + fmt(s.lastEff) + "° "
                + "§7| одежда §b+" + fmt(s.lastClothes) + "° §7| тепло " + warmthColor(s.warmth) + (int) Math.round(s.warmth);
        if (s.sheltered) bar += " §7| §aв укрытии";
        if (cfg.elytraEnabled && p.isGliding()) bar += " §7| §bэлитра: холод";
        if (s.wetTicks > 0) bar += " §7| §9мокрый";
        if (s.handsCold) bar += " §7| §cруки мёрзнут";
        switch (s.effectKey) {
            case "chilly" -> bar += " §7| §bзябко — к огню";
            case "hypo" -> bar += " §7| §cпереохлаждение";
            case "frost", "dead" -> bar += " §7| §4обморожение";
            default -> { }
        }
        double wc = warmestCharge(p);
        if (wc >= 0) bar += " §7| §6грелка " + (wc > 0 ? "§a" : "§c") + (int) Math.round(wc) + "%";
        p.sendActionBar(bar);
    }

    /** Charge of the best hand warmer the player carries in a working slot; -1 if none. */
    private double warmestCharge(Player p) {
        double best = -1;
        for (int slot : handWarmer.activeSlots(p)) {
            ItemStack it = p.getInventory().getItem(slot);
            if (handWarmer.isWarmer(it)) {
                best = Math.max(best, handWarmer.chargeOf(it));
            }
        }
        return best;
    }

    private String colorFor(double t) {
        if (t >= 0) return "§a";
        if (t >= -8) return "§e";
        if (t >= -15) return "§c";
        return "§4";
    }

    private String warmthColor(double w) {
        if (w > 70) return "§a";
        if (w > 40) return "§e";
        if (w > 15) return "§c";
        return "§4";
    }

    private String fmt(double v) {
        return String.valueOf(Math.round(v));
    }

    // ---- listeners ----

    @EventHandler(priority = EventPriority.MONITOR)
    public void onConsume(PlayerItemConsumeEvent e) {
        Player p = e.getPlayer();
        PState s = stateOf(p);
        ItemStack item = e.getItem();
        if (item == null) return;
        Double bonus = cfg.hotFood.get(item.getType().name());
        if (bonus != null) {
            s.warmth = Math.min(100.0, s.warmth + bonus);
            p.sendMessage("§6Горячая еда: тепло +" + bonus.intValue());
            p.playSound(p.getLocation(), Sound.ENTITY_GENERIC_EAT, 0.8f, 1.0f);
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent e) {
        states.computeIfAbsent(e.getPlayer().getUniqueId(), k -> newState());
    }

    @EventHandler
    public void onRespawn(PlayerRespawnEvent e) {
        // Without this a player who froze to death would wake up at 0 warmth and die again.
        reset(e.getPlayer());
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        states.remove(e.getPlayer().getUniqueId());
    }
}
