package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.Chest;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

/**
 * A handful of abandoned places (4 per world) scattered in the distance:
 * a frozen hut with a chest and a lore note. Built once, far from spawn,
 * never at the same spot twice; positions persist in structures.yml.
 */
public final class Structures {

    private static final int COUNT = 4;
    private static final int MIN_DIST = 350;
    private static final int MAX_DIST = 1200;

    private static final String[] NOTES = {
            "«Очаг ещё тёплый. Кто-то ушёл и не вернулся. Я остаюсь ждать.»",
            "«Дальше на север лёд поёт. Не ходи туда ночью.»",
            "«Незеритовый обряд работает только в самый лютый мороз. Мы проверили.»",
            "«Если ты читаешь это — возьми уголь и разожги огонь. Может, он ещё помнит нас.»"
    };

    private final JavaPlugin plugin;
    private final Items items;
    private final File file;
    private final Set<String> built = new HashSet<>();

    public Structures(JavaPlugin plugin, Items items) {
        this.plugin = plugin;
        this.items = items;
        this.file = new File(plugin.getDataFolder(), "structures.yml");
        load();
    }

    private void load() {
        if (!file.exists()) return;
        var y = YamlConfiguration.loadConfiguration(file);
        built.addAll(y.getStringList("built"));
    }

    private void save() {
        try {
            if (!plugin.getDataFolder().exists()) plugin.getDataFolder().mkdirs();
            var y = new YamlConfiguration();
            y.set("built", new java.util.ArrayList<>(built));
            y.save(file);
        } catch (IOException e) {
            plugin.getLogger().warning("structures.yml: " + e.getMessage());
        }
    }

    /** Called once after startup: place missing structures in the overworld. */
    public void ensure(World world) {
        if (world == null || world.getEnvironment() != World.Environment.NORMAL) return;
        for (int i = 0; i < COUNT; i++) {
            String key = world.getName() + ":" + i;
            if (built.contains(key)) continue;
            Location loc = pick(world, i);
            if (loc == null) continue;
            build(world, loc, i);
            built.add(key);
        }
        save();
    }

    private Location pick(World w, int i) {
        // deterministic scatter around spawn, far enough to be a trip, not a chore
        double angle = (i * 97.0 + 37.0) * Math.PI / 180.0;
        int dist = MIN_DIST + (i * 211) % (MAX_DIST - MIN_DIST);
        int x = (int) Math.round(w.getSpawnLocation().getX() + Math.cos(angle) * dist);
        int z = (int) Math.round(w.getSpawnLocation().getZ() + Math.sin(angle) * dist);
        int y = w.getHighestBlockYAt(x, z) + 1;
        if (y <= w.getMinHeight() + 2) return null;
        return new Location(w, x + 0.5, y, z + 0.5);
    }

    private void build(World w, Location loc, int i) {
        int x = loc.getBlockX();
        int y = loc.getBlockY();
        int z = loc.getBlockZ();
        // small frozen hut 5x4: spruce planks walls, snow roof, chest inside
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                w.getBlockAt(x + dx, y - 1, z + dz).setType(Material.SNOW_BLOCK);
                boolean edge = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                for (int dy = 0; dy <= 2; dy++) {
                    Block b = w.getBlockAt(x + dx, y + dy, z + dz);
                    if (edge) {
                        if (dx == 0 && dz == -2 && dy < 2) continue; // door
                        b.setType(dy == 2 ? Material.SPRUCE_PLANKS : Material.SPRUCE_LOG);
                    } else {
                        b.setType(Material.AIR);
                    }
                }
                if (edge) w.getBlockAt(x + dx, y + 3, z + dz).setType(Material.SNOW);
            }
        }
        // chest with a note and a little fuel
        Block chestBlock = w.getBlockAt(x, y, z + 1);
        chestBlock.setType(Material.CHEST);
        if (chestBlock.getState() instanceof Chest chest) {
            var inv = chest.getBlockInventory();
            inv.addItem(items.liveCoal().asQuantity(2));
            inv.addItem(items.woolPadding());
            ItemStack book = new ItemStack(Material.WRITTEN_BOOK);
            if (book.getItemMeta() instanceof BookMeta bm) {
                bm.setTitle("Записка");
                bm.setAuthor("Забытый");
                bm.setPages(NOTES[i % NOTES.length]);
                book.setItemMeta(bm);
            }
            inv.addItem(book);
        }
        plugin.getLogger().info("Structure " + i + " placed at " + x + "," + y + "," + z);
    }
}
