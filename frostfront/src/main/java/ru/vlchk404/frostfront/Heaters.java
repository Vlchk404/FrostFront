package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Furnace;
import org.bukkit.entity.Player;
import org.bukkit.inventory.FurnaceInventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Vanilla furnaces, blast furnaces and smokers as room heaters.
 *
 * Every lit furnace warms its room while it burns fuel (a furnace smelting
 * something is lit, so it heats automatically; fuel goes in through the
 * normal furnace GUI).
 *
 * Put a copper block on top: the heater becomes a pure stove: it keeps burning
 * whatever sits in the fuel slot even with nothing to smelt, and radiates a
 * little more heat.
 *
 * Power by type: furnace and smoker heat radius 4 with heat 5-6; blast furnace
 * heats radius 6 with heat 8 but burns fuel twice as fast.
 */
public final class Heaters {

    public static final class Def {
        public final double heat;
        public final double radius;
        public final double burnRate;
        public final double capHeat;

        public Def(double heat, double radius, double burnRate, double capHeat) {
            this.heat = heat;
            this.radius = radius;
            this.burnRate = burnRate;
            this.capHeat = capHeat;
        }
    }

    private final JavaPlugin plugin;
    private final boolean enabled;
    private final Map<Material, Def> defs = new HashMap<>();
    private final Set<Material> capBlocks = new HashSet<>();
    private final Map<String, Integer> fuelTicks = new HashMap<>();

    public Heaters(JavaPlugin plugin, Config cfg) {
        this.plugin = plugin;
        this.enabled = cfg.heatersEnabled;
        defs.put(Material.FURNACE, new Def(6.0, 4.0, 1.0, 2.0));
        defs.put(Material.SMOKER, new Def(5.0, 4.0, 1.0, 2.0));
        defs.put(Material.BLAST_FURNACE, new Def(8.0, 6.0, 2.0, 1.0));
        // config overrides: heaters.types.<block>.heat/radius/burn-rate/cap-heat
        for (Material m : new HashSet<>(defs.keySet())) {
            String p = "heaters.types." + m.name() + ".";
            Def d = defs.get(m);
            defs.put(m, new Def(
                    cfg.raw.getDouble(p + "heat", d.heat),
                    cfg.raw.getDouble(p + "radius", d.radius),
                    cfg.raw.getDouble(p + "burn-rate", d.burnRate),
                    cfg.raw.getDouble(p + "cap-heat", d.capHeat)));
        }
        for (String s : cfg.heaterCapBlocks) {
            try {
                capBlocks.add(Material.valueOf(s));
            } catch (IllegalArgumentException ignored) {
            }
        }
        if (capBlocks.isEmpty()) {
            capBlocks.add(Material.IRON_BLOCK);
            capBlocks.add(Material.COPPER_BLOCK);
        }
        fuelTicks.put("COAL", 1600);
        fuelTicks.put("CHARCOAL", 1600);
        fuelTicks.put("LIVE_COAL", 4800);
        fuelTicks.put("BLAZE_ROD", 2400);
        fuelTicks.putAll(cfg.heaterFuelTicks);
    }

    public static boolean isHeaterBlock(Material m) {
        return m == Material.FURNACE || m == Material.BLAST_FURNACE || m == Material.SMOKER;
    }

    public boolean isHeater(Block b) {
        return b != null && enabled && isHeaterBlock(b.getType());
    }

    public Def defOf(Block b) {
        return defs.get(b.getType());
    }

    public boolean isCapped(Block b) {
        return capBlocks.contains(b.getRelative(0, 1, 0).getType());
    }

    /** Burn time in ticks for a fuel item, 0 if it is not heater fuel. */
    public int fuelTicks(ItemStack it) {
        if (it == null || it.getType().isAir()) return 0;
        if (Items.LIVE_COAL_ID.equals(itemId(it))) {
            return fuelTicks.getOrDefault("LIVE_COAL", 4800);
        }
        Integer v = fuelTicks.get(it.getType().name());
        return v == null ? 0 : v;
    }

    private static String itemId(ItemStack s) {
        if (s == null || s.getType().isAir()) return null;
        var m = s.getItemMeta();
        if (m == null) return null;
        return m.getPersistentDataContainer().get(new NamespacedKey("frostfront", "item"), PersistentDataType.STRING);
    }

    /** Heat a heater radiates right now, 0 if it is unlit. */
    public double heatOf(Block b) {
        Def d = defs.get(b.getType());
        if (d == null || !enabled) return 0;
        if (!isLit(b)) return 0;
        return heat(d, isCapped(b));
    }

    /** Pure heat calculation: base heat of a lit heater plus the copper-cap bonus. */
    public static double heat(Def d, boolean capped) {
        if (d == null) return 0;
        return d.heat + (capped ? d.capHeat : 0);
    }

    /** Pure burn duration in ticks for a fuel item at a heater's burn rate. */
    public static int burnTicks(int fuelTicks, double burnRate) {
        double rate = Math.max(0.1, burnRate);
        return (int) Math.min(32000, Math.max(20, Math.round(fuelTicks / rate)));
    }

    public double radiusOf(Block b) {
        Def d = defs.get(b.getType());
        return d == null || !enabled ? 0 : d.radius;
    }

    private boolean isLit(Block b) {
        return b.getBlockData() instanceof org.bukkit.block.data.Lightable l && l.isLit();
    }

    // ---- events ----

    /** Every other second: keep capped heaters burning from the fuel slot, even with nothing to smelt. */
    public void tick(int secondCounter) {
        if (!enabled || secondCounter % 2 != 0) return;
        Set<String> seen = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            var base = p.getLocation().getChunk();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    var ch = base.getWorld().getChunkAt(base.getX() + dx, base.getZ() + dz);
                    if (!ch.isLoaded()) continue;
                    if (!seen.add(ch.getWorld().getName() + ":" + ch.getX() + ":" + ch.getZ())) continue;
                    for (BlockState st : ch.getTileEntities()) {
                        if (!isHeaterBlock(st.getType())) continue;
                        Block b = st.getBlock();
                        if (isCapped(b)) topUpCapped(b);
                    }
                }
            }
        }
    }

    private void topUpCapped(Block b) {
        if (!(b.getState() instanceof Furnace f)) return;
        if (f.getBurnTime() > 0) return;
        Def d = defOf(b);
        FurnaceInventory inv = f.getInventory();
        ItemStack fuel = inv.getFuel();
        if (fuel == null || fuel.getType().isAir()) return;
        int ticks = fuelTicks(fuel);
        if (ticks <= 0) return;
        int burn = burnTicks(ticks, d.burnRate);
        fuel.setAmount(fuel.getAmount() - 1);
        inv.setFuel(fuel.getAmount() <= 0 ? null : fuel);
        f.setBurnTime((short) burn);
        if (b.getBlockData() instanceof org.bukkit.block.data.Lightable l && !l.isLit()) {
            l.setLit(true);
            b.setBlockData(l);
        }
        f.update(true, false);
    }
}
