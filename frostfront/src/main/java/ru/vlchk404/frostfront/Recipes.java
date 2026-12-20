package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

import java.util.ArrayList;
import java.util.List;

/**
 * Crafting chain for the winter clothing and its ingredients.
 *
 *  wool_padding  = 2 wool + 1 string (shapeless)
 *  live_coal     = charcoal + resin clump (shapeless, yields 2)
 *  warm_stone    = flint + coal (shapeless)
 *  quilted part  = leather part + 2 wool_padding
 *  fur part      = quilted part + 2 fur_hide + wool_padding
 *  flame part    = fur part + 2 live_coal + wool_padding
 *  bag           = 4 wool_padding + leather
 */
public final class Recipes {

    private final FrostFrontPlugin plugin;
    private final Items items;
    private final HandWarmer warmer;
    private final List<NamespacedKey> keys = new ArrayList<>();

    public Recipes(FrostFrontPlugin plugin, Items items, HandWarmer warmer) {
        this.plugin = plugin;
        this.items = items;
        this.warmer = warmer;
    }

    public void register() {
        unregister();

        // raw materials — build fully, then register
        ShapelessRecipe padding = new ShapelessRecipe(key("craft_wool_padding"), items.woolPadding());
        padding.addIngredient(new RecipeChoice.MaterialChoice(Tag.WOOL));
        padding.addIngredient(new RecipeChoice.MaterialChoice(Tag.WOOL));
        padding.addIngredient(Material.STRING);
        add(key("craft_wool_padding"), padding);

        ItemStack coal = items.liveCoal();
        coal.setAmount(2);
        ShapelessRecipe liveCoal = new ShapelessRecipe(key("craft_live_coal"), coal);
        liveCoal.addIngredient(Material.CHARCOAL);
        liveCoal.addIngredient(Material.RESIN_CLUMP);
        add(key("craft_live_coal"), liveCoal);

        ShapelessRecipe warmStone = new ShapelessRecipe(key("craft_warm_stone"), items.warmStone());
        warmStone.addIngredient(Material.FLINT);
        warmStone.addIngredient(Material.COAL);
        add(key("craft_warm_stone"), warmStone);

        ShapelessRecipe handWarmer = new ShapelessRecipe(key("craft_hand_warmer"), warmer.make());
        handWarmer.addIngredient(new RecipeChoice.ExactChoice(items.warmStone()));
        handWarmer.addIngredient(new RecipeChoice.ExactChoice(items.woolPadding()));
        add(key("craft_hand_warmer"), handWarmer);

        ShapelessRecipe thermometer = new ShapelessRecipe(key("craft_thermometer"), items.thermometer());
        thermometer.addIngredient(Material.GLASS);
        thermometer.addIngredient(Material.REDSTONE);
        thermometer.addIngredient(Material.GOLD_INGOT);
        add(key("craft_thermometer"), thermometer);

        ShapelessRecipe barometer = new ShapelessRecipe(key("craft_barometer"), items.barometer());
        barometer.addIngredient(Material.GLASS);
        barometer.addIngredient(Material.REDSTONE);
        barometer.addIngredient(Material.IRON_INGOT);
        add(key("craft_barometer"), barometer);

        // flax -> fabric (2), and fabric-based padding (alternative to wool)
        ItemStack fabric2 = items.fabric(); fabric2.setAmount(2);
        ShapelessRecipe fabric = new ShapelessRecipe(key("craft_fabric"), fabric2);
        fabric.addIngredient(new RecipeChoice.ExactChoice(items.flax()));
        fabric.addIngredient(new RecipeChoice.ExactChoice(items.flax()));
        add(key("craft_fabric"), fabric);

        ShapelessRecipe paddingFabric = new ShapelessRecipe(key("craft_wool_padding_fabric"), items.woolPadding());
        paddingFabric.addIngredient(new RecipeChoice.ExactChoice(items.fabric()));
        paddingFabric.addIngredient(new RecipeChoice.ExactChoice(items.fabric()));
        paddingFabric.addIngredient(Material.STRING);
        add(key("craft_wool_padding_fabric"), paddingFabric);

        ShapelessRecipe tea = new ShapelessRecipe(key("craft_tea"), items.tea());
        tea.addIngredient(Material.BOWL);
        tea.addIngredient(new RecipeChoice.ExactChoice(items.thyme()));
        add(key("craft_tea"), tea);

        ShapelessRecipe hearthCharm = new ShapelessRecipe(key("craft_hearth_charm"),
                plugin.hearthMagic().makeCharm());
        hearthCharm.addIngredient(Material.AMETHYST_SHARD);
        hearthCharm.addIngredient(new RecipeChoice.ExactChoice(items.liveCoal()));
        hearthCharm.addIngredient(Material.GOLD_INGOT);
        add(key("craft_hearth_charm"), hearthCharm);

        ShapelessRecipe thawScroll = new ShapelessRecipe(key("craft_thaw_scroll"), items.thawScroll());
        thawScroll.addIngredient(Material.PAPER);
        thawScroll.addIngredient(Material.GLOWSTONE_DUST);
        thawScroll.addIngredient(new RecipeChoice.ExactChoice(items.liveCoal()));
        add(key("craft_thaw_scroll"), thawScroll);

        // single-use winter elytra: cheap to craft (2 phantom membranes), 3 flights;
        // flying costs gunpowder (rockets) and the cold bites in the air
        // 9-slot bag: four quilted pads wrapped around a leather core
        ShapelessRecipe bag = new ShapelessRecipe(key("craft_bag"), plugin.bag().bag());
        for (int i = 0; i < 4; i++) bag.addIngredient(new RecipeChoice.ExactChoice(items.woolPadding()));
        bag.addIngredient(Material.LEATHER);
        add(key("craft_bag"), bag);

        ShapelessRecipe elytra = new ShapelessRecipe(key("craft_elytra"), plugin.singleElytra().make());
        elytra.addIngredient(Material.PHANTOM_MEMBRANE);
        elytra.addIngredient(Material.PHANTOM_MEMBRANE);
        add(key("craft_elytra"), elytra);

        // clothing tiers, part by part
        String[] parts = {"helmet", "chestplate", "leggings", "boots"};
        Material[] leathers = {Material.LEATHER_HELMET, Material.LEATHER_CHESTPLATE,
                Material.LEATHER_LEGGINGS, Material.LEATHER_BOOTS};
        for (int i = 0; i < parts.length; i++) {
            String part = parts[i];

            ShapedRecipe quilted = new ShapedRecipe(key("craft_quilted_" + part), items.clothing(Items.QUILTED, part));
            quilted.shape(" p ", "pLp", " p ");
            quilted.setIngredient('p', new RecipeChoice.ExactChoice(items.woolPadding()));
            quilted.setIngredient('L', leathers[i]);
            add(key("craft_quilted_" + part), quilted);

            ShapedRecipe fur = new ShapedRecipe(key("craft_fur_" + part), items.clothing(Items.FUR, part));
            fur.shape(" f ", "fQf", " p ");
            fur.setIngredient('f', new RecipeChoice.ExactChoice(items.furHide()));
            fur.setIngredient('Q', new RecipeChoice.ExactChoice(items.clothing(Items.QUILTED, part)));
            fur.setIngredient('p', new RecipeChoice.ExactChoice(items.woolPadding()));
            add(key("craft_fur_" + part), fur);

            ShapedRecipe flame = new ShapedRecipe(key("craft_flame_" + part), items.clothing(Items.FLAME, part));
            flame.shape(" c ", "cFc", " p ");
            flame.setIngredient('c', new RecipeChoice.ExactChoice(items.liveCoal()));
            flame.setIngredient('F', new RecipeChoice.ExactChoice(items.clothing(Items.FUR, part)));
            flame.setIngredient('p', new RecipeChoice.ExactChoice(items.woolPadding()));
            add(key("craft_flame_" + part), flame);
        }
    }

    public void unregister() {
        for (NamespacedKey k : keys) {
            Bukkit.removeRecipe(k);
        }
        keys.clear();
    }

    private NamespacedKey key(String id) {
        return new NamespacedKey(plugin, id);
    }

    private void add(NamespacedKey k, org.bukkit.inventory.Recipe r) {
        Bukkit.addRecipe(r);
        keys.add(k);
    }
}
