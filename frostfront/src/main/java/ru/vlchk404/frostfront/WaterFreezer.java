package ru.vlchk404.frostfront;

import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.ThreadLocalRandom;

/**
 * At severe frost levels open water around players turns to ice (light emulation).
 */
public final class WaterFreezer {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private int counter = 0;

    public WaterFreezer(JavaPlugin plugin, Config cfg, FrostFrontState state) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
    }

    public void tick(int secondCounter) {
        if (!cfg.freezeWaterEnabled) return;
        if (state.effectiveLevel() < cfg.freezeWaterFromLevel) return;
        if (secondCounter % Math.max(1, cfg.freezeWaterInterval / 20) != 0) return;

        for (Player p : org.bukkit.Bukkit.getOnlinePlayers()) {
            var w = p.getWorld();
            var loc = p.getLocation();
            var rnd = ThreadLocalRandom.current();
            int r = cfg.freezeWaterRadius;
            for (int i = 0; i < cfg.freezeWaterAttempts; i++) {
                int x = loc.getBlockX() + rnd.nextInt(-r, r + 1);
                int y = loc.getBlockY() + rnd.nextInt(-3, 2);
                int z = loc.getBlockZ() + rnd.nextInt(-r, r + 1);
                if (y < w.getMinHeight() || y > w.getMaxHeight()) continue;
                Block b = w.getBlockAt(x, y, z);
                if (b.getType() == Material.WATER && b.getBlockData() instanceof Waterlogged
                        && ((Waterlogged) b.getBlockData()).isWaterlogged()) {
                    continue; // waterlogged blocks are not frozen
                }
                if (b.getType() == Material.WATER) {
                    // only surface water freezes, not the whole ocean
                    if (b.getRelative(0, 1, 0).getType() == Material.WATER) continue;
                    // shallow check: if there is water far below, still allow surface ice
                    b.setType(Material.ICE);
                }
            }
        }
    }
}
