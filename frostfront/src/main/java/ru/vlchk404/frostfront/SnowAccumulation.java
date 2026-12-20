package ru.vlchk404.frostfront;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Controls how fast snow builds up on the ground, per frost level.
 * Vanilla fires BlockFormEvent for each new snow layer (and ice); we keep it
 * with a probability that rises with the front level.
 */
public final class SnowAccumulation implements Listener {

    private final Config cfg;
    private final FrostFrontState state;

    public SnowAccumulation(JavaPlugin plugin, Config cfg, FrostFrontState state) {
        this.cfg = cfg;
        this.state = state;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onForm(BlockFormEvent e) {
        Material m = e.getNewState().getType();
        if (m != Material.SNOW && m != Material.SNOW_BLOCK) return;
        if (state.snowDisabled()) {
            e.setCancelled(true);
            return;
        }
        int lvl = Math.max(0, Math.min(5, state.effectiveLevel()));
        double chance = cfg.snowAccumulationChance[lvl];
        if (chance <= 0) {
            e.setCancelled(true);
            return;
        }
        if (chance < 1.0 && Math.random() > chance) {
            e.setCancelled(true);
        }
    }
}
