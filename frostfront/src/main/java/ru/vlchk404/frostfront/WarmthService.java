package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerItemConsumeEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player warmth: state, damage, effects. Ticked once a second.
 */
public final class WarmthService implements Listener {

    public static final class PState {
        double warmth = 100.0;
        int wetTicks = 0;
        int frostDamageTicks = 0;
        long lastDamageMs = 0;
        boolean wasInWater = false;
        double lastAir = 0;
        double lastEff = 0;
        double lastClothes = 0;
        double lastHeat = 0;
        boolean sheltered = false;
        boolean roofed = false;
        String effectKey = "";
        int messageCooldown = 0;
        boolean handsCold = false;
        Location lastLoc = null;
        double moveSpeed = 0; // blocks per second, smoothed
        int breathCounter = 0;
        boolean exhale = false;
    }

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
        return states.computeIfAbsent(p.getUniqueId(), k -> new PState());
    }

    public void reset(Player p) {
        PState s = new PState();
        s.warmth = cfg.startWarmth;
        states.put(p.getUniqueId(), s);
    }

    // ---- perception ----

    public double airTemp(Player p) {
        return climate.airTemp(p.getWorld(), p.getLocation(), FrostLevel.of(state.effectiveLevel()));
    }

    /** Clothing warmth on the four armour slots, reduced when wet. */
    public double clothesWarmth(Player p, PState s) {
        double w = clothing.warmthOf(p) + clothing.heldWarmth(p);
        if (s.wetTicks > 0) w *= cfg.wetClothesFactor;
        return w;
    }

    /** Effective felt temperature: air + wind + clothes + heat − wet. */
    public double feltTemp(Player p, PState s) {
        FrostLevel lvl = FrostLevel.of(state.effectiveLevel());
        double air = climate.airTemp(p.getWorld(), p.getLocation(), lvl);
        double wind = 0;
        boolean sheltered = climate.isSheltered(p.getWorld(), p.getLocation());
        if (!sheltered) wind = lvl.wind;
        double clothes = clothesWarmth(p, s);
        double heat = climate.heatFromBlocks(p.getWorld(), p.getLocation());
        double nearby = nearbyPlayersWarmth(p);
        // As in design: heat sources warm the felt temperature.
        double wet = s.wetTicks > 0 ? cfg.wetPenalty : 0;
        double room = sheltered ? cfg.roomBonus : 0;
        double depth = climate.depthBonus(p.getLocation());
        double oasis = state.oasisBonus(p.getWorld(), p.getLocation());
        return air + wind + clothes + heat + nearby + wet + room + depth + oasis;
    }

    public boolean isSheltered(Player p) {
        return climate.isSheltered(p.getWorld(), p.getLocation());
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
        ItemStack main = p.getInventory().getItemInMainHand();
        ItemStack off = p.getInventory().getItemInOffHand();
        double best = 0;
        for (ItemStack it : new ItemStack[]{main, off}) {
            if (it == null || it.getType().isAir()) continue;
            if (!cfg.nearbyHeldIncludeWarmer && clothing.isHandWarmer(it)) continue;
            double w = clothing.itemHeldWarmth(it);
            if (w > best) best = w;
        }
        return best;
    }

    // ---- tick ----

    public void tick() {
        secondCounter++;
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (!p.isOnline()) continue;
            PState s = stateOf(p);

            double heatBlocks = climate.heatFromBlocks(p.getWorld(), p.getLocation());
            // Wetness: water or rain on surface; dries twice as fast next to a fire.
            if (p.isInWater()) {
                s.wetTicks = cfg.wetSeconds * 20;
            } else if (s.wetTicks > 0) {
                s.wetTicks = Math.max(0, s.wetTicks - (heatBlocks >= 3.0 ? 40 : 20));
            }

            boolean sheltered = climate.isSheltered(p.getWorld(), p.getLocation());
            boolean roofed = climate.hasRoof(p.getWorld(), p.getLocation());
            double air = climate.airTemp(p.getWorld(), p.getLocation(), FrostLevel.of(state.effectiveLevel()));
            double clothes = clothesWarmth(p, s);
            double eff = feltTemp(p, s);
            double depth = climate.depthBonus(p.getLocation());

            s.sheltered = sheltered;
            s.roofed = roofed;
            s.lastAir = air;
            s.lastEff = eff;
            s.lastClothes = clothes;
            s.lastHeat = heatBlocks;

            // Movement (blocks per second), smoothed.
            if (s.lastLoc != null && s.lastLoc.getWorld() == p.getWorld()) {
                double d = s.lastLoc.distance(p.getLocation());
                s.moveSpeed = s.moveSpeed * 0.5 + Math.min(d, 15) * 0.5;
            }
            s.lastLoc = p.getLocation();

            // Hand warmer charge: drains when not at fire, recharges next to heat.
            handWarmer.tick(p, heatBlocks);

            // Warmth dynamics.
            boolean fullFlame = clothing.isFullFlame(p);
            int lvl = Math.max(0, Math.min(5, state.effectiveLevel()));
            if (heatBlocks >= 3.0) {
                // next to a fire: always warms up
                s.warmth = Math.min(100.0, s.warmth + cfg.warmFire);
            } else if (sheltered) {
                if (eff >= cfg.warmHysteresis) {
                    s.warmth = Math.min(100.0, s.warmth + cfg.warmShelter);
                } else {
                    double below = cfg.warmHysteresis - eff;
                    double rate = cfg.coolingPerDegree * 0.5;
                    if (depth > 0) rate *= 0.7;
                    s.warmth = Math.max(0.0, s.warmth - below * rate);
                }
            } else {
                // outdoors: always losing warmth at this frost level, faster when colder
                boolean protectedSet = fullFlame && lvl >= 4;
                if (!protectedSet) {
                    double drain = cfg.outsideDrain[lvl];
                    if (eff < -10) drain *= 1.0 + (-10 - eff) * cfg.lowTempDrainBoost;
                    // clothes slow the loss: 2% per degree, capped
                    double red = Math.min(cfg.clothingDrainReductionCap,
                            clothes * cfg.clothingDrainReductionPerDegree);
                    drain *= (1.0 - red);
                    // movement: running slows the chill, standing still speeds it up
                    if (p.isSprinting()) drain *= cfg.moveDrainSprint;
                    else if (s.moveSpeed > 0.5) drain *= cfg.moveDrainWalk;
                    else drain *= cfg.moveDrainStill;
                    // elytra: the faster you fly, the faster you freeze (and rockets cost gunpowder)
                    if (cfg.elytraEnabled && p.isGliding()) drain *= cfg.elytraGlideDrainMult;
                    s.warmth = Math.max(0.0, s.warmth - drain);
                } else if (eff >= cfg.warmHysteresis) {
                    s.warmth = Math.min(100.0, s.warmth + cfg.warmOutdoor);
                }
                // underground still softens the bite
                if (depth > 0 && !protectedSet) {
                    s.warmth = Math.min(100.0, s.warmth + 0.3);
                }
            }

            // Hearth charm: when warmth would hit zero, spend a charge instead of freezing.
            if (s.warmth <= 0 && hearthMagic.trySave(p)) {
                s.warmth = cfg.charmRestore;
            }

            // Hands: mining fatigue from level N if no charged hand warmer and it is cold
            boolean hasWarmer = handWarmer.hasActive(p);
            boolean handsColdNow = false;
            if (lvl >= cfg.handsFromLevel && !hasWarmer) {
                boolean coldEnough = !cfg.handsOnlyWhenCold || (heatBlocks < 3.0) || !sheltered;
                handsColdNow = coldEnough;
            }
            s.handsCold = handsColdNow;

            applyEffects(p, s);
            sendHud(p, s);
            breath(p, s, eff);
        }
    }

    private void applyEffects(Player p, PState s) {
        double w = s.warmth;
        String key;
        if (w >= cfg.chilly) key = "";
        else if (w >= cfg.hypothermia) key = "chilly";
        else if (w >= cfg.frostbite) key = "hypo";
        else if (w > cfg.dead) key = "frost";
        else key = "dead";

        if (!key.equals(s.effectKey)) {
            s.effectKey = key;
            switch (key) {
                case "chilly" -> { /* no effect, just message */ }
                case "hypo" -> {
                    applyPot(p, PotionEffectType.SLOWNESS, cfg.hypoSlow);
                    applyPot(p, PotionEffectType.MINING_FATIGUE, cfg.hypoFatigue);
                    p.sendMessage("§bТы переохладился. Найди тепло.");
                    p.playSound(p.getLocation(), Sound.ENTITY_PLAYER_HURT_FREEZE, 0.8f, 1.0f);
                }
                case "frost" -> {
                    applyPot(p, PotionEffectType.SLOWNESS, cfg.frostSlow);
                    applyPot(p, PotionEffectType.MINING_FATIGUE, cfg.frostFatigue);
                    p.sendMessage("§cОбморожение! Срочно к огню.");
                }
                case "dead" -> {
                    p.sendMessage("§4Ты замёрз насмерть.");
                }
                default -> { /* warmed up */ }
            }
        }

        if (key.equals("frost") || key.equals("dead")) {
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
            if (!key.equals("dead")) {
                p.removePotionEffect(PotionEffectType.SLOWNESS);
                p.removePotionEffect(PotionEffectType.MINING_FATIGUE);
            }
        }

        // Hand freezing: mining fatigue (separate from warmth-stage fatigue)
        if (s.handsCold) {
            p.addPotionEffect(new PotionEffect(PotionEffectType.MINING_FATIGUE, 60,
                    cfg.handsFatigueAmplifier, true, false, true));
            if (s.messageCooldown <= 0) {
                p.sendActionBar("§cРуки мёрзнут. Нужна грелка для рук.");
                s.messageCooldown = 10;
            }
        }
        if (s.messageCooldown > 0) s.messageCooldown--;
    }

    private void applyPot(Player p, PotionEffectType type, int amp) {
        if (type == null) return;
        p.addPotionEffect(new PotionEffect(type, 60, Math.max(0, amp), true, false, true));
    }

    /** Breath vapour on cold air, and a shiver message when getting chilly. */
    private void breath(Player p, PState s, double eff) {
        if (!cfg.breathEnabled) return;
        if (eff > cfg.breathMinTemp) return;
        if (s.sheltered && eff > -10) return;
        s.breathCounter++;
        if (s.breathCounter < Math.max(1, cfg.breathInterval / 20)) return;
        s.breathCounter = 0;
        var eye = p.getEyeLocation();
        var dir = eye.getDirection();
        var at = eye.clone().add(dir.multiply(0.5)).add(0, -0.25, 0);
        p.getWorld().spawnParticle(org.bukkit.Particle.WHITE_SMOKE, at, 2, 0.05, 0.05, 0.05, 0.01);
        if (s.effectKey.equals("chilly") && s.messageCooldown <= 0) {
            p.sendActionBar("§bЗябко... Найди тепло, пока не поздно.");
            s.messageCooldown = 8;
        }
    }

    private void sendHud(Player p, PState s) {
        FrostLevel lvl = FrostLevel.of(state.effectiveLevel());
        String bar = "§f" + fmt(s.lastAir) + "° §7| ощущ. " + colorFor(s.lastEff) + fmt(s.lastEff) + "° "
                + "§7| одежда §b+" + fmt(s.lastClothes) + "° §7| тепло " + warmthColor(s.warmth) + (int) Math.round(s.warmth);
        if (s.sheltered) bar += " §7| §aв укрытии";
        if (cfg.elytraEnabled && p.isGliding()) bar += " §7| §bэлитра: холод";
        if (s.wetTicks > 0) bar += " §7| §9мокрый";
        if (s.handsCold) bar += " §7| §cруки мёрзнут";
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
    public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
        Player p = e.getPlayer();
        states.computeIfAbsent(p.getUniqueId(), k -> {
            PState s = new PState();
            s.warmth = cfg.startWarmth;
            return s;
        });
    }

    @EventHandler
    public void onQuit(org.bukkit.event.player.PlayerQuitEvent e) {
        states.remove(e.getPlayer().getUniqueId());
    }
}
