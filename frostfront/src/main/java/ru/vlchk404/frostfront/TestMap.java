package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.WorldCreator;
import org.bukkit.WorldType;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Chest;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Directional;
import org.bukkit.block.data.Levelled;
import org.bukkit.block.data.Lightable;
import org.bukkit.block.data.type.Farmland;
import org.bukkit.entity.ArmorStand;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

/**
 * Test map: a flat world "frosttest" with a hub and a row of stations along a
 * central avenue. Every station is a 7x7 pad with a title sign, a description
 * sign and a chest with the items needed to try that mechanic.
 *
 * Open with /frost testmap (builds the map and teleports the sender there).
 */
public final class TestMap {

    public static final String WORLD_NAME = "frosttest";
    private static final int GY = 64; // top solid block of the flat world; players stand at GY+1
    private static final String FLAT_SETTINGS =
            "{\"layers\":[{\"block\":\"minecraft:bedrock\",\"height\":1},"
                    + "{\"block\":\"minecraft:stone\",\"height\":127},"
                    + "{\"block\":\"minecraft:snow_block\",\"height\":1}],"
                    + "\"biome\":\"minecraft:snowy_plains\"}";

    private final FrostFrontPlugin plugin;

    public TestMap(FrostFrontPlugin plugin) {
        this.plugin = plugin;
    }

    /** Creates the flat world if it does not exist yet. */
    public World ensureWorld() {
        World w = Bukkit.getWorld(WORLD_NAME);
        if (w != null) return w;
        w = new WorldCreator(WORLD_NAME)
                .type(WorldType.FLAT)
                .generateStructures(false)
                .seed(1L)
                .generatorSettings(FLAT_SETTINGS)
                .createWorld();
        if (w != null) {
            w.setGameRule(org.bukkit.GameRule.DO_MOB_SPAWNING, false);
            w.setGameRule(org.bukkit.GameRule.DO_WEATHER_CYCLE, false);
            w.setTime(6000);
        }
        return w;
    }

    public Location hub() {
        World w = ensureWorld();
        return new Location(w, 0.5, GY + 1, 8.5, 180f, 0f);
    }

    /** Builds the map and teleports the player to the hub. */
    public void open(Player p) {
        World w = ensureWorld();
        build(w);
        p.teleport(hub());
        p.sendMessage("§aТест-карта FrostFront готова. Иди на север по дороге — станции слева и справа.");
    }

    // ---- layout ----

    public void build(World w) {
        int x1 = -26, x2 = 26, z1 = -92, z2 = 14;
        // clear entities and old blocks above the floor
        Location center = new Location(w, 0, GY + 2, -40);
        for (Entity en : w.getNearbyEntities(center, 40, 16, 64)) {
            if (en instanceof ArmorStand) en.remove();
        }
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                for (int y = GY + 1; y <= GY + 9; y++) set(w, x, y, z, Material.AIR);
                set(w, x, GY, z, Material.SNOW_BLOCK);
            }
        }

        // hub platform
        for (int x = -4; x <= 4; x++) {
            for (int z = 4; z <= 12; z++) {
                boolean rim = Math.abs(x) == 4 || z == 4 || z == 12;
                set(w, x, GY, z, rim ? Material.SNOW_BLOCK : Material.POLISHED_ANDESITE);
            }
        }
        // main avenue x -1..1 from z=4 to z=-90
        for (int z = -90; z <= 4; z++) {
            for (int x = -1; x <= 1; x++) set(w, x, GY, z, Material.POLISHED_ANDESITE);
        }
        buildHub(w);

        int[] zs = {0, -12, -24, -36, -48, -60, -72, -84};
        for (int z0 : zs) {
            pad(w, -14, z0);
            pad(w, 14, z0);
        }

        buildLeft(w);
        buildRight(w);

        w.setSpawnLocation(0, GY + 1, 8);
        w.setTime(6000);
        plugin.getLogger().info("TestMap built in world " + w.getName());
    }

    private void pad(World w, int cx, int cz) {
        for (int x = cx - 3; x <= cx + 3; x++) {
            for (int z = cz - 3; z <= cz + 3; z++) {
                boolean rim = Math.abs(x - cx) == 3 || Math.abs(z - cz) == 3;
                set(w, x, GY, z, rim ? Material.STONE_BRICKS : Material.POLISHED_ANDESITE);
            }
        }
        // walkway to the avenue
        int step = cx < 0 ? 1 : -1;
        for (int d = 2; d <= 10; d++) {
            int x = cx + step * d;
            for (int z = cz - 1; z <= cz + 1; z++) set(w, x, GY, z, Material.POLISHED_ANDESITE);
        }
    }

    private void buildHub(World w) {
        for (int y = 1; y <= 4; y++) set(w, 0, GY + y, 8, Material.DARK_OAK_LOG);
        set(w, 0, GY + 5, 8, Material.GOLD_BLOCK);
        sign(w, 0, GY + 6, 8, BlockFace.SOUTH,
                "§b§lFROSTFRONT", "§7Тест-карта механик", "§7Иди на север по дороге", "§7Станции слева и справа");
        sign(w, -2, GY + 1, 8, BlockFace.EAST,
                "§e§lКОМАНДЫ", "§7/frost status", "§7/frost set <0-5>", "§7/frost cutscene test <0-5>");
        sign(w, 2, GY + 1, 8, BlockFace.WEST,
                "§e§lЕЩЁ", "§7/frost give <ник> <вид>", "§7/frost auto on|off", "§7/frost testmap — пересобрать");
    }

    private void stationSigns(World w, int cx, int z0, String title, String... desc) {
        int edge = cx < 0 ? cx + 3 : cx - 3;
        BlockFace face = cx < 0 ? BlockFace.EAST : BlockFace.WEST;
        sign(w, edge, GY + 1, z0 - 2, face, title);
        sign(w, edge, GY + 1, z0 + 2, face, desc);
    }

    // ---- left side: basics ----

    private void buildLeft(World w) {
        // 1. front and HUD
        stationSigns(w, -14, 0, "§b§l1 · ФРОНТ И HUD", "§7/frost set 0..5 — сменить", "§7уровень фронта. Термометр —", "§7ПКМ: воздух, ощущ., одежда.", "§7Барометр — когда сменится.");
        chest(w, -14, GY + 1, 0, plugin.items().thermometer(), plugin.items().barometer());

        // 2. shelter: 5x5 interior room, doorway on the south wall off the centre line
        int rx1 = -17, rx2 = -12, rz1 = -15, rz2 = -9;
        for (int x = rx1; x <= rx2; x++) {
            for (int z = rz1; z <= rz2; z++) {
                boolean wall = x == rx1 || x == rx2 || z == rz1 || z == rz2;
                if (wall) {
                    boolean door = z == rz2 && (x == -16 || x == -15);
                    for (int y = 1; y <= 3; y++) {
                        if (door && y <= 2) continue;
                        set(w, x, GY + y, z, Material.SPRUCE_PLANKS);
                    }
                } else {
                    set(w, x, GY + 1, z, Material.AIR);
                    set(w, x, GY + 2, z, Material.AIR);
                    set(w, x, GY +3, z, Material.AIR);
                }
            }
        }
        for (int x = rx1; x <= rx2; x++) {
            for (int z = rz1; z <= rz2; z++) set(w, x, GY + 4, z, Material.SPRUCE_PLANKS);
        }
        stationSigns(w, -14, -12, "§b§l2 · УКРЫТИЕ", "§7Внутри дома +3°C к ощущ.", "§7и ветра нет. Зайди и глянь", "§7в actionbar: 'в укрытии'.");

        // 3. clothing: three armour stands with sets and three chests
        String[] tiers = {"quilted", "fur", "flame"};
        String[] names = {"Стёганая +13°C", "Меховая +23°C", "Пламенная +37°C"};
        Items.Tier[] tierObjs = {Items.QUILTED, Items.FUR, Items.FLAME};
        for (int i = 0; i < 3; i++) {
            int x = -15 + i;
            stand(w, x, GY + 1, -27, names[i], tierObjs[i]);
            chest(w, -16 + i * 2, GY + 1, -22,
                    plugin.items().clothing(tierObjs[i], "helmet"),
                    plugin.items().clothing(tierObjs[i], "chestplate"),
                    plugin.items().clothing(tierObjs[i], "leggings"),
                    plugin.items().clothing(tierObjs[i], "boots"));
        }
        stationSigns(w, -14, -24, "§b§l3 · ОДЕЖДА", "§7Стёганая +13 · Меховая +23", "§7Пламенная +37. Полный", "§7пламенный сет на 4-5 ур.", "§7останавливает потерю тепла.");

        // 4. campfire and fuel
        campfire(w, -14, GY + 1, -36, true);
        campfire(w, -12, GY + 1, -36, false);
        chest(w, -15, GY + 1, -34,
                new ItemStack(Material.COAL, 16), new ItemStack(Material.OAK_LOG, 8),
                new ItemStack(Material.STICK, 8), plugin.items().liveCoal().asQuantity(4));
        stationSigns(w, -14, -36, "§b§l4 · КОСТЁР И ТОПЛИВО", "§7ПКМ по костру топливом:", "§7уголь/брёвна/живой уголь.", "§7Без топлива костёр гаснет.", "§7Живой уголь — 15 минут.");

        // 5. hand warmer and warm stone
        chest(w, -15, GY + 1, -46, plugin.handWarmer().make(), plugin.items().warmStone(), plugin.items().warmStone());
        campfire(w, -12, GY + 1, -48, true);
        stationSigns(w, -14, -48, "§b§l5 · ГРЕЛКА И КАМЕНЬ", "§7Грелка: +2°C, руки не мёрзнут.", "§7Заряд тает, у огня заряжается.", "§7Тёплый камень: +2°C в руке.");

        // 6. altar
        set(w, -14, GY, -60, Material.CRYING_OBSIDIAN);
        set(w, -14, GY + 1, -60, Material.CHISELED_STONE_BRICKS);
        set(w, -13, GY + 1, -60, Material.NETHER_BRICK_FENCE);
        set(w, -15, GY + 1, -60, Material.NETHER_BRICK_FENCE);
        set(w, -14, GY + 1, -59, Material.NETHER_BRICK_FENCE);
        set(w, -14, GY + 1, -61, Material.NETHER_BRICK_FENCE);
        set(w, -14, GY + 2, -60, Material.AIR);
        set(w, -14, GY + 3, -60, Material.AIR);
        chest(w, -15, GY + 1, -62,
                new ItemStack(Material.COAL, 8), new ItemStack(Material.CHARCOAL, 8),
                new ItemStack(Material.RESIN_CLUMP, 4), new ItemStack(Material.GLOWSTONE_DUST, 8),
                new ItemStack(Material.BONE_MEAL, 8), new ItemStack(Material.GOLD_INGOT, 2),
                new ItemStack(Material.AMETHYST_SHARD, 4), new ItemStack(Material.NETHERITE_SCRAP, 2));
        stationSigns(w, -14, -60, "§b§l6 · АЛТАРЬ", "§7ПКМ по центру подношением:", "§71 — уголь 4 → древесный уголь", "§72 — смола 2 → светопыль 4", "§73 — кост. мука → золото · 5 — глубинный.");

        // 7. cauldron
        Block cauldron = w.getBlockAt(-14, GY + 1, -72);
        cauldron.setType(Material.WATER_CAULDRON, false);
        if (cauldron.getBlockData() instanceof Levelled lv) {
            lv.setLevel(3);
            cauldron.setBlockData(lv, false);
        }
        chest(w, -15, GY + 1, -70,
                new ItemStack(Material.MELON_SLICE, 4), new ItemStack(Material.GOLD_NUGGET, 8),
                new ItemStack(Material.GLOWSTONE_DUST, 4), new ItemStack(Material.AMETHYST_SHARD, 4),
                new ItemStack(Material.GOLD_INGOT, 4), new ItemStack(Material.GLASS_BOTTLE, 16),
                new ItemStack(Material.SUGAR, 4), new ItemStack(Material.REDSTONE, 8),
                new ItemStack(Material.RABBIT_FOOT, 2), new ItemStack(Material.GUNPOWDER, 4),
                new ItemStack(Material.PUFFERFISH, 2), new ItemStack(Material.SPIDER_EYE, 2));
        stationSigns(w, -14, -72, "§b§l7 · КОТЁЛ", "§7ПКМ по котлу с водой:", "§7лечение: дыня+самородок+пыль", "§7стойкость: аметист+золото", "§7скорость: сахар+редстоун", "§7прыгучесть: лапка кролика", "§7зрение: порох+редстоун", "§7свечение: иглобрюх. Нужна бутылка.");

        // 8. bag
        chest(w, -14, GY + 1, -84, plugin.bag().bag(), plugin.bag().bag());
        stationSigns(w, -14, -84, "§b§l8 · МЕШОК", "§7ПКМ — открыть 9 слотов.", "§7Содержимое хранится в предмете.", "§7Ломается рукой быстро.");
    }

    // ---- right side: heat, group, magic, farming ----

    private void buildRight(World w) {
        // 9. heat sources + furnace heaters
        campfire(w, 15, GY + 1, 2, true);
        campfire(w, 15, GY + 1, 0, true);
        set(w, 15, GY + 1, -2, Material.FURNACE);
        set(w, 13, GY + 1, 2, Material.BLAST_FURNACE);
        set(w, 13, GY + 1, 0, Material.SMOKER);
        set(w, 13, GY + 2, 0, Material.COPPER_BLOCK); // capped smoker: burns fuel without smelting
        chest(w, 16, GY + 1, -2, new ItemStack(Material.COAL, 16), new ItemStack(Material.COPPER_BLOCK, 2));
        set(w, 16, GY + 1, 0, Material.LANTERN);
        set(w, 14, GY + 1, -2, Material.MAGMA_BLOCK);
        // small lava well: 1 block deep, fenced off so nobody walks in
        set(w, 13, GY, -2, Material.AIR);
        set(w, 13, GY - 1, -2, Material.LAVA);
        set(w, 12, GY + 1, -2, Material.NETHER_BRICK_FENCE);
        set(w, 14, GY + 1, -2, Material.NETHER_BRICK_FENCE);
        set(w, 13, GY + 1, -3, Material.NETHER_BRICK_FENCE);
        set(w, 13, GY + 1, -1, Material.NETHER_BRICK_FENCE);
        stationSigns(w, 14, 0, "§b§l9 · ПЕЧИ-ОБОГРЕВ", "§7Печь горит — греет комнату:", "§7печь R4 +6 · коптильня R4 +5", "§7плавильня R6 +8, уголь ×2.", "§7Медный блок СВЕРХУ — печь", "§7горит на одном топливе, без", "§7переплавки. Костёр/лава/фонарь —", "§7как раньше.");

        // 10. great hearth
        campfire(w, 14, GY + 1, -12, true);
        chest(w, 15, GY + 1, -10, plugin.items().liveCoal().asQuantity(16));
        stationSigns(w, 14, -12, "§b§l10 · БОЛЬШОЙ ОЧАГ", "§73+ игрока в радиусе 8, у каждого", "§74× живого угля, ПКМ по костру.", "§7−2 уровня фронта на 2 часа.");

        // 11. hearth charm
        chest(w, 15, GY + 1, -22, plugin.hearthMagic().makeCharm(), plugin.hearthMagic().makeCharm(),
                plugin.items().liveCoal().asQuantity(4));
        campfire(w, 12, GY + 1, -24, true);
        stationSigns(w, 14, -24, "§b§l11 · ОЧАГОВЫЙ ОБЕРЕГ", "§7При обморожении: +25 тепла,", "§73 заряда. ПКМ по костру с живым", "§7углём — перезарядка (+1 за уголь).");

        // 12. thaw scroll
        chest(w, 15, GY + 1, -34, plugin.hearthMagic().makeScroll(), plugin.hearthMagic().makeScroll(), plugin.hearthMagic().makeScroll());
        stationSigns(w, 14, -36, "§b§l12 · СВИТОК ОТТЕПЕЛИ", "§7ПКМ: оазис радиусом 12,", "§7+10°C на 15 минут вокруг.", "§7Спасает теплицу и тебя в стужу.");

        // 13. greenhouse: glass 7x7 with crops, plus an open control plot
        buildGreenhouse(w, 14, -48);
        sign(w, 10, GY + 1, -50, BlockFace.WEST, "§b§l13 · ТЕПЛИЦА", "§7Растёт при ≥ +2°C. Стекло", "§7+10°C, утеплённое +14°C.", "§7Снаружи — контрольная грядка:");
        sign(w, 10, GY + 1, -46, BlockFace.WEST, "§7на морозе не растёт.", "§7Заходи внутрь и проверяй рост.", "", "");

        // 14. freezing water pond
        for (int x = 11; x <= 17; x++) for (int z = -63; z <= -57; z++) set(w, x, GY, z, Material.STONE);
        for (int x = 12; x <= 16; x++) for (int z = -62; z <= -58; z++) set(w, x, GY, z, Material.WATER);
        stationSigns(w, 14, -60, "§b§l14 · ЗАМЁРЗШАЯ ВОДА", "§7На уровне 4+ вода рядом", "§7с игроком замерзает в лёд.", "§7Поставь /frost set 4 и подожди.");

        // 15. all custom items
        chest(w, 15, GY + 1, -70,
                plugin.items().flax(), plugin.items().cottonGrass(), plugin.items().thyme(),
                plugin.items().fabric(), plugin.items().tea(), plugin.items().woolPadding(),
                plugin.items().furHide(), plugin.items().liveCoal(), plugin.items().warmStone(),
                plugin.items().thermometer(), plugin.items().barometer(), plugin.bag().bag(),
                plugin.handWarmer().make(), plugin.hearthMagic().makeCharm(), plugin.hearthMagic().makeScroll());
        chest(w, 13, GY + 1, -70,
                plugin.items().clothing(Items.QUILTED, "helmet"), plugin.items().clothing(Items.QUILTED, "chestplate"),
                plugin.items().clothing(Items.QUILTED, "leggings"), plugin.items().clothing(Items.QUILTED, "boots"),
                plugin.items().clothing(Items.FUR, "helmet"), plugin.items().clothing(Items.FUR, "chestplate"),
                plugin.items().clothing(Items.FUR, "leggings"), plugin.items().clothing(Items.FUR, "boots"),
                plugin.items().clothing(Items.FLAME, "helmet"), plugin.items().clothing(Items.FLAME, "chestplate"),
                plugin.items().clothing(Items.FLAME, "leggings"), plugin.items().clothing(Items.FLAME, "boots"));
        stationSigns(w, 14, -72, "§b§l15 · ВСЕ ПРЕДМЕТЫ", "§7В сундуках — все кастомные", "§7предметы для теста.", "§7/frost give <ник> <вид> — выдать.");

        // 16. hints
        stationSigns(w, 14, -84, "§b§l16 · ЧТО ЕЩЁ ЕСТЬ", "§7Структуры: 4 хижины в мире world", "§7в 350–1200 бл. от спавна.", "§7Бураны — раз в 40–100 минут.", "§7/frost status — уровень, граница,", "§7тепло. /frost border — радиус.");
    }

    private void buildGreenhouse(World w, int cx, int cz) {
        int x1 = cx - 3, x2 = cx + 3, z1 = cz - 3, z2 = cz + 3;
        // walls of glass, entrance gap on the west side
        for (int x = x1; x <= x2; x++) {
            for (int z = z1; z <= z2; z++) {
                boolean wall = x == x1 || x == x2 || z == z1 || z == z2;
                if (wall) {
                    boolean door = x == x1 && z == cz;
                    for (int y = 1; y <= 3; y++) {
                        if (door && y <= 2) { set(w, x, GY + y, z, Material.AIR); continue; }
                        set(w, x, GY + y, z, Material.GLASS);
                    }
                }
                set(w, x, GY + 4, z, Material.GLASS);
            }
        }
        // farmland inside, water in the centre, crops around
        for (int x = x1 + 1; x <= x2 - 1; x++) {
            for (int z = z1 + 1; z <= z2 - 1; z++) {
                if (x == cx && z == cz) {
                    set(w, x, GY, z, Material.WATER);
                    continue;
                }
                set(w, x, GY, z, Material.FARMLAND);
                if (w.getBlockAt(x, GY, z).getBlockData() instanceof Farmland f) {
                    f.setMoisture(7);
                    w.getBlockAt(x, GY, z).setBlockData(f, false);
                }
                Material crop = ((x + z) % 3 == 0) ? Material.WHEAT : ((x + z) % 3 == 1 ? Material.CARROTS : Material.POTATOES);
                set(w, x, GY + 1, z, crop);
            }
        }
        // open control plot east of the greenhouse
        for (int z = cz - 1; z <= cz + 1; z++) {
            set(w, 20, GY, z, Material.FARMLAND);
            set(w, 20, GY + 1, z, Material.WHEAT);
        }
    }

    // ---- helpers ----

    private void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
    }

    private void campfire(World w, int x, int y, int z, boolean lit) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.CAMPFIRE, false);
        if (b.getBlockData() instanceof Lightable l) {
            l.setLit(lit);
            b.setBlockData(l, false);
        }
    }

    private void chest(World w, int x, int y, int z, ItemStack... items) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.CHEST, false);
        if (b.getState() instanceof Chest c) {
            c.getBlockInventory().addItem(items);
        }
    }

    private void stand(World w, int x, int y, int z, String name, Items.Tier tier) {
        ArmorStand s = (ArmorStand) w.spawnEntity(new Location(w, x + 0.5, y, z + 0.5), EntityType.ARMOR_STAND);
        s.setArms(true);
        s.setBasePlate(false);
        s.setGravity(false);
        s.setInvulnerable(true);
        s.setCustomName(name);
        s.setCustomNameVisible(true);
        s.getEquipment().setHelmet(plugin.items().clothing(tier, "helmet"));
        s.getEquipment().setChestplate(plugin.items().clothing(tier, "chestplate"));
        s.getEquipment().setLeggings(plugin.items().clothing(tier, "leggings"));
        s.getEquipment().setBoots(plugin.items().clothing(tier, "boots"));
    }

    private void sign(World w, int x, int y, int z, BlockFace facing, String... lines) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.OAK_SIGN, false);
        if (b.getBlockData() instanceof Directional d) {
            d.setFacing(facing);
            b.setBlockData(d, false);
        }
        if (b.getState() instanceof Sign s) {
            for (int i = 0; i < 4 && i < lines.length; i++) {
                if (lines[i] != null) s.getSide(org.bukkit.block.sign.Side.FRONT).setLine(i, lines[i]);
            }
            s.setWaxed(true);
            s.update(true, false);
        }
    }
}
