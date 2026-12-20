package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Altars: an ancient hearth (crying obsidian on the bottom, a chiseled stone
 * brazier block, a nether-brick fence ring). Right-click the brazier with the
 * offering to perform a rite. Each rite works only at the frost level it needs
 * (lютый мороз "freezes open" the deep rite).
 *
 * A wrong offering does not fail silently: the altar throws a blast of frost
 * particles, damages the player and scatters the offering.
 */
public final class Altars implements Listener {

    public enum Rite {
        EMBER("ember", "Угольный обряд", 6, new ItemStack(Material.COAL, 4), new ItemStack(Material.CHARCOAL, 4), 1),
        SOUL("soul", "Обряд душ", 8, new ItemStack(Material.RESIN_CLUMP, 2), new ItemStack(Material.GLOWSTONE_DUST, 4), 2),
        ASH("ash", "Пепельный обряд", 10, new ItemStack(Material.BONE_MEAL, 4), new ItemStack(Material.GOLD_INGOT, 1), 3),
        DEEP("deep", "Глубинный обряд", 12, new ItemStack(Material.AMETHYST_SHARD, 2), new ItemStack(Material.NETHERITE_SCRAP, 1), 5);

        public final String id;
        public final String title;
        public final int cooldownSeconds;
        public final ItemStack offering;
        public final ItemStack result;
        public final int minLevel; // minimum frost level

        Rite(String id, String title, int cooldownSeconds, ItemStack offering, ItemStack result, int minLevel) {
            this.id = id;
            this.title = title;
            this.cooldownSeconds = cooldownSeconds;
            this.offering = offering;
            this.result = result;
            this.minLevel = minLevel;
        }
    }

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final Items items;
    private final Map<UUID, Long> lastRite = new HashMap<>();
    private final Map<UUID, Long> lastFail = new HashMap<>();
    private static final long FAIL_COOLDOWN_MS = 3000;

    public Altars(JavaPlugin plugin, Config cfg, FrostFrontState state, Items items) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        var b = e.getClickedBlock();
        if (b == null) return;
        // Altar core: chiseled stone bricks with crying obsidian below and nether brick fence around
        if (b.getType() != Material.CHISELED_STONE_BRICKS) return;
        if (!isAltar(b.getLocation())) return;

        Player p = e.getPlayer();
        e.setCancelled(true);
        ItemStack hand = e.getItem();

        // which rite is the hand item? (or nearest altar if empty hand)
        Rite rite = riteFor(hand);
        if (rite == null) {
            // no offering: tell what the altar wants, depending on level
            p.sendMessage("§7Алтарь ждёт подношения. Доступные обряды при этом холоде:");
            for (Rite r : Rite.values()) {
                if (r.minLevel <= state.effectiveLevel()) {
                    p.sendMessage("  §b" + r.title + "§7: " + r.offering.getAmount() + "× " + r.offering.getType().name().toLowerCase());
                }
            }
            p.playSound(b.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 0.6f, 0.8f);
            return;
        }

        // cooldown per player
        long now = System.currentTimeMillis();
        Long last = lastRite.get(p.getUniqueId());
        if (last != null && now - last < rite.cooldownSeconds * 1000L) {
            long left = (rite.cooldownSeconds * 1000L - (now - last)) / 1000L + 1;
            p.sendMessage("§cАлтарь остывает: подожди ещё " + left + " с.");
            return;
        }

        // wrong temperature: a failed rite (rate-limited so it cannot be spammed)
        if (state.effectiveLevel() < rite.minLevel) {
            if (now - lastFail.getOrDefault(p.getUniqueId(), 0L) < FAIL_COOLDOWN_MS) return;
            lastFail.put(p.getUniqueId(), now);
            fail(p, b.getLocation(), rite);
            return;
        }

        // offer
        if (p.getInventory().containsAtLeast(rite.offering, rite.offering.getAmount())) {
            p.getInventory().removeItem(rite.offering.clone());
            var left = p.getInventory().addItem(rite.result.clone());
            for (ItemStack rest : left.values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), rest);
            }
            lastRite.put(p.getUniqueId(), now);
            succeed(p, b.getLocation(), rite);
        } else {
            p.sendMessage("§cНужно: " + rite.offering.getAmount() + "× " + rite.offering.getType().name().toLowerCase());
            if (now - lastFail.getOrDefault(p.getUniqueId(), 0L) < FAIL_COOLDOWN_MS) return;
            lastFail.put(p.getUniqueId(), now);
            fail(p, b.getLocation(), rite);
        }
    }

    private Rite riteFor(ItemStack hand) {
        if (hand == null || hand.getType().isAir()) return null;
        for (Rite r : Rite.values()) {
            if (r.offering.getType() == hand.getType()) return r;
        }
        return null;
    }

    private boolean isAltar(Location loc) {
        return isRing(loc) && loc.clone().subtract(0, 1, 0).getBlock().getType() == Material.CRYING_OBSIDIAN
                && loc.clone().add(0, 1, 0).getBlock().getType() == Material.AIR
                && loc.clone().add(0, 2, 0).getBlock().getType() == Material.AIR;
    }

    private boolean isRing(Location loc) {
        int[][] d = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] v : d) {
            Material m = loc.clone().add(v[0], 0, v[1]).getBlock().getType();
            if (m != Material.NETHER_BRICK_FENCE) return false;
        }
        return true;
    }

    private void succeed(Player p, Location loc, Rite rite) {
        loc = loc.clone().add(0, 1, 0);
        p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, loc, 30, 0.4, 0.5, 0.4, 0.02);
        p.getWorld().spawnParticle(Particle.ENCHANT, loc, 20, 0.5, 0.5, 0.5, 1.0);
        p.playSound(loc, Sound.BLOCK_BEACON_ACTIVATE, 1.0f, 1.4f);
        p.playSound(loc, Sound.ENTITY_PLAYER_LEVELUP, 0.7f, 1.2f);
        p.sendMessage("§aОбряд свершился: " + rite.result.getAmount() + "× " + rite.result.getType().name().toLowerCase());
    }

    private void fail(Player p, Location loc, Rite rite) {
        // Shattered offering: lose items, cold blast, harm
        p.getInventory().removeItem(rite.offering.clone());
        p.getWorld().spawnParticle(Particle.SNOWFLAKE, loc.clone().add(0, 1, 0), 60, 1.2, 1.2, 1.2, 0.05);
        p.getWorld().spawnParticle(Particle.WHITE_SMOKE, loc.clone().add(0, 1, 0), 20, 0.6, 0.6, 0.6, 0.02);
        p.playSound(loc, Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 0.5f);
        p.playSound(loc, Sound.BLOCK_GLASS_BREAK, 1.0f, 0.7f);
        p.damage(4.0);
        p.sendMessage("§cОбряд сорвался! Алтарь выплеснул холод.");
    }
}
