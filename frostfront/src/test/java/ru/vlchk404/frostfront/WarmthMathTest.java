package ru.vlchk404.frostfront;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WarmthMathTest {

    private static double[] drainPerSecond(Config cfg, int level) {
        // single tick from full warmth, outdoors, no clothes, standing still
        double next = WarmthMath.nextWarmth(cfg, 100.0, level, -20, 0, 0, false, 0, false, false, false, false);
        return new double[]{100.0 - next};
    }

    @Test
    void outsideDrainMatchesShippedTable() {
        Config cfg = TestConfig.load();
        double[] expected = {0.06, 0.15, 0.30, 0.50, 0.90, 1.60};
        for (int lvl = 0; lvl <= 5; lvl++) {
            assertEquals(expected[lvl], cfg.outsideDrain[lvl], 1e-9, "drain table level " + lvl);
        }
    }

    @Test
    void fireAlwaysWarms() {
        Config cfg = TestConfig.load();
        double w = WarmthMath.nextWarmth(cfg, 30, 5, -30, 0, 5.0, false, 0, false, false, false, false);
        assertEquals(35.0, w, 1e-9, "warmFire +5 at heat>=3");
    }

    @Test
    void shelterWarmsWhenWarmEnough() {
        Config cfg = TestConfig.load();
        assertEquals(52.0, WarmthMath.nextWarmth(cfg, 50, 0, 0, 0, 0, true, 0, false, false, false, false), 1e-9);
    }

    @Test
    void shelterCoolsWhenCold() {
        Config cfg = TestConfig.load();
        double w = WarmthMath.nextWarmth(cfg, 50, 5, -30, 0, 0, true, 0, false, false, false, false);
        assertTrue(w < 50.0, "cold shelter cools slowly");
        assertTrue(w > 40.0, "but much slower than outdoors");
    }

    @Test
    void fullFlameSetProtectsAtLevel4And5Only() {
        Config cfg = TestConfig.load();
        double at4 = WarmthMath.nextWarmth(cfg, 50, 4, -2, 0, 0, false, 0, true, false, false, false);
        assertTrue(at4 >= 50.0, "flame set at level 4 does not lose warmth when eff >= -2");
        double at3 = WarmthMath.nextWarmth(cfg, 50, 3, -20, 0, 0, false, 0, true, false, false, false);
        assertTrue(at3 < 50.0, "flame set does not protect at level 3");
    }

    @Test
    void clothesSlowTheDrainUpToCap() {
        Config cfg = TestConfig.load();
        double bare = WarmthMath.nextWarmth(cfg, 100, 3, -20, 0, 0, false, 0, false, false, false, false);
        double quilted = WarmthMath.nextWarmth(cfg, 100, 3, -20, 13, 0, false, 0, false, false, false, false);
        assertTrue(quilted > bare);
        // 13 degrees * 2% = 26% reduction; eff -20 gives the low-temp boost, standing still gives
        // the movement penalty
        double boost = 1.0 + (-10 - (-20)) * cfg.lowTempDrainBoost;
        double expected = 100.0 - cfg.outsideDrain[3] * boost * (1.0 - 13 * cfg.clothingDrainReductionPerDegree) * cfg.moveDrainStill;
        assertEquals(expected, quilted, 1e-9);
    }

    @Test
    void sprintSlowsDrainMoreThanWalkingAndStanding() {
        Config cfg = TestConfig.load();
        double still = WarmthMath.nextWarmth(cfg, 100, 2, -20, 0, 0, false, 0, false, false, false, false);
        double walk = WarmthMath.nextWarmth(cfg, 100, 2, -20, 0, 0, false, 0, false, false, true, false);
        double sprint = WarmthMath.nextWarmth(cfg, 100, 2, -20, 0, 0, false, 0, false, true, false, false);
        assertTrue(still < walk, "standing cools fastest");
        assertTrue(walk < sprint, "sprinting cools slowest");
    }

    @Test
    void glidingDoublesTheDrain() {
        Config cfg = TestConfig.load();
        double walk = WarmthMath.nextWarmth(cfg, 100, 3, -20, 0, 0, false, 0, false, false, true, false);
        double glide = WarmthMath.nextWarmth(cfg, 100, 3, -20, 0, 0, false, 0, false, false, true, true);
        assertEquals(100.0 - (100.0 - walk) * cfg.elytraGlideDrainMult, glide, 1e-9);
    }

    @Test
    void warmthNeverLeavesZeroHundred() {
        Config cfg = TestConfig.load();
        double w = WarmthMath.nextWarmth(cfg, 0.1, 5, -40, 0, 0, false, 0, false, false, false, false);
        assertEquals(0.0, w, 1e-9);
        double full = WarmthMath.nextWarmth(cfg, 99.9, 5, -40, 0, 5.0, false, 0, false, false, false, false);
        assertEquals(100.0, full, 1e-9);
    }

    @Test
    void drainGrowsAsFrostLevelGrows() {
        Config cfg = TestConfig.load();
        double prev = -1;
        for (int lvl = 0; lvl <= 5; lvl++) {
            double d = drainPerSecond(cfg, lvl)[0];
            assertTrue(d > prev, "drain grows with level at " + lvl);
            prev = d;
        }
    }

    @Test
    void lowTemperatureBoostKicksInBelowMinusTen() {
        Config cfg = TestConfig.load();
        double mild = WarmthMath.nextWarmth(cfg, 100, 3, -10, 0, 0, false, 0, false, false, false, false);
        double cold = WarmthMath.nextWarmth(cfg, 100, 3, -20, 0, 0, false, 0, false, false, false, false);
        double base = cfg.outsideDrain[3] * cfg.moveDrainStill;
        assertEquals(100.0 - base, mild, 1e-9);
        assertEquals(100.0 - base * (1.0 + 10 * cfg.lowTempDrainBoost), cold, 1e-9);
    }
}
