package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.Furnace;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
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
 * something is lit, so it heats automatically).
 *
 * Two additions:
 *  - Right-click a cold heater with fuel (coal, charcoal, live coal, ...): it
 *    lights up without opening the GUI and without anything to smelt. Sneak +
 *    right-click opens the normal furnace screen.
 *  - Put a metal block on top (iron or copper): the heater becomes a pure stove:
 *    it keeps burning whatever sits in the fuel slot even with nothing to smelt,
 *    and radiates a little more heat.
 *
 * Power by type: furnace and smoker heat radius 4 with heat 6; blast furnace
 * heats radius 6 with heat 8 but burns fuel twice as fast.
 */
public final class Heaters implements Listener {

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
        for (Material m : defs.keySet()) {
            String p = "heaters.types." + m.name() + ".";
            Def d = defs.get(m);
            if (cfg.raw.contains(p + "heat")) {
                defs.put(m, new Def(
                        cfg.raw.getDouble(p + "heat", d.heat),
                        cfg.raw.getDouble(p + "radius", d.radius),
                        cfg.raw.getDouble(p + "burn-rate", d.burnRate),
                        cfg.raw.getDouble(p + "cap-heat", d.capHeat)));
            }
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
        return d.heat + (isCapped(b) ? d.capHeat : 0);
    }

    public double radiusOf(Block b) {
        Def d = defs.get(b.getType());
        return d == null || !enabled ? 0 : d.radius;
    }

    private boolean isLit(Block b) {
        return b.getBlockData() instanceof org.bukkit.block.data.Lightable l && l.isLit();
    }

    // ---- events ----

    /** Right-click a cold heater with fuel: light it on the spot (no GUI, no smelting needed). */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (!enabled) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null || !isHeaterBlock(b.getType())) return;
        ItemStack hand = e.getItem();
        if (hand == null || hand.getType().isAir()) return;
        int ticks = fuelTicks(hand);
        if (ticks <= 0) return;
        Player p = e.getPlayer();
        if (p.isSneaking()) return; // sneak + ПКМ — обычный экран печи
        if (!(b.getState() instanceof Furnace f)) return;
        if (f.getBurnTime() > 0) return; // already burning: let the GUI open
        e.setCancelled(true);
        Def d = defOf(b);
        int burn = (int) Math.min(32000, Math.max(20, Math.round(ticks / Math.max(0.1, d.burnRate))));
        f.setBurnTime((short) burn);
        f.update(true, false);
        hand.setAmount(hand.getAmount() - 1);
        p.playSound(b.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 0.9f, 1.0f);
        p.sendActionBar("§6Печь растоплена: §b" + (burn / 20) + " сек");
    }

    /** Once a second: keep capped heaters burning from the fuel slot, even with nothing to smelt. */
    public void tick() {
        if (!enabled) return;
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
        int burn = (int) Math.min(32000, Math.max(20, Math.round(ticks / Math.max(0.1, d.burnRate))));
        fuel.setAmount(fuel.getAmount() - 1);
        inv.setFuel(fuel.getAmount() <= 0 ? null : fuel);
        f.setBurnTime((short) burn);
        f.update(true, false);
    }
}
