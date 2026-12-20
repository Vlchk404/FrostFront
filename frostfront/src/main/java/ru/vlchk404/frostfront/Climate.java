package ru.vlchk404.frostfront;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.Lightable;

/**
 * Computes local climate: outdoor temperature, shelter bonus, heat from blocks.
 */
public final class Climate {

    private final Config cfg;
    private Heaters heaters; // optional; set by the plugin once wired

    public Climate(Config cfg) {
        this.cfg = cfg;
    }

    public void setHeaters(Heaters h) { this.heaters = h; }

    /** Heater definition at a block (furnace family), or null. */
    private Heaters.Def heaterDef(Block b) {
        if (heaters == null || !heaters.isHeater(b)) return null;
        return heaters.defOf(b);
    }

    /** Outdoor air temperature at the player's position for the current front level. */
    public double airTemp(World w, Location loc, FrostLevel level) {
        double base = level.tempAt(w.getTime());
        // Snow/ice biomes are slightly colder, desert slightly warmer — a small nod to terrain.
        double biomeAdj = 0;
        try {
            Block b = w.getHighestBlockAt(loc);
            double t = b.getTemperature();
            if (t <= 0.0) biomeAdj = -1.0;
            else if (t >= 1.5) biomeAdj = 1.0;
        } catch (Throwable ignored) {
        }
        return base + biomeAdj;
    }

    /** True if the block above has a roof within the configured scan height. */
    public boolean hasRoof(World w, Location loc) {
        return hasRoof(w, loc, 0);
    }

    /**
     * Roof check with a radius: every column within radius must be covered at
     * some height up to roofScanHeight. Radius 0 = single column, radius 1 =
     * all 3x3 columns (a 1-block hole is not a shelter).
     */
    public boolean hasRoof(World w, Location loc, int radius) {
        int x = loc.getBlockX();
        int z = loc.getBlockZ();
        int y = loc.getBlockY();
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                boolean covered = false;
                for (int dy = 1; dy <= cfg.roofScanHeight; dy++) {
                    Block b = w.getBlockAt(x + dx, y + dy, z + dz);
                    if (!b.isEmpty() && b.isSolid()) {
                        covered = true;
                        break;
                    }
                }
                if (!covered) return false;
            }
        }
        return true;
    }

    /** Roof and shelter state at one location, computed in a single pass. */
    public record Shelter(boolean roofed, boolean sheltered) {
        public static final Shelter OPEN = new Shelter(false, false);
    }

    public Shelter shelter(World w, Location loc) {
        if (!hasRoof(w, loc, cfg.roofRadius)) return Shelter.OPEN;
        return new Shelter(true, hasWalls(w, loc));
    }

    /** True if the player is enclosed: roof (3x3 by default) plus walls all around. */
    public boolean isSheltered(World w, Location loc) {
        return shelter(w, loc).sheltered();
    }

    private boolean hasWalls(World w, Location loc) {
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();
        int r = cfg.wallScanRadius;
        int h = cfg.wallHeight;
        boolean north = false, south = false, east = false, west = false;
        for (int d = 1; d <= r; d++) {
            if (!north && wall(w, x, y, z - d, h)) north = true;
            if (!south && wall(w, x, y, z + d, h)) south = true;
            if (!east && wall(w, x + d, y, z, h)) east = true;
            if (!west && wall(w, x - d, y, z, h)) west = true;
            if (north && south && east && west) return true;
        }
        return false;
    }

    /** A wall must be full height: every block from feet level up to wallHeight solid. */
    private boolean wall(World w, int x, int y, int z, int height) {
        for (int dy = 0; dy < height; dy++) {
            Block b = w.getBlockAt(x, y + dy, z);
            if (b.isEmpty() || !b.isSolid()) return false;
        }
        return true;
    }

    /** Depth bonus: +1 per depthStep blocks below depthStartY, up to depthMax. */
    public double depthBonus(Location loc) {
        int below = cfg.depthStartY - loc.getBlockY();
        if (below <= 0) return 0;
        double bonus = (double) below / cfg.depthStep;
        return Math.min(cfg.depthMax, bonus);
    }

    /** Heat from lit heat sources around the player. Strongest + half of the rest, capped. */
    public double heatFromBlocks(World w, Location loc) {
        double best = 0;
        double sumOthers = 0;
        int r = 4;
        for (double[] def : cfg.heatSources.values()) {
            r = Math.max(r, (int) Math.ceil(def[1]));
        }
        if (heaters != null) {
            r = Math.max(r, 6);
        }
        int x = loc.getBlockX(), y = loc.getBlockY(), z = loc.getBlockZ();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    Block b = w.getBlockAt(x + dx, y + dy, z + dz);
                    double[] def = cfg.heatSources.get(b.getType().name());
                    double radius, heat0;
                    if (def != null) {
                        if (def[0] <= 0) continue;
                        radius = def[1];
                        heat0 = def[0];
                    } else if (heaterDef(b) != null) {
                        radius = heaters.radiusOf(b);
                        heat0 = heaters.defOf(b).heat;
                    } else {
                        continue;
                    }
                    double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
                    if (dist > radius) continue;
                    double h;
                    if (def != null) {
                        h = heatOf(b);
                    } else {
                        h = heaters.heatOf(b); // 0 when unlit
                    }
                    if (h <= 0) continue;
                    // closer is stronger: full heat at the block, cfg.heatFalloff at the edge
                    double k = radius > 0 ? Math.min(1.0, dist / radius) : 0;
                    h *= 1.0 - (1.0 - cfg.heatFalloff) * k;
                    if (h > best) {
                        if (best > 0) sumOthers += best;
                        best = h;
                    } else {
                        sumOthers += h;
                    }
                }
            }
        }
        return best + sumOthers * 0.5;
    }

    private double heatOf(Block b) {
        double[] def = cfg.heatSources.get(b.getType().name());
        if (def == null) return 0;
        BlockData data = b.getBlockData();
        // Unlit campfires and furnaces do not warm.
        if (data instanceof Lightable l && !l.isLit()) return 0;
        return def[0];
    }
}
