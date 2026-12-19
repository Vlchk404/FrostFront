package ru.vlchk404.frostfront;

import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;

/**
 * Custom clothing: an armour piece carries a "warmth" tag in its persistent data.
 * Plain leather armour also warms via config fallbacks.
 * Held items can warm either by config material or by a PDC tag.
 */
public final class Clothing {

    private final NamespacedKey keyWarmth;
    private final NamespacedKey keyKind;
    private final NamespacedKey keyHeldWarmth;
    private final Config cfg;

    public Clothing(FrostFrontPlugin plugin, Config cfg) {
        this.keyWarmth = new NamespacedKey(plugin, "warmth");
        this.keyKind = new NamespacedKey(plugin, "clothing");
        this.keyHeldWarmth = new NamespacedKey(plugin, "held_warmth");
        this.cfg = cfg;
    }

    public NamespacedKey warmthKey() { return keyWarmth; }
    public NamespacedKey kindKey() { return keyKind; }
    public NamespacedKey heldWarmthKey() { return keyHeldWarmth; }

    /** Sum of warmth on the four armour slots (tagged clothing or plain leather). */
    public double warmthOf(Player p) {
        return slotWarmth(p.getInventory().getHelmet(), 0)
                + slotWarmth(p.getInventory().getChestplate(), 1)
                + slotWarmth(p.getInventory().getLeggings(), 2)
                + slotWarmth(p.getInventory().getBoots(), 3);
    }

    private double slotWarmth(ItemStack s, int slot) {
        if (s == null || s.getType().isAir()) return 0;
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            Double v = m.getPersistentDataContainer().get(keyWarmth, PersistentDataType.DOUBLE);
            if (v != null) return v;
        }
        return leatherFallback(s.getType(), slot);
    }

    private double leatherFallback(Material mat, int slot) {
        return switch (mat) {
            case LEATHER_HELMET -> slot == 0 ? cfg.leatherHelmet : 0;
            case LEATHER_CHESTPLATE -> slot == 1 ? cfg.leatherChest : 0;
            case LEATHER_LEGGINGS -> slot == 2 ? cfg.leatherLegs : 0;
            case LEATHER_BOOTS -> slot == 3 ? cfg.leatherBoots : 0;
            default -> 0;
        };
    }

    /** True if all four armour slots are tier-3 (flame) clothing pieces. */
    public boolean isFullFlame(Player p) {
        return isTier(p.getInventory().getHelmet(), "flame")
                && isTier(p.getInventory().getChestplate(), "flame")
                && isTier(p.getInventory().getLeggings(), "flame")
                && isTier(p.getInventory().getBoots(), "flame");
    }

    private boolean isTier(ItemStack s, String tier) {
        if (s == null || s.getType().isAir()) return false;
        ItemMeta m = s.getItemMeta();
        if (m == null) return false;
        String kind = m.getPersistentDataContainer().get(keyKind, PersistentDataType.STRING);
        return kind != null && kind.startsWith(tier + "-");
    }

    public boolean isClothing(ItemStack s) {
        if (s == null || s.getType().isAir()) return false;
        ItemMeta m = s.getItemMeta();
        if (m == null) return false;
        return m.getPersistentDataContainer().has(keyKind, PersistentDataType.STRING);
    }

    /** Warmth from items held in either hand. Strongest applies. */
    public double heldWarmth(Player p) {
        if (!cfg.heldItemsEnabled) return 0;
        double main = itemHeldWarmth(p.getInventory().getItemInMainHand());
        double off = itemHeldWarmth(p.getInventory().getItemInOffHand());
        return Math.max(main, off);
    }

    /** True if this item is the hand warmer. */
    public boolean isHandWarmer(ItemStack s) {
        if (s == null || s.getType().isAir()) return false;
        ItemMeta m = s.getItemMeta();
        if (m == null) return false;
        return "hand_warmer".equals(m.getPersistentDataContainer().get(
                new NamespacedKey("frostfront", "item"), PersistentDataType.STRING));
    }

    /** Warmth of a single held item (config material or PDC tag). */
    public double itemHeldWarmth(ItemStack s) {
        if (s == null || s.getType().isAir()) return 0;
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            Double tag = m.getPersistentDataContainer().get(keyHeldWarmth, PersistentDataType.DOUBLE);
            if (tag != null) return tag;
        }
        Double v = cfg.heldItems.get(s.getType().name());
        return v == null ? 0 : v;
    }

    /** Creates a clothing piece. */
    public ItemStack create(Material material, String kind, String displayName, double warmth) {
        ItemStack s = new ItemStack(material);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName(displayName);
            m.setLore(java.util.List.of("§7Тепло: §b+" + (int) warmth + "°C"));
            m.getPersistentDataContainer().set(keyWarmth, PersistentDataType.DOUBLE, warmth);
            m.getPersistentDataContainer().set(keyKind, PersistentDataType.STRING, kind);
            s.setItemMeta(m);
        }
        return s;
    }
}
