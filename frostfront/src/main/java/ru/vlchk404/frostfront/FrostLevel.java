package ru.vlchk404.frostfront;

/**
 * The six frost levels. Temperature at day/night in degrees Celsius.
 */
public enum FrostLevel {
    THAW(0, "Оттепель", "§e", 4, -4, 0),
    FROST(1, "Иней", "§b", -3, -10, 0),
    FREEZE(2, "Заморозки", "§3", -8, -16, -1),
    STORM(3, "Метель", "§9", -13, -22, -2),
    SEVERE(4, "Стужа", "§5", -18, -28, -4),
    LUTOY(5, "Лютый мороз", "§c", -24, -35, -5);

    public final int level;
    public final String title;
    public final String color;
    public final int dayTemp;
    public final int nightTemp;
    public final int wind;

    FrostLevel(int level, String title, String color, int dayTemp, int nightTemp, int wind) {
        this.level = level;
        this.title = title;
        this.color = color;
        this.dayTemp = dayTemp;
        this.nightTemp = nightTemp;
        this.wind = wind;
    }

    /**
     * Temperature for a given time of day (0..23999). Warmest at noon (6000),
     * coldest at midnight (18000), smooth cosine curve between dayTemp and nightTemp.
     */
    public double tempAt(long timeOfDay) {
        long t = ((timeOfDay % 24000) + 24000) % 24000;
        double k = (Math.cos((t - 6000) * 2.0 * Math.PI / 24000.0) + 1.0) / 2.0;
        return nightTemp + (dayTemp - nightTemp) * k;
    }

    public static FrostLevel of(int level) {
        int i = Math.max(0, Math.min(levels().length - 1, level));
        return FrostLevel.values()[i];
    }

    public static FrostLevel[] levels() {
        return values();
    }
}
