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
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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
 * Right-click the bag to open; items are saved back on close.
 */
public final class Bag implements Listener {

    private static final int SIZE = 9;

    private final JavaPlugin plugin;
    private final NamespacedKey keyBag;
    private final NamespacedKey keyContents;
    private final NamespacedKey keyModel;
    private final Map<UUID, BagHolder> open = new HashMap<>();

    public Bag(JavaPlugin plugin) {
        this.plugin = plugin;
        this.keyBag = new NamespacedKey(plugin, "bag");
        this.keyContents = new NamespacedKey(plugin, "bag_contents");
        this.keyModel = new NamespacedKey("frostfront", "item/bag");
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
        if (e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_AIR
                && e.getAction() != org.bukkit.event.block.Action.RIGHT_CLICK_BLOCK) return;
        ItemStack it = e.getItem();
        if (!isBag(it)) return;
        e.setCancelled(true);
        Player p = e.getPlayer();
        BagHolder holder = new BagHolder(this, it, contents(it));
        open.put(p.getUniqueId(), holder);
        Inventory inv = Bukkit.createInventory(holder, SIZE, "§6Мешок");
        holder.setInventory(inv);
        for (int i = 0; i < SIZE; i++) inv.setItem(i, holder.items[i]);
        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getInventory().getHolder() instanceof BagHolder)) return;
        // allow normal interaction inside the bag only
        if (e.getRawSlot() >= SIZE) e.setCancelled(true);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent e) {
        if (!(e.getInventory().getHolder() instanceof BagHolder holder)) return;
        Player p = (Player) e.getPlayer();
        open.remove(p.getUniqueId());
        holder.save(e.getInventory());
    }

    // ---- holder ----

    static final class BagHolder implements InventoryHolder {
        final Bag bag;
        final ItemStack item;
        final ItemStack[] items;
        Inventory inventory;

        BagHolder(Bag bag, ItemStack item, ItemStack[] items) {
            this.bag = bag;
            this.item = item;
            this.items = items;
        }

        void setInventory(Inventory inv) { this.inventory = inv; }

        void save(Inventory inv) {
            ItemStack[] now = new ItemStack[SIZE];
            for (int i = 0; i < SIZE; i++) now[i] = inv.getItem(i);
            bag.store(item, now);
        }

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }
}
