package ru.vlchk404.frostfront;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class FrostCommandParseTest {

    @Test
    void canonicalNamesAndAliases() {
        assertEquals("help", FrostCommand.canon("help"));
        assertEquals("help", FrostCommand.canon("h"));
        assertEquals("help", FrostCommand.canon("справка"));
        assertEquals("help", FrostCommand.canon("?"));

        assertEquals("status", FrostCommand.canon("status"));
        assertEquals("status", FrostCommand.canon("st"));
        assertEquals("status", FrostCommand.canon("статус"));
        assertEquals("status", FrostCommand.canon("СТАТУС"), "case-insensitive");

        assertEquals("give", FrostCommand.canon("выдать"));
        assertEquals("items", FrostCommand.canon("виды"));
        assertEquals("cutscene", FrostCommand.canon("сцена"));
        assertEquals("testmap", FrostCommand.canon("карта"));
        assertEquals("showcase", FrostCommand.canon("демо"));
        assertEquals("reload", FrostCommand.canon("rl"));
        assertEquals("selftest", FrostCommand.canon("тест"));
        assertEquals("border", FrostCommand.canon("граница"));
        assertEquals("snow", FrostCommand.canon("снег"));
        assertEquals("auto", FrostCommand.canon("авто"));
        assertEquals("set", FrostCommand.canon("уровень"));
        assertEquals("bogus", FrostCommand.canon("bogus"), "unknown stays unknown");
    }

    @Test
    void intParsing() {
        assertEquals(3, FrostCommand.parseInt("3"));
        assertEquals(-4, FrostCommand.parseInt("-4"));
        assertNull(FrostCommand.parseInt("abc"));
        assertNull(FrostCommand.parseInt(""));
        assertNull(FrostCommand.parseInt("99999999999999999999"));
    }

    @Test
    void toggleParsingRussianAndEnglish() {
        assertEquals(Boolean.TRUE, FrostCommand.parseToggle("on"));
        assertEquals(Boolean.TRUE, FrostCommand.parseToggle("ВКЛ"));
        assertEquals(Boolean.TRUE, FrostCommand.parseToggle("да"));
        assertEquals(Boolean.TRUE, FrostCommand.parseToggle("1"));
        assertEquals(Boolean.FALSE, FrostCommand.parseToggle("off"));
        assertEquals(Boolean.FALSE, FrostCommand.parseToggle("выкл"));
        assertEquals(Boolean.FALSE, FrostCommand.parseToggle("нет"));
        assertNull(FrostCommand.parseToggle("maybe"));
    }

    @Test
    void itemKindsCoverEveryGiveCategory() {
        List<String> kinds = FrostCommand.itemKinds();
        assertTrue(kinds.containsAll(List.of(
                "quilted-helmet", "quilted-chestplate", "quilted-leggings", "quilted-boots",
                "fur-helmet", "fur-chestplate", "fur-leggings", "fur-boots",
                "flame-helmet", "flame-chestplate", "flame-leggings", "flame-boots",
                "wool-padding", "fur-hide", "live-coal", "warm-stone", "hearth-charm", "thaw-scroll",
                "flax", "cotton-grass", "thyme", "fabric", "tea", "hand-warmer",
                "thermometer", "barometer", "bag", "elytra")));
        assertEquals(28, kinds.size());
    }

    @Test
    void stripColorsRemovesFormatting() {
        assertEquals("Живой уголь", FrostCommand.stripColors("§6Живой уголь"));
        assertEquals("abc", FrostCommand.stripColors("§l§cabc§r"));
    }
}
