package ru.vlchk404.frostfront;

import net.kyori.adventure.key.Key;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import io.papermc.paper.datacomponent.DataComponentTypes;
import io.papermc.paper.datacomponent.item.Equippable;

/**
 * Custom items: materials, clothing pieces and their item models / equipment assets.
 */
public final class Items {

    private final FrostFrontPlugin plugin;
    private final NamespacedKey keyItem; // kind id: live_coal, fur_hide, ...

    public Items(FrostFrontPlugin plugin) {
        this.plugin = plugin;
        this.keyItem = new NamespacedKey(plugin, "item");
    }

    public static final String LIVE_COAL_ID = "live_coal";
    public static final String HAND_WARMER_ID = "hand_warmer";
    public static final String HEARTH_CHARM_ID = "hearth_charm";
    public static final String THAW_SCROLL_ID = "thaw_scroll";

    public NamespacedKey itemKey() { return keyItem; }

    // ---- models ----
    private Key modelKey(String id) {
        return Key.key("frostfront", "item/" + id);
    }

    void applyModel(ItemStack stack, String id) {
        ItemMeta m = stack.getItemMeta();
        if (m == null) return;
        // item_model is the id of the item definition (assets/<ns>/items/<id>.json)
        m.setItemModel(new NamespacedKey("frostfront", id));
        stack.setItemMeta(m);
    }

    /** Gives an elytra its own wings texture (equipment asset), so it ignores the player's cape. */
    void applyElytraWings(ItemStack stack, String asset) {
        stack.setData(DataComponentTypes.EQUIPPABLE,
                Equippable.equippable(EquipmentSlot.CHEST)
                        .assetId(Key.key("frostfront", asset))
                        .equipSound(org.bukkit.Sound.ITEM_ARMOR_EQUIP_ELYTRA)
                        .swappable(true)
                        .dispensable(true)
                        .damageOnHurt(false)
                        .build());
    }

    /** Applies the worn-armour texture (equipment asset) for a clothing tier. */
    void applyEquippable(ItemStack stack, EquipmentSlot slot, String tier) {
        stack.setData(DataComponentTypes.EQUIPPABLE,
                Equippable.equippable(slot)
                        .assetId(Key.key("frostfront", tier))
                        .build());
    }

    // ---- material items ----
    public ItemStack liveCoal() {
        return simple(Material.CHARCOAL, "live_coal", "§6Живой уголь",
                "§7Горит жарче обычного. Нужен для пламенной одежды.");
    }

    public ItemStack warmStone() {
        ItemStack s = simple(Material.FLINT, "warm_stone", "§6Тёплый камень",
                "§7В руке греет на §b+2°C§7.");
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.getPersistentDataContainer().set(new NamespacedKey(plugin, "held_warmth"),
                    PersistentDataType.DOUBLE, 2.0);
            s.setItemMeta(m);
        }
        return s;
    }

    public ItemStack handWarmer() {
        ItemStack s = simple(Material.CHARCOAL, "hand_warmer", "§6Грелка для рук",
                "§7В руке греет на §b+2°C§7 и защищает руки от мороза.");
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.getPersistentDataContainer().set(new NamespacedKey(plugin, "held_warmth"),
                    PersistentDataType.DOUBLE, 2.0);
            s.setItemMeta(m);
        }
        return s;
    }

    public ItemStack hearthCharm() {
        ItemStack s = simple(Material.AMETHYST_SHARD, HEARTH_CHARM_ID, "§dОчаговый оберег",
                "§7Срабатывает при обморожении.");
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setEnchantmentGlintOverride(true);
            s.setItemMeta(m);
        }
        return s;
    }

    public ItemStack thawScroll() {
        return simple(Material.PAPER, THAW_SCROLL_ID, "§bСвиток оттепели",
                "§7ПКМ — тёплый оазис вокруг себя.");
    }

    public ItemStack thermometer() {
        ItemStack s = new ItemStack(Material.CLOCK);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName("§bТермометр");
            m.setLore(java.util.List.of("§7ПКМ — узнать температуру и ощущения."));
            m.getPersistentDataContainer().set(keyItem, PersistentDataType.STRING, "thermometer");
            s.setItemMeta(m);
        }
        applyModel(s, "thermometer");
        return s;
    }

    public ItemStack barometer() {
        ItemStack s = new ItemStack(Material.COMPASS);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName("§bБарометр фронта");
            m.setLore(java.util.List.of("§7ПКМ — когда ждать смену фронта."));
            m.getPersistentDataContainer().set(keyItem, PersistentDataType.STRING, "barometer");
            s.setItemMeta(m);
        }
        applyModel(s, "barometer");
        return s;
    }

    public ItemStack flax() {
        return simple(Material.WHEAT, "flax", "§eЛён",
                "§7Волокно для ткани. Растёт в теплице.");
    }

    public ItemStack cottonGrass() {
        return simple(Material.FEATHER, "cotton_grass", "§fПушица",
                "§7Замена перьям на севере.");
    }

    public ItemStack thyme() {
        return simple(Material.SHORT_GRASS, "thyme", "§aЧабрец",
                "§7Трава для горячего чая.");
    }

    public ItemStack fabric() {
        return simple(Material.STRING, "fabric", "§bТкань",
                "§7Из льна. Идёт на подкладку.");
    }

    public ItemStack tea() {
        ItemStack s = new ItemStack(Material.MUSHROOM_STEW);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName("§6Горячий чай");
            m.setLore(java.util.List.of("§7Согревает на пару минут."));
            m.getPersistentDataContainer().set(keyItem, PersistentDataType.STRING, "tea");
            s.setItemMeta(m);
        }
        applyModel(s, "tea");
        return s;
    }

    public ItemStack woolPadding() {
        return simple(Material.LEATHER, "wool_padding", "§bШерстяная подкладка",
                "§7Подкладка для стёганой одежды.");
    }

    public ItemStack furHide() {
        return simple(Material.RABBIT_HIDE, "fur_hide", "§fШкура",
                "§7Снята с замёрзшего зверя. Для меховой одежды.");
    }

    private ItemStack simple(Material base, String id, String name, String lore) {
        ItemStack s = new ItemStack(base);
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            m.setDisplayName(name);
            m.setLore(java.util.List.of(lore));
            m.getPersistentDataContainer().set(keyItem, PersistentDataType.STRING, id);
            s.setItemMeta(m);
        }
        applyModel(s, id);
        return s;
    }

    public boolean isItem(ItemStack s, String id) {
        if (s == null || s.getType().isAir()) return false;
        ItemMeta m = s.getItemMeta();
        if (m == null) return false;
        String v = m.getPersistentDataContainer().get(keyItem, PersistentDataType.STRING);
        return id.equals(v);
    }

    // ---- clothing pieces ----

    /** Armour slot for a part name: helmet|chestplate|leggings|boots. */
    public EquipmentSlot slotOf(String part) {
        return switch (part) {
            case "helmet" -> EquipmentSlot.HEAD;
            case "chestplate" -> EquipmentSlot.CHEST;
            case "leggings" -> EquipmentSlot.LEGS;
            case "boots" -> EquipmentSlot.FEET;
            default -> EquipmentSlot.HEAD;
        };
    }

    public Material baseOf(String part) {
        return switch (part) {
            case "helmet" -> Material.LEATHER_HELMET;
            case "chestplate" -> Material.LEATHER_CHESTPLATE;
            case "leggings" -> Material.LEATHER_LEGGINGS;
            case "boots" -> Material.LEATHER_BOOTS;
            default -> Material.LEATHER_HELMET;
        };
    }

    /** Tier display data: id -> [color, title, warmth per part helmet/chestplate/leggings/boots]. */
    public static final class Tier {
        public final String id;
        public final String color;
        public final String title;
        public final double helmet, chestplate, leggings, boots;

        public Tier(String id, String color, String title, double helmet, double chestplate, double leggings, double boots) {
            this.id = id;
            this.color = color;
            this.title = title;
            this.helmet = helmet;
            this.chestplate = chestplate;
            this.leggings = leggings;
            this.boots = boots;
        }

        public double warmthOf(String part) {
            return switch (part) {
                case "helmet" -> helmet;
                case "chestplate" -> chestplate;
                case "leggings" -> leggings;
                default -> boots;
            };
        }

        public String partName(String part) {
            return switch (part) {
                case "helmet" -> "шапка";
                case "chestplate" -> "куртка";
                case "leggings" -> "штаны";
                default -> "обувь";
            };
        }
    }

    public static final Tier QUILTED = new Tier("quilted", "§b", "Стёганая", 3, 5, 3, 2);
    public static final Tier FUR = new Tier("fur", "§6", "Меховая", 5, 9, 5, 4);
    public static final Tier FLAME = new Tier("flame", "§c", "Пламенная", 8, 14, 8, 7);

    public static Tier[] tiers() {
        return new Tier[]{QUILTED, FUR, FLAME};
    }

    public static Tier tierById(String id) {
        for (Tier t : tiers()) if (t.id.equals(id)) return t;
        return null;
    }

    /** Creates a clothing piece for a tier and body part, with model, worn texture and warmth. */
    public ItemStack clothing(Tier tier, String part) {
        ItemStack s = new ItemStack(baseOf(part));
        ItemMeta m = s.getItemMeta();
        if (m != null) {
            double warmth = tier.warmthOf(part);
            m.setDisplayName(tier.color + tier.title + " " + tier.partName(part));
            java.util.List<String> lore = new java.util.ArrayList<>();
            lore.add("§7Тепло: §b+" + (int) warmth + "°C");
            if (tier == FLAME) lore.add("§8Полный набор: не мёрзнешь в стужу (ур. 4–5).");
            m.setLore(lore);
            m.getPersistentDataContainer().set(new NamespacedKey(plugin, "warmth"), PersistentDataType.DOUBLE, warmth);
            m.getPersistentDataContainer().set(new NamespacedKey(plugin, "clothing"), PersistentDataType.STRING,
                    tier.id + "-" + part);
            s.setItemMeta(m);
        }
        applyModel(s, tier.id + "_" + part);
        applyEquippable(s, slotOf(part), tier.id);
        return s;
    }
}
