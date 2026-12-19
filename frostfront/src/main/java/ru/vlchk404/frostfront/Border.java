package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.WorldBorder;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * World border that grows with the season: starts at border.start-radius
 * (default 1000) and follows border.schedule (day -> radius). Growth is
 * animated over border.grow-seconds so it does not snap.
 *
 * State: the last applied day/radius live in state.yml so a restart does not
 * re-grow or shrink the border.
 */
public final class Border {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;

    public Border(JavaPlugin plugin, Config cfg, FrostFrontState state) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
    }

    private int day() {
        var start = state.seasonStartDate();
        if (start == null) return 1;
        long d = java.time.temporal.ChronoUnit.DAYS.between(start, java.time.LocalDate.now());
        return (int) Math.max(1, d + 1);
    }

    /** Radius the border should have at the given season day (diameter = 2 * radius). */
    public int radiusForDay(int day) {
        int r = cfg.borderStartRadius;
        for (int[] e : cfg.borderSchedule) {
            if (day >= e[0]) r = e[1];
            else break;
        }
        return r;
    }

    public void apply() {
        if (!cfg.borderEnabled) return;
        int day = day();
        int radius = radiusForDay(day);
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() != World.Environment.NORMAL) continue;
            WorldBorder b = w.getWorldBorder();
            double centerX = w.getSpawnLocation().getX();
            double centerZ = w.getSpawnLocation().getZ();
            b.setCenter(centerX, centerZ);
            double target = radius * 2.0;
            if (Math.abs(b.getSize() - target) < 1.0) continue;
            long ms = cfg.borderGrowSeconds * 1000L;
            if (ms > 0 && b.getSize() < target) {
                b.changeSize(target, ms);
                for (Player p : w.getPlayers()) {
                    p.sendMessage("§bГраница мира расширяется до радиуса §f" + radius + " §bблоков.");
                }
            } else {
                b.setSize(target);
            }
        }
    }

    /** Called from the scheduler tick: grow when the season day crosses a schedule entry. */
    public void tick() {
        if (!cfg.borderEnabled) return;
        int day = day();
        int radius = radiusForDay(day);
        if (day != state.lastBorderDay() || radius != state.lastBorderRadius()) {
            state.setLastBorderDay(day);
            state.setLastBorderRadius(radius);
            state.save();
            apply();
        }
    }
}
