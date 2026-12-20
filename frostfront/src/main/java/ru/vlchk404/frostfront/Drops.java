package ru.vlchk404.frostfront;

import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Drops: frozen mobs carry fur hides.
 *  goat  — 1 hide (always)
 *  polar bear — 1–2 hides (always)
 *  stray — 30% chance, looting +10% per level
 *  frostbite — 50% chance, looting +10% per level
 */
public final class Drops implements Listener {

    private final Items items;

    public Drops(Items items) {
        this.items = items;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDeath(EntityDeathEvent e) {
        EntityType type = e.getEntityType();
        if (type != EntityType.GOAT && type != EntityType.POLAR_BEAR
                && type != EntityType.STRAY && type != EntityType.FROSTBITE) {
            return;
        }
        int looting = 0;
        Player killer = e.getEntity().getKiller();
        if (killer != null) {
            ItemStack weapon = killer.getInventory().getItemInMainHand();
            if (weapon != null && weapon.getItemMeta() != null) {
                looting = weapon.getItemMeta().getEnchantLevel(org.bukkit.enchantments.Enchantment.LOOTING);
            }
        }
        int hides;
        switch (type) {
            case GOAT -> hides = 1;
            case POLAR_BEAR -> hides = 1 + java.util.concurrent.ThreadLocalRandom.current().nextInt(2);
            case STRAY -> hides = roll(0.30 + 0.10 * looting);
            case FROSTBITE -> hides = roll(0.50 + 0.10 * looting);
            default -> hides = 0;
        }
        if (hides <= 0) return;
        for (int i = 0; i < hides; i++) {
            e.getDrops().add(items.furHide());
        }
    }

    private int roll(double chance) {
        return ThreadLocalRandom.current().nextDouble() < Math.min(1.0, chance) ? 1 : 0;
    }

    /**
     * Foraging: tall and short grass in the wild occasionally yields winter herbs.
     * Flax 7%, thyme 6%, cotton grass 5% — one roll per broken plant.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreakGrass(BlockBreakEvent e) {
        Material m = e.getBlock().getType();
        if (m != Material.SHORT_GRASS && m != Material.TALL_GRASS
                && m != Material.FERN && m != Material.LARGE_FERN) return;
        double r = ThreadLocalRandom.current().nextDouble();
        ItemStack drop = r < 0.07 ? items.flax()
                : r < 0.13 ? items.thyme()
                : r < 0.18 ? items.cottonGrass()
                : null;
        if (drop != null) {
            e.getBlock().getWorld().dropItemNaturally(
                    e.getBlock().getLocation().add(0.5, 0.3, 0.5), drop);
        }
    }
}
