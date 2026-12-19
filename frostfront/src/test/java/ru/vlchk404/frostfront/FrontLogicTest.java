package ru.vlchk404.frostfront;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrontLogicTest {

    @Test
    void dayOfCountsFromOneOnStartDate() {
        LocalDate start = LocalDate.of(2026, 12, 19);
        assertEquals(1, FrontLogic.dayOf(start, start));
        assertEquals(2, FrontLogic.dayOf(start, start.plusDays(1)));
        assertEquals(20, FrontLogic.dayOf(start, start.plusDays(19)));
        assertEquals(1, FrontLogic.dayOf(start, start.minusDays(5)), "before start clamps to day 1");
        assertEquals(1, FrontLogic.dayOf(null, start));
    }

    @Test
    void levelForDayUsesShippedSchedule() {
        Config cfg = TestConfig.load();
        // day 1-2: thaw, day 3: frost, day 7: storm, day 13: lutoy, day 20: thaw
        assertEquals(0, FrontLogic.levelForDay(cfg.schedule, 1));
        assertEquals(0, FrontLogic.levelForDay(cfg.schedule, 2));
        assertEquals(1, FrontLogic.levelForDay(cfg.schedule, 3), "day 3 is where cold starts");
        assertEquals(2, FrontLogic.levelForDay(cfg.schedule, 5));
        assertEquals(3, FrontLogic.levelForDay(cfg.schedule, 7));
        assertEquals(4, FrontLogic.levelForDay(cfg.schedule, 10));
        assertEquals(5, FrontLogic.levelForDay(cfg.schedule, 13));
        assertEquals(0, FrontLogic.levelForDay(cfg.schedule, 15));
        assertEquals(5, FrontLogic.levelForDay(cfg.schedule, 19));
        assertEquals(0, FrontLogic.levelForDay(cfg.schedule, 20));
        assertEquals(0, FrontLogic.levelForDay(cfg.schedule, 999), "after schedule stays at last level");
        assertEquals(0, FrontLogic.levelForDay(List.of(), 5));
        assertEquals(0, FrontLogic.levelForDay(null, 5));
    }

    @Test
    void radiusForDayGrowsFromStartAndJumpsOnDay3() {
        Config cfg = TestConfig.load();
        assertEquals(1000, FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, 1));
        assertEquals(1000, FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, 2));
        assertEquals(1250, FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, 3), "day 3 frost onset opens +250");
        assertEquals(1950, FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, 10));
        assertEquals(2900, FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, 20));
        assertEquals(2900, FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, 50));
    }

    @Test
    void borderScheduleIsMonotonic() {
        Config cfg = TestConfig.load();
        int prev = -1;
        for (int day = 1; day <= 25; day++) {
            int r = FrontLogic.radiusForDay(cfg.borderSchedule, cfg.borderStartRadius, day);
            assertTrue(r >= prev, "border must not shrink on day " + day);
            prev = r;
        }
    }

    @Test
    void scheduleIsSortedAndInRange() {
        Config cfg = TestConfig.load();
        assertFalse(cfg.schedule.isEmpty());
        int prevDay = 0;
        for (int[] e : cfg.schedule) {
            assertTrue(e[0] > prevDay, "schedule sorted ascending by day");
            prevDay = e[0];
            assertTrue(e[1] >= 0 && e[1] <= 5, "level 0..5");
        }
        assertFalse(cfg.borderSchedule.isEmpty());
        prevDay = 0;
        for (int[] e : cfg.borderSchedule) {
            assertTrue(e[0] > prevDay, "border schedule sorted ascending by day");
            prevDay = e[0];
            assertTrue(e[1] >= cfg.borderStartRadius, "border never below start radius");
        }
    }
}
