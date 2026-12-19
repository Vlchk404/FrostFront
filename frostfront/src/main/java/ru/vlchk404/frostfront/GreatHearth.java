package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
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
import org.bukkit.plugin.java.JavaPlugin;

/**
 * The Great Hearth: a group rite at a lit campfire. Three or more players stand
 * within 8 blocks and feed the fire live coal; the frost level drops by 2 for
 * two hours. This is the "gather everyone" event from the old seasons.
 */
public final class GreatHearth implements Listener {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final Items items;

    public GreatHearth(JavaPlugin plugin, Config cfg, FrostFrontState state, Items items) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.items = items;
    }

    private int minPlayers() { return cfg.hearthMinPlayers; }
    private double radius() { return cfg.hearthRadius; }
    private int cost() { return cfg.hearthCost; }
    private int dropLevels() { return cfg.hearthDropLevels; }
    private long durationMs() { return cfg.hearthDurationMinutes * 60_000L; }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        if (b.getType() != Material.CAMPFIRE && b.getType() != Material.SOUL_CAMPFIRE) return;
        ItemStack hand = e.getItem();
        if (hand == null || !items.isItem(hand, Items.LIVE_COAL_ID)) return;
        if (b.getBlockData() instanceof Lightable l && !l.isLit()) return;

        // find players around the fire
        var world = b.getWorld();
        var center = b.getLocation().add(0.5, 0.5, 0.5);
        java.util.List<Player> near = new java.util.ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            if (p.getWorld().equals(world) && p.getLocation().distance(center) <= radius()) near.add(p);
        }
        if (near.size() < minPlayers()) {
            e.getPlayer().sendActionBar("§7Большой очаг требует минимум " + minPlayers() + " игроков рядом");
            return;
        }
        // every near player must bring COST live coal
        for (Player p : near) {
            if (!p.getInventory().containsAtLeast(items.liveCoal(), cost())) {
                e.getPlayer().sendActionBar("§cУ " + p.getName() + " нет " + cost() + "× живого угля");
                return;
            }
        }
        e.setCancelled(true);
        for (Player p : near) {
            p.getInventory().removeItem(items.liveCoal().clone().asQuantity(cost()));
        }
        state.applyTempDrop(dropLevels(), durationMs());
        state.save();
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage("§6Большой очаг разожжён! Мороз отступил на " + dropLevels()
                    + " уровня на " + cfg.hearthDurationMinutes + " мин.");
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 0.35f, 1.2f);
        }
        world.spawnParticle(Particle.FLAME, center, 80, 1.0, 1.0, 1.0, 0.05);
        world.spawnParticle(Particle.TOTEM_OF_UNDYING, center, 40, 1.0, 1.0, 1.0, 0.1);
    }
}
