package ru.vlchk404.frostfront;

import io.papermc.paper.datacomponent.DataComponentTypes;
import net.kyori.adventure.key.Key;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A 9-slot bag (bag item). Items are stored on the item itself in PDC.
 * Right-click the bag to open; items are saved back on close. The player's own
 * inventory stays usable while the bag is open (click, shift-click, number keys),
 * only nesting a bag inside a bag is blocked.
 */
public final class Bag implements Listener {

    private static final int SIZE = 9;
    private static final int OFF_HAND_SLOT = 40;

    private final JavaPlugin plugin;
    private final NamespacedKey keyBag;
    private final NamespacedKey keyContents;
    private final Map<UUID, BagHolder> open = new HashMap<>();

    public Bag(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyBag = new NamespacedKey(plugin, "bag");
        this.keyContents = new NamespacedKey(plugin, "bag_contents");
    }

    /** The bag item itself. */
    public ItemStack bag() {
        ItemStack s = new ItemStack(Material.BUNDLE);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName("§6Мешок");
            m.setLore(java.util.List.of("§7Девять слотов. Ломается от удара."));
            m.getPersistentDataContainer().set(keyBag, PersistentDataType.BYTE, (byte) 1);
            s.setItemMeta(m);
        }
        s.setData(DataComponentTypes.ITEM_MODEL, Key.key("frostfront", "bag"));
        return s;
    }

    public boolean isBag(ItemStack s) {
        if (s == null || s.getType().isAir()) return false;
        ItemMeta m = s.getItemMeta();
        if (m == null) return false;
        return m.getPersistentDataContainer().has(keyBag, PersistentDataType.BYTE);
    }

    private ItemStack[] contents(ItemStack bag) {
        ItemMeta m = bag.getItemMeta();
        if (m == null) return new ItemStack[SIZE];
        byte[] raw = m.getPersistentDataContainer().get(keyContents, PersistentDataType.BYTE_ARRAY);
        if (raw == null || raw.length == 0) return new ItemStack[SIZE];
        try {
            ItemStack[] arr = ItemStack.deserializeItemsFromBytes(raw);
            return Arrays.copyOf(arr, SIZE);
        } catch (Throwable ignored) {
            return new ItemStack[SIZE];
        }
    }

    private void store(ItemStack bag, ItemStack[] items) {
        ItemMeta m = bag.getItemMeta();
        if (m == null) return;
        byte[] raw = ItemStack.serializeItemsAsBytes(items);
        m.getPersistentDataContainer().set(keyContents, PersistentDataType.BYTE_ARRAY, raw);
        bag.setItemMeta(m);
    }

    // ---- events ----

    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (!isBag(it)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        if (p.getOpenInventory().getTopInventory().getHolder() instanceof BagHolder) return;
        int slot = e.getHand() == EquipmentSlot.OFF_HAND ? OFF_HAND_SLOT : p.getInventory().getHeldItemSlot();
        BagHolder holder = new BagHolder(this, slot, contents(it));
        open.put(p.getUniqueId(), holder);
        Inventory inv = Bukkit.createInventory(holder, SIZE, "§6Мешок");
        holder.setInventory(inv);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, holder.items[i]);
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof BagHolder)) return;
        // Block nesting: no bag (on the cursor, shift-clicked or swapped in) inside a bag.
        if (isBag(e.getCursor()) && e.getRawSlot() < SIZE) {
            e.setCancelled(true);
            return;
        }
        if (e.isShiftClick() && e.getRawSlot() >= SIZE && isBag(e.getCurrentItem())) {
            e.setCancelled(true);
            return;
        }
        if (e.getHotbarButton() >= 0 && e.getRawSlot() < SIZE
                && isBag(e.getWhoClicked().getInventory().getItem(e.getHotbarButton()))) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof BagHolder holder)) return;
        Player p = (Player) e.getPlayer();
        open.remove(p.getUniqueId());
        ItemStack[] now = new ItemStack[SIZE];
        for (int i = 0; i < SIZE; i++) now[i] = e.getInventory().getItem(i);
        holder.save(p, now);
    }

    // ---- holder ----

    static final class BagHolder implements InventoryHolder {
        final Bag bag;
        final int slot;
        final ItemStack[] items;
        Inventory inventory;

        BagHolder(Bag bag, int slot, ItemStack[] items) {
            this.bag = bag;
            this.slot = slot;
            this.items = items;
        }

        void setInventory(Inventory inv) { this.inventory = inv; }

        /** Writes the contents back to the bag item; drops them if the bag is gone. */
        void save(Player p, ItemStack[] now) {
            var inv = p.getInventory();
            ItemStack cur = inv.getItem(slot);
            if (bag.isBag(cur)) {
                bag.store(cur, now);
                inv.setItem(slot, cur);
                return;
            }
            // The bag moved or vanished while open: find another one, else spill the items.
            for (int i = 0; i < inv.getSize(); i++) {
                ItemStack it = inv.getItem(i);
                if (bag.isBag(it)) {
                    bag.store(it, now);
                    inv.setItem(i, it);
                    return;
                }
            }
            for (ItemStack it : now) {
                if (it != null && !it.getType().isAir()) {
                    p.getWorld().dropItemNaturally(p.getLocation(), it);
                }
            }
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
