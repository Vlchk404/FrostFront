package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Emulates blizzard visibility: changes per-player chunk send distance by level.
 * Does not touch simulation distance or unload chunks on the server.
 */
public final class Visibility {

    private final JavaPlugin plugin;
    private final Config cfg;

    public Visibility(JavaPlugin plugin, Config cfg) {
        this.plugin = plugin;
        this.cfg = cfg;
    }

    public void apply(int level) {
        if (!cfg.visibilityEnabled) return;
        int dist = cfg.visibilityByLevel[Math.max(0, Math.min(5, level))];
        if (dist < 5) dist = 5;
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setSendViewDistance(dist);
        }
    }

    public void restoreAll() {
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setSendViewDistance(Bukkit.getViewDistance());
        }
    }
}
