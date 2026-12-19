package ru.vlchk404.frostfront;

import org.bukkit.Material;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HeatersTest {

    @Test
    void heaterBlocksAreTheFurnaceFamilyOnly() {
        assertTrue(Heaters.isHeaterBlock(Material.FURNACE));
        assertTrue(Heaters.isHeaterBlock(Material.SMOKER));
        assertTrue(Heaters.isHeaterBlock(Material.BLAST_FURNACE));
        assertFalse(Heaters.isHeaterBlock(Material.CAMPFIRE));
        assertFalse(Heaters.isHeaterBlock(Material.LANTERN));
        assertFalse(Heaters.isHeaterBlock(Material.STONE));
        assertFalse(Heaters.isHeaterBlock(Material.AIR));
    }

    @Test
    void copperCapAddsHeatToLitHeater() {
        Heaters.Def furnace = new Heaters.Def(6.0, 4.0, 1.0, 2.0);
        assertEquals(6.0, Heaters.heat(furnace, false), 1e-9);
        assertEquals(8.0, Heaters.heat(furnace, true), 1e-9);
        Heaters.Def blast = new Heaters.Def(8.0, 6.0, 2.0, 1.0);
        assertEquals(8.0, Heaters.heat(blast, false), 1e-9);
        assertEquals(9.0, Heaters.heat(blast, true), 1e-9);
        assertEquals(0.0, Heaters.heat(null, true), 1e-9);
    }

    @Test
    void blastFurnaceBurnsFuelTwiceAsFast() {
        // 1 coal = 1600 ticks -> furnace 1600, blast furnace 800
        assertEquals(1600, Heaters.burnTicks(1600, 1.0));
        assertEquals(800, Heaters.burnTicks(1600, 2.0));
        // 1 live coal = 4800 ticks -> furnace 4800, blast furnace 2400
        assertEquals(4800, Heaters.burnTicks(4800, 1.0));
        assertEquals(2400, Heaters.burnTicks(4800, 2.0));
    }

    @Test
    void burnTicksClampsToVanillaLimits() {
        assertEquals(20, Heaters.burnTicks(1, 1000.0), "never below 1 second");
        assertEquals(32000, Heaters.burnTicks(1_000_000, 1.0), "never above Short.MAX");
        assertEquals(16000, Heaters.burnTicks(1600, 0.0), "zero burn rate is treated as 0.1");
    }

    @Test
    void configDefinesOnlyCopperCapAndSanityOfTypes() {
        Config cfg = TestConfig.load();
        assertEquals(java.util.List.of("COPPER_BLOCK"), cfg.heaterCapBlocks);
        assertEquals(1600, cfg.heaterFuelTicks.get("COAL"));
        assertEquals(1600, cfg.heaterFuelTicks.get("CHARCOAL"));
        assertEquals(4800, cfg.heaterFuelTicks.get("LIVE_COAL"));
        assertEquals(2400, cfg.heaterFuelTicks.get("BLAZE_ROD"));
    }
}
