package ru.vlchk404.frostfront;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class StateAndLevelTest {

    @Test
    void effectiveLevelAppliesTempDropAndEventBoost() {
        FrostFrontState s = new FrostFrontState();
        s.setLevel(5);
        assertEquals(5, s.effectiveLevelAt(1000L));
        s.applyTempDrop(2, 60_000L);
        assertEquals(3, s.effectiveLevelAt(System.currentTimeMillis()), "great hearth drops 2 levels");
        assertEquals(5, s.effectiveLevelAt(System.currentTimeMillis() + 70_000L), "drop expires");
    }

    @Test
    void effectiveLevelClamps() {
        FrostFrontState s = new FrostFrontState();
        s.setLevel(0);
        s.applyTempDrop(3, 60_000L);
        assertEquals(0, s.effectiveLevelAt(System.currentTimeMillis()), "never below 0");
        FrostFrontState s2 = new FrostFrontState();
        s2.setLevel(5);
        s2.applyEventBoost(2, 60_000L);
        assertEquals(5, s2.effectiveLevelAt(System.currentTimeMillis()), "never above 5");
    }

    @Test
    void setLevelClampsAndGiftTracksLowercase() {
        FrostFrontState s = new FrostFrontState();
        s.setLevel(99);
        assertEquals(5, s.level());
        s.setLevel(-5);
        assertEquals(0, s.level());
        assertFalse(s.isGifted("Vlchk404"));
        s.markGifted("Vlchk404");
        assertTrue(s.isGifted("Vlchk404"));
        assertTrue(s.isGifted("vlchk404"));
    }

    @Test
    void levelForDayClampsOutOfRangeInputs() {
        assertEquals(FrostLevel.THAW, FrostLevel.of(-3));
        assertEquals(FrostLevel.LUTOY, FrostLevel.of(99));
        for (int i = 0; i <= 5; i++) assertEquals(i, FrostLevel.of(i).level);
    }

    @Test
    void temperatureCurveIsWarmestAtNoonColdestAtMidnight() {
        for (FrostLevel l : FrostLevel.values()) {
            double noon = l.tempAt(6000);
            double midnight = l.tempAt(18000);
            assertEquals(l.dayTemp, noon, 1e-6, l + " noon");
            assertEquals(l.nightTemp, midnight, 1e-6, l + " midnight");
            assertTrue(noon > midnight, "day warmer than night");
            // the curve is periodic and accepts out-of-range times
            assertEquals(l.tempAt(6000), l.tempAt(30000), 1e-6);
            assertEquals(l.tempAt(6000), l.tempAt(-18000), 1e-6);
        }
    }

    @Test
    void levelTemperaturesGetColderAsFrontGrows() {
        double prev = Double.MAX_VALUE;
        for (FrostLevel l : FrostLevel.values()) {
            double avg = (l.dayTemp + l.nightTemp) / 2.0;
            assertTrue(avg < prev, l + " must be colder than the previous level");
            prev = avg;
        }
    }
}
