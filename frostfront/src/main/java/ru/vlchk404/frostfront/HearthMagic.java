package ru.vlchk404.frostfront;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Hearth magic: the hearth charm (saves a freezing player) and the thaw scroll
 * (a temporary warm oasis). Charm charges are refilled at a lit campfire for
 * one live coal per charge.
 */
public final class HearthMagic implements Listener {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final Items items;
    private final NamespacedKey chargeKey;

    public HearthMagic(JavaPlugin plugin, Config cfg, FrostFrontState state, Items items) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.items = items;
        this.chargeKey = new NamespacedKey(plugin, "charm_charges");
    }

    public NamespacedKey chargeKey() { return chargeKey; }

    public boolean isCharm(ItemStack s) {
        return items.isItem(s, Items.HEARTH_CHARM_ID);
    }

    public boolean isScroll(ItemStack s) {
        return items.isItem(s, Items.THAW_SCROLL_ID);
    }

    public ItemStack makeCharm() {
        ItemStack s = items.hearthCharm();
        writeCharges(s, cfg.charmMaxCharges);
        return s;
    }

    public ItemStack makeScroll() {
        return items.thawScroll();
    }

    public int chargesOf(ItemStack s) {
        if (!isCharm(s)) return -1;
        ItemMeta m = s.getItemMeta();
        if (m == null) return 0;
        Integer v = m.getPersistentDataContainer().get(chargeKey, PersistentDataType.INTEGER);
        return v == null ? 0 : v;
    }

    /** Charges of the best charm in the inventory; -1 if there is no charm. */
    public int carriedCharges(Player p) {
        int best = -1;
        for (ItemStack it : p.getInventory().getContents()) {
            if (isCharm(it)) best = Math.max(best, chargesOf(it));
        }
        return best;
    }

    private void writeCharges(ItemStack s, int charges) {
        charges = Math.max(0, Math.min(cfg.charmMaxCharges, charges));
        ItemMeta m = s.getItemMeta();
        if (m == null) return;
        m.getPersistentDataContainer().set(chargeKey, PersistentDataType.INTEGER, charges);
        m.setLore(java.util.List.of(
                "§7Срабатывает при обморожении: возвращает §b+" + (int) cfg.charmRestore + "§7 тепла.",
                (charges > 0 ? "§7Заряды: §b" : "§7Заряды: §c") + charges + "§7/§b" + cfg.charmMaxCharges,
                charges > 0 ? "§8Перезарядка: ПКМ по костру с живым углём."
                        : "§8Разряжен — перезаряди у костра."));
        s.setItemMeta(m);
    }

    /** Tries to save a freezing player: spends one charge and returns true. */
    public boolean trySave(Player p) {
        if (!cfg.charmEnabled) return false;
        ItemStack[] contents = p.getInventory().getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack it = contents[i];
            if (!isCharm(it)) continue;
            int c = chargesOf(it);
            if (c <= 0) continue;
            writeCharges(it, c - 1);
            p.getInventory().setItem(i, it);
            Location loc = p.getLocation().add(0, 1, 0);
            p.getWorld().spawnParticle(Particle.SOUL_FIRE_FLAME, loc, 30, 0.4, 0.6, 0.4, 0.03);
            p.getWorld().spawnParticle(Particle.TOTEM_OF_UNDYING, loc, 20, 0.5, 0.8, 0.5, 0.1);
            p.playSound(loc, Sound.ITEM_TOTEM_USE, 0.7f, 1.2f);
            p.sendMessage("§dОчаговый оберег вспыхнул и вернул тепло. Осталось зарядов: " + (c - 1));
            return true;
        }
        return false;
    }

    /** Called once a second: expires finished oases. */
    public void tick() {
        if (state.pruneOases()) state.save();
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        ItemStack hand = e.getItem();
        if (hand == null || hand.getType().isAir()) return;
        Player p = e.getPlayer();
        boolean offHand = e.getHand() == EquipmentSlot.OFF_HAND;
        int slot = offHand ? 40 : p.getInventory().getHeldItemSlot();

        if (isScroll(hand) && cfg.thawEnabled) {
            e.setCancelled(true);
            state.pruneOases();
            state.addOasis(p.getWorld().getName(), p.getLocation(), cfg.thawRadius, cfg.thawBonus,
                    cfg.thawDurationMinutes * 60_000L);
            state.save();
            ItemStack inHand = p.getInventory().getItem(slot);
            if (isScroll(inHand)) {
                inHand.setAmount(inHand.getAmount() - 1);
                p.getInventory().setItem(slot, inHand.getAmount() <= 0 ? null : inHand);
            }
            Location loc = p.getLocation();
            p.getWorld().spawnParticle(Particle.FLAME, loc.clone().add(0, 1, 0), 80, 4, 1, 4, 0.05);
            p.getWorld().spawnParticle(Particle.ENCHANT, loc.clone().add(0, 1, 0), 60, 4, 1, 4, 1.0);
            p.playSound(loc, Sound.BLOCK_BEACON_POWER_SELECT, 1.0f, 0.8f);
            p.sendMessage("§bСвиток оттепели: тёплый оазис радиусом " + cfg.thawRadius
                    + " на " + cfg.thawDurationMinutes + " мин.");
            return;
        }

        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && isCharm(hand)) {
            Block b = e.getClickedBlock();
            if (b == null) return;
            if (b.getType() != Material.CAMPFIRE && b.getType() != Material.SOUL_CAMPFIRE) return;
            if (b.getBlockData() instanceof Lightable l && !l.isLit()) return;
            int c = chargesOf(hand);
            if (c >= cfg.charmMaxCharges) {
                p.sendActionBar("§7Оберег уже заряжен полностью.");
                return;
            }
            if (!p.getInventory().containsAtLeast(items.liveCoal(), 1)) {
                p.sendActionBar("§7Для перезарядки нужен живой уголь.");
                return;
            }
            e.setCancelled(true);
            p.getInventory().removeItem(items.liveCoal().clone().asQuantity(1));
            writeCharges(hand, c + 1);
            p.getInventory().setItem(slot, hand);
            p.playSound(b.getLocation(), Sound.ITEM_FIRECHARGE_USE, 0.9f, 1.1f);
            p.sendActionBar("§dОберег заряжен: §b" + (c + 1) + "§7/§b" + cfg.charmMaxCharges);
        }
    }
}
