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
        Material roof = roofBlock(w, loc);
        double bonus = 0;
        if (roof != null && cfg.glassMaterials.contains(roof.name())) {
            bonus = cfg.insulatedGlassMaterials.contains(roof.name()) ? cfg.insulatedGlassBonus : cfg.glassBonus;
        }
        double heat = climate.heatFromBlocks(w, loc);
        double oasis = state.oasisBonus(w, loc);
        return air + bonus + heat + oasis;
    }

    /**
     * The first block that actually roofs the column above the crop: the lowest
     * solid block or glass block within 16 blocks. Non-solid, non-glass blocks
     * (snow layers, tall grass) are transparent to the greenhouse roof.
     */
    private Material roofBlock(World w, Location loc) {
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        for (int dy = 1; dy <= 16; dy++) {
            Block b = w.getBlockAt(x, y + dy, z);
            if (b.isEmpty()) continue;
            Material m = b.getType();
            if (cfg.glassMaterials.contains(m.name())) return m;
            if (b.isSolid()) return m;
        }
        return null;
    }

    /** Roof above the block is glass (any configured glass material). */
    public boolean hasGlassRoof(World w, Location loc) {
        Material m = roofBlock(w, loc);
        return m != null && cfg.glassMaterials.contains(m.name());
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
