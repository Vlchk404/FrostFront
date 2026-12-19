package ru.vlchk404.frostfront;

import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.List;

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
        return Math.random() < Math.min(1.0, chance) ? 1 : 0;
    }
}
