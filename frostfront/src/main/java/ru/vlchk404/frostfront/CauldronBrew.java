package ru.vlchk404.frostfront;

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
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Cauldron brewing (no Nether): right-click a water cauldron in the right order.
 *  healing  : melon slice + gold nugget + glowstone dust -> healing potion
 *  warmth   : thyme + sugar? (we use bowl) -> hot tea is a crafting recipe;
 *  resistance: amethyst shard + gold ingot -> resistance potion
 * Each brew consumes the water (cauldron level drops) and gives one bottle.
 */
public final class CauldronBrew implements Listener {

    private final JavaPlugin plugin;
    private final Items items;
    private final NamespacedKey keyItem;

    public CauldronBrew(JavaPlugin plugin, Items items) {
        this.plugin = plugin;
        this.items = items;
        this.keyItem = new NamespacedKey(plugin, "item");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        var b = e.getClickedBlock();
        if (b == null) return;
        if (b.getType() != Material.WATER_CAULDRON) return;
        ItemStack hand = e.getItem();
        if (hand == null || hand.getType().isAir()) return;
        if (hand.getType() != Material.GLASS_BOTTLE && hand.getType() != Material.MELON_SLICE
                && hand.getType() != Material.GOLD_NUGGET && hand.getType() != Material.GLOWSTONE_DUST
                && hand.getType() != Material.AMETHYST_SHARD && hand.getType() != Material.GOLD_INGOT
                && hand.getType() != Material.SUGAR && hand.getType() != Material.RABBIT_FOOT
                && hand.getType() != Material.GUNPOWDER && hand.getType() != Material.PUFFERFISH
                && hand.getType() != Material.SPIDER_EYE && hand.getType() != Material.REDSTONE) return;

        // count required items in inventory
        ItemStack need1, need2, need3 = null;
        PotionEffectType effect;
        int duration, amp;
        String title;
        switch (hand.getType()) {
            case MELON_SLICE -> {
                need1 = new ItemStack(Material.MELON_SLICE, 1);
                need2 = new ItemStack(Material.GOLD_NUGGET, 1);
                need3 = new ItemStack(Material.GLOWSTONE_DUST, 1);
                effect = PotionEffectType.INSTANT_HEALTH; duration = 1; amp = 1; title = "§cЗелье лечения";
            }
            case AMETHYST_SHARD -> {
                need1 = new ItemStack(Material.AMETHYST_SHARD, 1);
                need2 = new ItemStack(Material.GOLD_INGOT, 1);
                effect = PotionEffectType.RESISTANCE; duration = 20 * 90; amp = 0; title = "§bЗелье стойкости";
            }
            case SUGAR -> {
                need1 = new ItemStack(Material.SUGAR, 1);
                need2 = new ItemStack(Material.REDSTONE, 1);
                effect = PotionEffectType.SPEED; duration = 20 * 60; amp = 0; title = "§dЗелье скорости";
            }
            case RABBIT_FOOT -> {
                need1 = new ItemStack(Material.RABBIT_FOOT, 1);
                need2 = new ItemStack(Material.GOLD_NUGGET, 1);
                effect = PotionEffectType.JUMP_BOOST; duration = 20 * 60; amp = 0; title = "§aЗелье прыгучести";
            }
            case GUNPOWDER -> {
                need1 = new ItemStack(Material.GUNPOWDER, 1);
                need2 = new ItemStack(Material.REDSTONE, 1);
                effect = PotionEffectType.NIGHT_VISION; duration = 20 * 90; amp = 0; title = "§bЗелье ночного зрения";
            }
            case PUFFERFISH -> {
                need1 = new ItemStack(Material.PUFFERFISH, 1);
                need2 = new ItemStack(Material.GOLD_NUGGET, 1);
                effect = PotionEffectType.GLOWING; duration = 20 * 60; amp = 0; title = "§eЗелье свечения";
            }
            case SPIDER_EYE -> {
                need1 = new ItemStack(Material.SPIDER_EYE, 1);
                need2 = new ItemStack(Material.GOLD_NUGGET, 1);
                effect = PotionEffectType.HUNGER; duration = 20 * 30; amp = 0; title = "§8Зелье голода";
            }
            default -> { return; }
        }
        Player p = e.getPlayer();
        if (!p.getInventory().containsAtLeast(need1, 1)
                || !p.getInventory().containsAtLeast(need2, 1)
                || (need3 != null && !p.getInventory().containsAtLeast(need3, 1))
                || !p.getInventory().containsAtLeast(new ItemStack(Material.GLASS_BOTTLE), 1)) {
            p.sendActionBar("§7Нужны: " + need1.getType().name().toLowerCase() + ", " + need2.getType().name().toLowerCase()
                    + (need3 != null ? ", " + need3.getType().name().toLowerCase() : "") + " и стеклянная бутылка");
            return;
        }
        e.setCancelled(true);
        p.getInventory().removeItem(need1, need2, need3 != null ? need3 : new ItemStack(Material.AIR));
        p.getInventory().removeItem(new ItemStack(Material.GLASS_BOTTLE, 1));

        ItemStack potion = new ItemStack(Material.POTION);
        ItemMeta m = potion.getItemMeta();
        if (m instanceof org.bukkit.inventory.meta.PotionMeta pm) {
            pm.setDisplayName(title);
            pm.addCustomEffect(new PotionEffect(effect, duration, amp), true);
            pm.setLore(java.util.List.of("§7Сварено в котле."));
            potion.setItemMeta(pm);
        }
        p.getInventory().addItem(potion);
        // take one level of water from the cauldron
        if (b.getBlockData() instanceof org.bukkit.block.data.Levelled lv) {
            int l = lv.getLevel();
            if (l > 1) { lv.setLevel(l - 1); b.setBlockData(lv); }
            else b.setType(Material.CAULDRON);
        }
        p.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, b.getLocation().add(0.5, 1.0, 0.5), 8, 0.2, 0.2, 0.2, 0.01);
        p.playSound(b.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 0.9f, 1.0f);
        p.sendActionBar("§aСварено: " + title);
    }
}
