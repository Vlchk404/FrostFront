package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Applies the frost schedule from config based on the season day.
 */
public final class FrontScheduler {

    private final Config cfg;
    private final FrostFrontState state;
    private final JavaPlugin plugin;

    public FrontScheduler(Config cfg, FrostFrontState state, JavaPlugin plugin) {
        this.cfg = cfg;
        this.state = state;
        this.plugin = plugin;
    }

    public void tick() {
        if (!cfg.auto || !state.auto() || cfg.schedule.isEmpty()) return;
        int day = seasonDay();
        int target = levelForDay(day);
        // Apply the schedule when the season day changes (manual /frost set holds within the day).
        if (day != state.lastAutoDay()) {
            state.setLastAutoDay(day);
            state.save();
            if (target != state.level()) {
                int old = state.level();
                state.setLevel(target);
                state.save();
                plugin.getServer().getScheduler().runTask(plugin, () -> {
                    if (plugin instanceof FrostFrontPlugin f) {
                        f.cutscene().play(target, old, true);
                        f.visibility().apply(target);
                    }
                });
            }
        }
    }

    private int seasonDay() {
        var start = state.seasonStartDate();
        if (start == null) return 1;
        long d = java.time.temporal.ChronoUnit.DAYS.between(start, java.time.LocalDate.now());
        return (int) Math.max(1, d + 1);
    }

    public int levelForDay(int day) {
        int lvl = 0;
        for (int[] e : cfg.schedule) {
            if (day >= e[0]) lvl = e[1];
            else break;
        }
        return lvl;
    }
}
