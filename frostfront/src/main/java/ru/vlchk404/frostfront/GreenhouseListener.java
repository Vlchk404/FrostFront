package ru.vlchk404.frostfront;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFertilizeEvent;
import org.bukkit.event.block.BlockGrowEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Greenhouse rules: crops grow only if local temperature >= grow-min-temp.
 * Local temp = air temperature + greenhouse glass bonus + heat bonus from blocks.
 */
public final class GreenhouseListener implements Listener {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final WarmthService warmth;
    private final Climate climate;

    public GreenhouseListener(JavaPlugin plugin, Config cfg, FrostFrontState state, WarmthService warmth, Climate climate) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.warmth = warmth;
        this.climate = climate;
    }

    /** Local temperature at a block: air + glass roof bonus + nearby heat. */
    public double localTemp(World w, Location loc) {
        if (!cfg.greenhouseEnabled) return 100;
        double air = climate.airTemp(w, loc, FrostLevel.of(state.effectiveLevel()));
        double bonus = 0;
        if (hasGlassRoof(w, loc)) {
            bonus = cfg.glassBonus;
            if (isInsulated(w, loc)) bonus = cfg.insulatedGlassBonus;
        }
        double heat = climate.heatFromBlocks(w, loc);
        double oasis = state.oasisBonus(w, loc);
        return air + bonus + heat + oasis;
    }

    private boolean isInsulated(World w, Location loc) {
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        for (int dy = 1; dy <= 16; dy++) {
            Block b = w.getBlockAt(x, y + dy, z);
            if (!b.isEmpty() && b.getType().name().contains("TINTED_GLASS")) return true;
        }
        return false;
    }

    /** Roof above the block: at least 80% glass (or pane / stained glass) among non-air blocks. */
    public boolean hasGlassRoof(World w, Location loc) {
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        boolean foundGlass = false;
        int solid = 0, glass = 0;
        for (int dy = 1; dy <= 16; dy++) {
            Block b = w.getBlockAt(x, y + dy, z);
            if (b.isEmpty()) continue;
            if (!b.isSolid() && !b.getType().name().contains("GLASS")) continue;
            solid++;
            String n = b.getType().name();
            if (cfg.glassMaterials.contains(n)) glass++;
            if (glass > 0 && solid > 0 && (double) glass / solid >= 0.8) foundGlass = true;
        }
        return foundGlass && solid > 0 && (double) glass / solid >= 0.8;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onGrow(BlockGrowEvent e) {
        if (!cfg.greenhouseEnabled) return;
        if (e.isCancelled()) return;
        Block b = e.getBlock();
        World w = b.getWorld();
        double t = localTemp(w, b.getLocation());
        if (t < cfg.growMinTemp) {
            e.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onFertilize(BlockFertilizeEvent e) {
        if (!cfg.greenhouseEnabled) return;
        if (e.isCancelled()) return;
        Block b = e.getBlock();
        World w = b.getWorld();
        double t = localTemp(w, b.getLocation());
        if (t < cfg.growMinTemp) {
            e.setCancelled(true);
            if (e.getPlayer() != null) {
                e.getPlayer().sendActionBar("§cСлишком холодно для роста (" + Math.round(t) + "°C)");
            }
        }
    }
}
