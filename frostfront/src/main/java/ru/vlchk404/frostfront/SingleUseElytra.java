package ru.vlchk404.frostfront;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityToggleGlideEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * A single-use elytra made from frozen phantom membranes.
 *
 * It is a real vanilla elytra item (flight works as usual) with a custom model,
 * a custom wings texture (shows the material) and its own equipment asset, so it
 * never inherits the player's cape: the wings look the same for everyone.
 *
 * Durability is a small counter of flights: each time the player stops gliding
 * the item loses one charge; after the last flight it breaks (consumed).
 */
public final class SingleUseElytra implements Listener {

    public static final int FLIGHTS = 3;

    private final JavaPlugin plugin;
    private final Items items;
    private final NamespacedKey keySingle;
    private final NamespacedKey keyFlights;

    public SingleUseElytra(JavaPlugin plugin, Items items) {
        this.plugin = plugin;
        this.items = items;
        this.keySingle = new NamespacedKey(plugin, "single_elytra");
        this.keyFlights = new NamespacedKey(plugin, "elytra_flights");
    }

    /** The single-use elytra item. */
    public ItemStack make() {
        ItemStack s = new ItemStack(Material.ELYTRA);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName("§bЗимняя элитра");
            m.setLore(java.util.List.of(
                    "§7Одноразовая: §b" + FLIGHTS + " §7полёта.",
                    "§7В полёте на холоде греет хуже — бери ракеты и не задерживайся."));
            m.getPersistentDataContainer().set(keySingle, PersistentDataType.BYTE, (byte) 1);
            m.getPersistentDataContainer().set(keyFlights, PersistentDataType.INTEGER, FLIGHTS);
            s.setItemMeta(m);
        }
        items.applyModel(s, "single_elytra");
        items.applyElytraWings(s, "single_elytra");
        return s;
    }

    public boolean isSingleElytra(ItemStack s) {
        if (s == null || s.getType().isAir() || s.getType() != Material.ELYTRA) return false;
        ItemMeta m = s.getItemMeta();
        if (m == null) return false;
        return m.getPersistentDataContainer().has(keySingle, PersistentDataType.BYTE);
    }

    public int flightsOf(ItemStack s) {
        ItemMeta m = s.getItemMeta();
        if (m == null) return 0;
        Integer v = m.getPersistentDataContainer().get(keyFlights, PersistentDataType.INTEGER);
        return v == null ? 0 : v;
    }

    private void writeFlights(ItemStack s, int flights) {
        ItemMeta m = s.getItemMeta();
        if (m == null) return;
        m.getPersistentDataContainer().set(keyFlights, PersistentDataType.INTEGER, Math.max(0, flights));
        m.setLore(java.util.List.of(
                flights > 0 ? "§7Осталось полётов: §b" + flights : "§cИсчерпана — ещё взмах и сломается.",
                "§7В полёте на холоде греет хуже — бери ракеты и не задерживайся."));
        s.setItemMeta(m);
    }

    /** When a glide ends, spend one flight; break the elytra when the last one is used. */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onToggleGlide(EntityToggleGlideEvent e) {
        if (e.isGliding()) return; // starting a glide, nothing to spend yet
        if (!(e.getEntity() instanceof Player p)) return;
        ItemStack chest = p.getInventory().getChestplate();
        if (!isSingleElytra(chest)) return;
        int left = flightsOf(chest) - 1;
        if (left <= 0) {
            p.getInventory().setChestplate(null);
            p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_ITEM_BREAK, 1.0f, 1.0f);
            p.sendActionBar("§cЭлитра сломалась.");
        } else {
            writeFlights(chest, left);
            p.getInventory().setChestplate(chest);
            p.sendActionBar("§7Элитра: осталось полётов §b" + left);
        }
    }
}
