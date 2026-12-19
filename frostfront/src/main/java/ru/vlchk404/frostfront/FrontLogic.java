package ru.vlchk404.frostfront;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Pure schedule math shared by FrontScheduler and Border; no Bukkit dependencies.
 */
public final class FrontLogic {

    private FrontLogic() {
    }

    /** Season day: 1 on the start date, 2 the next day, never below 1. */
    public static int dayOf(LocalDate seasonStart, LocalDate today) {
        if (seasonStart == null || today == null) return 1;
        long d = ChronoUnit.DAYS.between(seasonStart, today);
        return (int) Math.max(1, d + 1);
    }

    /** Level for a season day: last schedule entry with day <= given day, else 0. */
    public static int levelForDay(List<int[]> schedule, int day) {
        int lvl = 0;
        if (schedule == null) return lvl;
        for (int[] e : schedule) {
            if (day >= e[0]) lvl = e[1];
            else break;
        }
        return lvl;
    }

    /** Border radius for a season day: last schedule entry with day <= given day, else the start radius. */
    public static int radiusForDay(List<int[]> schedule, int startRadius, int day) {
        int r = startRadius;
        if (schedule == null) return r;
        for (int[] e : schedule) {
            if (day >= e[0]) r = e[1];
            else break;
        }
        return r;
    }
}
