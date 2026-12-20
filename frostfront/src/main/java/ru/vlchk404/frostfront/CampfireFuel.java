package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Lightable;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Campfires need fuel: they burn down and go out unless someone feeds them.
 * Fuel is stored in the campfire's tile-entity PDC (seconds of burn time left).
 * Right-click a campfire with fuel to refuel it; an out campfire lights up again.
 */
public final class CampfireFuel implements Listener {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final Items items;
    private static final double MAX_FUEL = 86400;
    private final NamespacedKey fuelKey;

    public CampfireFuel(JavaPlugin plugin, Config cfg, Items items) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.items = items;
        this.fuelKey = new NamespacedKey(plugin, "campfire_fuel");
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        if (!cfg.campfireEnabled) return;
        Material m = e.getBlockPlaced().getType();
        if (m != Material.CAMPFIRE && m != Material.SOUL_CAMPFIRE) return;
        setFuel(e.getBlockPlaced(), cfg.campfireInitialFuel);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInteract(PlayerInteractEvent e) {
        if (!cfg.campfireEnabled) return;
        if (e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        Block b = e.getClickedBlock();
        if (b == null) return;
        Material t = b.getType();
        if (t != Material.CAMPFIRE && t != Material.SOUL_CAMPFIRE) return;

        ItemStack hand = e.getItem();
        if (hand == null || hand.getType().isAir()) return;
        int seconds = fuelSeconds(hand);
        if (seconds <= 0) return;

        e.setCancelled(true);
        double fuel = getFuel(b);
        if (fuel >= MAX_FUEL) {
            e.getPlayer().sendActionBar("§7Костёр уже полон.");
            return;
        }
        // placing fuel on an out campfire also lights it
        setFuel(b, Math.min(MAX_FUEL, fuel + seconds));
        Lightable data = (Lightable) b.getBlockData();
        if (!data.isLit()) {
            data.setLit(true);
            b.setBlockData(data);
        }
        // decrement the stack that is actually in the player's hand
        var inv = e.getPlayer().getInventory();
        ItemStack held = inv.getItemInMainHand();
        held.setAmount(held.getAmount() - 1);
        inv.setItemInMainHand(held.getAmount() <= 0 ? null : held);
        e.getPlayer().playSound(b.getLocation(), Sound.ITEM_FLINTANDSTEEL_USE, 0.9f, 1.0f);
        e.getPlayer().sendActionBar("§6Костёр заправлен: §b+" + seconds + " сек");
    }

    private int fuelSeconds(ItemStack item) {
        if (item == null) return 0;
        if (items.isItem(item, Items.LIVE_COAL_ID)) {
            return cfg.campfireFuels.getOrDefault("LIVE_COAL", 900);
        }
        Integer v = cfg.campfireFuels.get(item.getType().name());
        return v == null ? 0 : v;
    }

    // ---- fuel storage ----

    public double getFuel(Block b) {
        BlockState st = b.getState();
        if (!(st instanceof TileState ts)) return 0;
        Double v = ts.getPersistentDataContainer().get(fuelKey, PersistentDataType.DOUBLE);
        return v == null ? 0 : v;
    }

    public void setFuel(Block b, double seconds) {
        BlockState st = b.getState();
        if (!(st instanceof TileState ts)) return;
        ts.getPersistentDataContainer().set(fuelKey, PersistentDataType.DOUBLE,
                Math.max(0, Math.min(MAX_FUEL, seconds)));
        ts.update(true, false);
    }

    public void addFuel(Block b, double seconds) {
        setFuel(b, getFuel(b) + seconds);
    }

    // ---- tick ----

    private String chunkKey(int cx, int cz) {
        return cx + ":" + cz;
    }

    /**
     * Runs once a second from the main tick. Every cfg.campfireTouchInterval ticks
     * it looks at chunks around online players and burns down campfire fuel.
     */
    public void tick(int secondCounter) {
        if (!cfg.campfireEnabled) return;
        if (secondCounter % Math.max(1, cfg.campfireTouchInterval / 20) != 0) return;

        double step = cfg.campfireTouchInterval / 20.0; // seconds burned per pass
        Set<String> seen = new HashSet<>();
        for (Player p : Bukkit.getOnlinePlayers()) {
            Chunk base = p.getLocation().getChunk();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    Chunk ch = base.getWorld().getChunkAt(base.getX() + dx, base.getZ() + dz);
                    if (!ch.isLoaded()) continue;
                    String key = ch.getWorld().getName() + ":" + chunkKey(ch.getX(), ch.getZ());
                    if (!seen.add(key)) continue;
                    for (BlockState st : ch.getTileEntities()) {
                        Material type = st.getType();
                        if (type != Material.CAMPFIRE && type != Material.SOUL_CAMPFIRE) continue;
                        if (!(st instanceof TileState ts)) continue;
                        Double fuel = ts.getPersistentDataContainer().get(fuelKey, PersistentDataType.DOUBLE);
                        if (fuel == null) {
                            // campfire placed before the fuel system existed: give it a starting charge
                            fuel = (double) cfg.campfireInitialFuel;
                        }
                        if (fuel <= 0) continue;
                        double left = fuel - step;
                        Block b = st.getBlock();
                        if (left <= 0) {
                            ts.getPersistentDataContainer().set(fuelKey, PersistentDataType.DOUBLE, 0.0);
                            ts.update(true, false);
                            // extinguish
                            if (b.getBlockData() instanceof Lightable data && data.isLit()) {
                                data.setLit(false);
                                b.setBlockData(data);
                            }
                        } else {
                            ts.getPersistentDataContainer().set(fuelKey, PersistentDataType.DOUBLE, left);
                            ts.update(true, false);
                        }
                    }
                }
            }
        }
    }
}
