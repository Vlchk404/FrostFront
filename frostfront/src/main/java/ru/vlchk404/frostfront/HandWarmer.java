package ru.vlchk404.frostfront;

import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Hand warmer with a charge: it warms and protects hands while charged,
 * drains slowly over time, and recharges next to a heat source.
 * Works in either hand or in hotbar slots 1-2.
 */
public final class HandWarmer {

    public static final String ITEM_ID = "hand_warmer";

    private final JavaPlugin plugin;
    private final Config cfg;
    private final Items items;
    private final NamespacedKey chargeKey;
    private final NamespacedKey heldKey;

    public HandWarmer(JavaPlugin plugin, Config cfg, Items items) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.items = items;
        this.chargeKey = new NamespacedKey(plugin, "warmer_charge");
        this.heldKey = new NamespacedKey(plugin, "held_warmth");
    }

    public NamespacedKey chargeKey() { return chargeKey; }

    public boolean isWarmer(ItemStack s) {
        return items.isItem(s, ITEM_ID);
    }

    /** Factory: a fresh, fully charged hand warmer. */
    public ItemStack make() {
        ItemStack s = items.handWarmer();
        initCharge(s);
        return s;
    }

    public double chargeOf(ItemStack s) {
        if (s == null || s.getType().isAir()) return 0;
        ItemMeta m = s.getItemMeta();
        if (m == null) return 0;
        Double v = m.getPersistentDataContainer().get(chargeKey, PersistentDataType.DOUBLE);
        // fresh warmer without a tag is considered full
        return v == null ? cfg.handWarmerCapacity : v;
    }

    public void initCharge(ItemStack s) {
        ItemMeta m = s.getItemMeta();
        if (m == null) return;
        m.getPersistentDataContainer().set(chargeKey, PersistentDataType.DOUBLE, cfg.handWarmerCapacity);
        m.getPersistentDataContainer().set(heldKey, PersistentDataType.DOUBLE, cfg.handWarmerWarmth);
        m.setLore(java.util.List.of(
                "§7Греет на §b+" + (int) cfg.handWarmerWarmth + "°§7 и защищает руки.",
                "§7Заряд: §b" + (int) cfg.handWarmerCapacity + "§7/§b" + (int) cfg.handWarmerCapacity,
                "§8Заряжается у огня."));
        s.setItemMeta(m);
    }

    private void writeCharge(ItemStack s, double charge) {
        charge = Math.max(0, Math.min(cfg.handWarmerCapacity, charge));
        ItemMeta m = s.getItemMeta();
        if (m == null) return;
        m.getPersistentDataContainer().set(chargeKey, PersistentDataType.DOUBLE, charge);
        m.getPersistentDataContainer().set(heldKey, PersistentDataType.DOUBLE,
                charge > 0 ? cfg.handWarmerWarmth : 0.0);
        String pct = (int) Math.round(charge / cfg.handWarmerCapacity * 100) + "%";
        m.setLore(java.util.List.of(
                "§7Греет на §b+" + (int) cfg.handWarmerWarmth + "°§7 и защищает руки.",
                (charge > 0 ? "§7Заряд: §b" : "§7Заряд: §c") + pct
                        + (charge > 0 ? "" : " §8(разряжена — заряди у огня)") ));
        s.setItemMeta(m);
    }

    /** Slots where the warmer works: held slot, off-hand, hotbar 0 and 1. */
    public Set<Integer> activeSlots(Player p) {
        Set<Integer> slots = new LinkedHashSet<>();
        slots.add(p.getInventory().getHeldItemSlot());
        slots.add(40); // off-hand
        slots.add(0);
        slots.add(1);
        return slots;
    }

    /** True if the player has a charged warmer in a working slot. */
    public boolean hasActive(Player p) {
        if (!cfg.handWarmerEnabled) return false;
        for (int slot : activeSlots(p)) {
            ItemStack s = p.getInventory().getItem(slot);
            if (isWarmer(s) && chargeOf(s) > 0) return true;
        }
        return false;
    }

    /** Ticks all warmers the player carries: drain when cold, recharge near fire. */
    public void tick(Player p, double heatBlocks) {
        if (!cfg.handWarmerEnabled) return;
        boolean recharge = heatBlocks >= cfg.handWarmerRechargeMinHeat;
        for (int slot : activeSlots(p)) {
            ItemStack s = p.getInventory().getItem(slot);
            if (!isWarmer(s)) continue;
            double before = chargeOf(s);
            double after = recharge
                    ? before + cfg.handWarmerRecharge
                    : before - cfg.handWarmerDrain;
            after = Math.max(0, Math.min(cfg.handWarmerCapacity, after));
            if (Math.round(before) != Math.round(after) || (before > 0) != (after > 0)) {
                writeCharge(s, after);
                p.getInventory().setItem(slot, s);
            }
        }
    }
}
