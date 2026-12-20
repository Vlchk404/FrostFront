package ru.vlchk404.frostfront;

import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Persistent state: current frost level, season start date, per-player misc.
 */
public final class FrostFrontState {

    private final JavaPlugin plugin;
    private final File file;
    private int level = 0;
    private String seasonStart = "";
    private boolean seenLutoy = false;
    private int lastAutoLevel = -1;
    private int lastAutoDay = -1;
    private long tempDropUntil = 0; // epoch ms: temporary level reduction (great hearth) ends
    private int tempDropLevels = 0;
    private long eventUntil = 0; // epoch ms: temporary storm event ends
    private int eventBoost = 0;
    private boolean snowDisabled = false;
    private boolean auto = true;
    private int lastBorderDay = -1;
    private int lastBorderRadius = -1;
    private final java.util.Set<String> gifted = new java.util.HashSet<>();
    private final java.util.List<Oasis> oases = new java.util.ArrayList<>();
    // Package-private ctor for unit tests: no plugin, save() becomes a no-op.
    FrostFrontState() {
        this.plugin = null;
        this.file = null;
    }

    /** A temporary warm spot from the thaw scroll: centre, radius, bonus and expiry. */
    public static final class Oasis {
        public String world;
        public double x, y, z;
        public double radius;
        public double bonus;
        public long until;

        public Oasis(String world, double x, double y, double z, double radius, double bonus, long until) {
            this.world = world; this.x = x; this.y = y; this.z = z;
            this.radius = radius; this.bonus = bonus; this.until = until;
        }
    }

    public FrostFrontState(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "state.yml");
    }

    public void load() {
        if (file == null) return;
        if (!file.exists()) {
            seasonStart = LocalDate.now().toString();
            save();
            return;
        }
        FileConfiguration y = YamlConfiguration.loadConfiguration(file);
        level = y.getInt("level", 0);
        seasonStart = y.getString("season-start", "");
        seenLutoy = y.getBoolean("seen-lutoy", false);
        lastAutoLevel = y.getInt("last-auto-level", -1);
        lastAutoDay = y.getInt("last-auto-day", -1);
        tempDropUntil = y.getLong("temp-drop-until", 0);
        tempDropLevels = y.getInt("temp-drop-levels", 0);
        eventUntil = y.getLong("event-until", 0);
        eventBoost = y.getInt("event-boost", 0);
        snowDisabled = y.getBoolean("snow-disabled", false);
        auto = y.getBoolean("auto", true);
        lastBorderDay = y.getInt("last-border-day", -1);
        lastBorderRadius = y.getInt("last-border-radius", -1);
        gifted.clear();
        gifted.addAll(y.getStringList("gifted"));
        oases.clear();
        if (y.isList("oases")) {
            for (var m : y.getMapList("oases")) {
                Object w = m.get("world");
                if (!(w instanceof String ws)) continue;
                oases.add(new Oasis(ws,
                        num(m.get("x")), num(m.get("y")), num(m.get("z")),
                        num(m.get("radius")), num(m.get("bonus")),
                        m.get("until") instanceof Number n ? n.longValue() : 0L));
            }
        }
        if (seasonStart == null || seasonStart.isBlank()) {
            seasonStart = LocalDate.now().toString();
            save();
        }
    }

    public void save() {
        if (file == null) return;
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            FileConfiguration y = new YamlConfiguration();
            y.set("level", level);
            y.set("season-start", seasonStart);
            y.set("seen-lutoy", seenLutoy);
            y.set("last-auto-level", lastAutoLevel);
            y.set("last-auto-day", lastAutoDay);
            y.set("temp-drop-until", tempDropUntil);
            y.set("temp-drop-levels", tempDropLevels);
            y.set("event-until", eventUntil);
            y.set("event-boost", eventBoost);
            y.set("snow-disabled", snowDisabled);
            y.set("auto", auto);
            y.set("last-border-day", lastBorderDay);
            y.set("last-border-radius", lastBorderRadius);
            y.set("gifted", new java.util.ArrayList<>(gifted));
            var list = new java.util.ArrayList<java.util.Map<String, Object>>();
            for (Oasis o : oases) {
                var m = new java.util.HashMap<String, Object>();
                m.put("world", o.world);
                m.put("x", o.x); m.put("y", o.y); m.put("z", o.z);
                m.put("radius", o.radius); m.put("bonus", o.bonus); m.put("until", o.until);
                list.add(m);
            }
            y.set("oases", list);
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("Не удалось сохранить state.yml: " + e.getMessage());
        }
    }

    public int level() { return level; }
    public void setLevel(int l) { this.level = Math.max(0, Math.min(5, l)); }

    public String seasonStart() { return seasonStart; }
    public void setSeasonStart(String s) { this.seasonStart = s; }

    public LocalDate seasonStartDate() {
        try {
            return LocalDate.parse(seasonStart);
        } catch (DateTimeParseException | NullPointerException e) {
            return null;
        }
    }

    public boolean seenLutoy() { return seenLutoy; }
    public void markLutoy() { seenLutoy = true; }

    public int lastAutoLevel() { return lastAutoLevel; }
    public void setLastAutoLevel(int l) { lastAutoLevel = l; }

    public int lastAutoDay() { return lastAutoDay; }
    public void setLastAutoDay(int d) { lastAutoDay = d; }

    /** Temporary reduction of the frost level (great hearth). */
    public int effectiveLevel() {
        return effectiveLevelAt(System.currentTimeMillis());
    }

    /** Effective level at a given epoch-ms instant (pure, testable). */
    public int effectiveLevelAt(long nowMs) {
        int l = level;
        if (nowMs < tempDropUntil) l -= tempDropLevels;
        if (nowMs < eventUntil) l += eventBoost;
        return Math.max(0, Math.min(5, l));
    }

    public void applyEventBoost(int levels, long millis) {
        eventBoost = levels;
        eventUntil = System.currentTimeMillis() + millis;
    }

    public long eventUntil() { return eventUntil; }
    public int eventBoost() { return eventBoost; }

    /** Clears a finished event boost (keeps the stored state tidy on restart). */
    public void clearEvent() {
        eventBoost = 0;
        eventUntil = 0;
    }

    public boolean snowDisabled() { return snowDisabled; }
    public void setSnowDisabled(boolean v) { snowDisabled = v; }

    public boolean auto() { return auto; }
    public void setAuto(boolean v) { auto = v; }

    public boolean isGifted(String name) { return gifted.contains(name.toLowerCase()); }
    public void markGifted(String name) { gifted.add(name.toLowerCase()); }

    public int lastBorderDay() { return lastBorderDay; }
    public void setLastBorderDay(int v) { this.lastBorderDay = v; }
    public int lastBorderRadius() { return lastBorderRadius; }
    public void setLastBorderRadius(int v) { this.lastBorderRadius = v; }

    public boolean eventActive() {
        return System.currentTimeMillis() < eventUntil;
    }

    public void applyTempDrop(int levels, long millis) {
        tempDropLevels = levels;
        tempDropUntil = System.currentTimeMillis() + millis;
    }

    public long tempDropUntil() { return tempDropUntil; }

    private static double num(Object o) {
        return o instanceof Number n ? n.doubleValue() : 0.0;
    }

    /** Adds a warm oasis (thaw scroll). */
    public void addOasis(String world, org.bukkit.Location loc, double radius, double bonus, long durationMs) {
        oases.add(new Oasis(world, loc.getX(), loc.getY(), loc.getZ(), radius, bonus,
                System.currentTimeMillis() + durationMs));
    }

    /** Removes expired oases; true if anything was removed. */
    public boolean pruneOases() {
        long now = System.currentTimeMillis();
        return oases.removeIf(o -> o.until <= now);
    }

    /** Extra degrees at a location from active oases (best one applies). */
    public double oasisBonus(org.bukkit.World world, org.bukkit.Location loc) {
        if (oases.isEmpty()) return 0;
        long now = System.currentTimeMillis();
        double best = 0;
        for (Oasis o : oases) {
            if (o.until <= now) continue;
            if (!o.world.equals(world.getName())) continue;
            double dx = loc.getX() - o.x, dz = loc.getZ() - o.z;
            double dy = loc.getY() - o.y;
            if (dx * dx + dy * dy + dz * dz > o.radius * o.radius) continue;
            if (o.bonus > best) best = o.bonus;
        }
        return best;
    }
}
