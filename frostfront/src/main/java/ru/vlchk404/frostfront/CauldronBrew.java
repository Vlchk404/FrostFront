package ru.vlchk404.frostfront;

import org.bukkit.Color;
import org.bukkit.Material;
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
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Cauldron brewing (no Nether): right-click a water cauldron with the key
 * ingredient. Every brew also needs a glass bottle; the cauldron loses one
 * level of water per potion.
 *
 *  melon slice   + gold nugget + glowstone dust -> healing
 *  amethyst shard + gold ingot                  -> resistance
 *  sugar          + redstone                    -> speed
 *  rabbit's foot  + gold nugget                 -> jump boost
 *  gunpowder      + redstone                    -> night vision
 *  pufferfish     + gold nugget                 -> glowing
 *  spider eye     + gold nugget                 -> hunger (cursed brew)
 */
public final class CauldronBrew implements Listener {

    private record Brew(Material[] needs, PotionEffectType effect, int durationTicks, int amplifier,
                        String title, Color color) {
    }

    private static final Map<Material, Brew> BREWS = new EnumMap<>(Material.class);

    static {
        PotionEffectType heal = PotionEffectType.INSTANT_HEALTH;
        BREWS.put(Material.MELON_SLICE, new Brew(
                new Material[]{Material.MELON_SLICE, Material.GOLD_NUGGET, Material.GLOWSTONE_DUST},
                heal, 1, 1, "§cЗелье лечения", Color.fromRGB(235, 80, 80)));
        BREWS.put(Material.AMETHYST_SHARD, new Brew(
                new Material[]{Material.AMETHYST_SHARD, Material.GOLD_INGOT},
                PotionEffectType.RESISTANCE, 20 * 90, 0, "§bЗелье стойкости", Color.fromRGB(120, 150, 215)));
        BREWS.put(Material.SUGAR, new Brew(
                new Material[]{Material.SUGAR, Material.REDSTONE},
                PotionEffectType.SPEED, 20 * 60, 0, "§dЗелье скорости", Color.fromRGB(214, 120, 220)));
        BREWS.put(Material.RABBIT_FOOT, new Brew(
                new Material[]{Material.RABBIT_FOOT, Material.GOLD_NUGGET},
                PotionEffectType.JUMP_BOOST, 20 * 60, 0, "§aЗелье прыгучести", Color.fromRGB(150, 220, 120)));
        BREWS.put(Material.GUNPOWDER, new Brew(
                new Material[]{Material.GUNPOWDER, Material.REDSTONE},
                PotionEffectType.NIGHT_VISION, 20 * 90, 0, "§bЗелье ночного зрения", Color.fromRGB(64, 86, 168)));
        BREWS.put(Material.PUFFERFISH, new Brew(
                new Material[]{Material.PUFFERFISH, Material.GOLD_NUGGET},
                PotionEffectType.GLOWING, 20 * 60, 0, "§eЗелье свечения", Color.fromRGB(240, 226, 120)));
        BREWS.put(Material.SPIDER_EYE, new Brew(
                new Material[]{Material.SPIDER_EYE, Material.GOLD_NUGGET},
                PotionEffectType.HUNGER, 20 * 30, 0, "§8Зелье голода", Color.fromRGB(86, 64, 96)));
    }

    private final JavaPlugin plugin;

    public CauldronBrew(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK || e.getHand() != EquipmentSlot.HAND) return;
        var b = e.getClickedBlock();
        if (b == null || b.getType() != Material.WATER_CAULDRON) return;
        ItemStack hand = e.getItem();
        if (hand == null || hand.getType().isAir()) return;
        Brew brew = BREWS.get(hand.getType());
        if (brew == null) return;

        Player p = e.getPlayer();
        List<ItemStack> missing = new ArrayList<>();
        for (Material m : brew.needs()) {
            if (!p.getInventory().containsAtLeast(new ItemStack(m), 1)) missing.add(new ItemStack(m));
        }
        if (!p.getInventory().containsAtLeast(new ItemStack(Material.GLASS_BOTTLE), 1)) {
            missing.add(new ItemStack(Material.GLASS_BOTTLE));
        }
        if (!missing.isEmpty()) {
            StringBuilder sb = new StringBuilder("§7Нужны: ");
            for (int i = 0; i < missing.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(missing.get(i).getType().name().toLowerCase());
            }
            p.sendActionBar(sb.toString());
            return;
        }

        e.setCancelled(true);
        for (Material m : brew.needs()) p.getInventory().removeItem(new ItemStack(m, 1));
        p.getInventory().removeItem(new ItemStack(Material.GLASS_BOTTLE, 1));

        ItemStack potion = new ItemStack(Material.POTION);
        if (potion.getItemMeta() instanceof PotionMeta pm) {
            pm.setBasePotionType(PotionType.AWKWARD);
            pm.setDisplayName(brew.title());
            pm.setColor(brew.color());
            pm.addCustomEffect(new PotionEffect(brew.effect(), brew.durationTicks(), brew.amplifier()), true);
            pm.setLore(List.of("§7Сварено в котле."));
            potion.setItemMeta(pm);
        }
        for (ItemStack rest : p.getInventory().addItem(potion).values()) {
            p.getWorld().dropItemNaturally(p.getLocation(), rest);
        }

        // take one level of water from the cauldron
        if (b.getBlockData() instanceof org.bukkit.block.data.Levelled lv) {
            int l = lv.getLevel();
            if (l > 1) {
                lv.setLevel(l - 1);
                b.setBlockData(lv);
            } else {
                b.setType(Material.CAULDRON);
            }
        }
        p.getWorld().spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, b.getLocation().add(0.5, 1.0, 0.5), 8, 0.2, 0.2, 0.2, 0.01);
        p.playSound(b.getLocation(), Sound.BLOCK_BREWING_STAND_BREW, 0.9f, 1.0f);
        p.sendActionBar("§aСварено: " + brew.title());
    }
}
