package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Lectern;
import org.bukkit.block.Sign;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.ItemFrame;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.BookMeta;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;

/**
 * Demo map: a hub explaining FrostFront, a gallery where every item has its
 * own book on a lectern and an item frame, and mechanic stands.
 * Built once at a fixed spot south of spawn; regenerated with /frost showcase.
 */
public final class Showcase {

    private final FrostFrontPlugin plugin;
    private final Items items;
    private final HandWarmer warmer;

    public Showcase(FrostFrontPlugin plugin, Items items, HandWarmer warmer) {
        this.plugin = plugin;
        this.items = items;
        this.warmer = warmer;
    }

    public Location hubLocation(World w) {
        Location sp = w.getSpawnLocation();
        int x = sp.getBlockX() + 40;
        int z = sp.getBlockZ() + 40;
        int y = w.getHighestBlockYAt(x, z) + 1;
        return new Location(w, x, y, z);
    }

    // ---- public entry ----

    public void build(World w) {
        Location hub = hubLocation(w);
        hub.getBlock().getChunk().load();
        clearArea(hub);

        buildHub(hub);
        buildGallery(hub.clone().add(0, 0, -18));
        buildMechanics(hub.clone().add(-22, 0, 0));
        plugin.getLogger().info("Showcase built at " + hub.getBlockX() + "," + hub.getBlockY() + "," + hub.getBlockZ());
    }

    private void clearArea(Location hub) {
        int cx = hub.getBlockX(), cz = hub.getBlockZ(), cy = hub.getBlockY();
        World w = hub.getWorld();
        // remove old item frames in the demo area
        for (Entity en : w.getNearbyEntities(hub.clone().add(0, 4, -22), 44, 14, 48)) {
            if (en instanceof ItemFrame) en.remove();
        }
        // clear a 5-block-high box over hub, gallery corridor and mechanics stands
        for (int x = cx - 34; x <= cx + 34; x++) {
            for (int z = cz - 36; z <= cz + 10; z++) {
                for (int y = cy; y <= cy + 5; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.getType() != Material.BEDROCK) b.setType(Material.AIR);
                }
                w.getBlockAt(x, cy - 1, z).setType(Material.POLISHED_ANDESITE);
            }
        }
    }

    private void set(World w, int x, int y, int z, Material m) {
        w.getBlockAt(x, y, z).setType(m, false);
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

    private void wallSign(World w, int x, int y, int z, BlockFace facing, String... lines) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(Material.OAK_WALL_SIGN, false);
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

    // ---- hub ----

    private void buildHub(Location hub) {
        World w = hub.getWorld();
        int cx = hub.getBlockX(), cy = hub.getBlockY(), cz = hub.getBlockZ();

        // platform 21x21 of polished andesite with a snow rim
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                boolean rim = Math.abs(x) == 10 || Math.abs(z) == 10;
                set(w, cx + x, cy - 1, cz + z, rim ? Material.SNOW_BLOCK : Material.POLISHED_ANDESITE);
            }
        }

        // central pillar with the main title sign
        for (int y = 0; y < 5; y++) set(w, cx, cy + y, cz, y == 4 ? Material.GOLD_BLOCK : Material.DARK_OAK_LOG);
        sign(w, cx, cy + 5, cz, BlockFace.NORTH, "§b§lFROSTFRONT", "§7Ледниковый период", "§7хаб-путеводитель", "§7вниз по табличкам");

        // glowing lamps at the corners
        for (int[] p : new int[][]{{-9, -9}, {9, -9}, {-9, 9}, {9, 9}}) {
            set(w, cx + p[0], cy + 1, cz + p[1], Material.LANTERN);
            set(w, cx + p[0], cy, cz + p[1], Material.SEA_LANTERN);
        }

        // explanatory signs around the hub (facing inward)
        String[][] signs = {
                {"§e§lЧТО ЭТО", "§7Мир замерзает.", "§7Фронт — 6 уровней:", "§70 оттепель → 5 лютый", "§7мороз. Смотри HUD", "§7над хотбаром."},
                {"§e§lТЕПЛО", "§7Шкала 0-100 падает", "§7на улице. Греют", "§7огонь, укрытие,", "§7одежда, грелка.", "§7Мокрый — греет хуже."},
                {"§e§lОДЕЖДА", "§bСтёганая +13", "§6Меховая +23", "§cПламенная +37", "§7Крафт: подкладка", "§7+ шкура + уголь."},
                {"§e§lГАЛЕРЕЯ", "§7На север (вниз", "§7по табличкам):", "§7все предметы", "§7с книгами-", "§7описаниями."},
                {"§e§lМЕХАНИКИ", "§7На запад:", "§7костёр и топливо,", "§7грелка, алтарь,", "§7котёл, большой", "§7очаг, структуры."},
                {"§e§lФРОНТ", "§7Расписание: смотри", "§7барометр. Буран", "§7налетает сам на", "§7несколько минут.", "§7Кат-сцена при смене."},
        };
        // place 6 signs around the central pillar, 3 blocks out
        BlockFace[] faces = {BlockFace.NORTH, BlockFace.WEST, BlockFace.SOUTH, BlockFace.EAST, BlockFace.NORTH, BlockFace.NORTH};
        int[][] pos = {{0, 3}, {3, 0}, {0, -3}, {-3, 0}, {2, 2}, {-2, 2}};
        for (int i = 0; i < signs.length; i++) {
            int x = cx + pos[i][0], z = cz + pos[i][1];
            sign(w, x, cy, z, faces[i], signs[i][0], signs[i][1], signs[i][2]);
            // second sign stacked for the remaining lines
            sign(w, x, cy + 1, z, faces[i], signs[i][3], signs[i][4], signs[i][5]);
        }

        // arrows (signposts) pointing to gallery (north) and mechanics (west)
        sign(w, cx, cy, cz - 6, BlockFace.SOUTH, "§aГАЛЕРЕЯ →", "§7на север", "§7все предметы", "§7с книгами");
        sign(w, cx - 6, cy, cz, BlockFace.EAST, "§aМЕХАНИКИ ←", "§7на запад", "§7стенды и", "§7обряды");
    }

    // ---- gallery ----

    private void buildGallery(Location base) {
        World w = base.getWorld();
        int cx = base.getBlockX(), cy = base.getBlockY(), gz = base.getBlockZ();

        List<ItemStack> showcaseItems = galleryItems();
        List<String[]> books = galleryBooks();
        int half = showcaseItems.size() / 2; // 13 per wall

        // floor of the corridor
        for (int x = cx - 21; x <= cx + 21; x++) {
            for (int z = gz - 2; z <= gz + 5; z++) {
                set(w, x, cy - 1, z, Material.POLISHED_ANDESITE);
            }
        }

        for (int i = 0; i < showcaseItems.size(); i++) {
            boolean north = i < half;
            int row = north ? i : i - half;
            int x = cx - 18 + row * 3;
            int idx = north ? i : i;
            int wallZ = north ? gz - 2 : gz + 5;
            int lecternZ = north ? gz : gz + 3;
            int signZ = north ? gz - 1 : gz + 4;
            BlockFace face = north ? BlockFace.SOUTH : BlockFace.NORTH;

            // wall segment (3 wide for the booth)
            for (int dx = 0; dx <= 2; dx++) {
                for (int y = 0; y <= 4; y++) {
                    set(w, x - 1 + dx, cy + y, wallZ, Material.SPRUCE_PLANKS);
                }
            }
            // item frame on the wall
            Location frameLoc = new Location(w, x + 0.5, cy + 2, signZ + 0.5);
            spawnFrame(frameLoc, face, showcaseItems.get(i));
            // lectern with the book
            Block lecternBlock = w.getBlockAt(x, cy, lecternZ);
            lecternBlock.setType(Material.LECTERN, false);
            if (lecternBlock.getBlockData() instanceof org.bukkit.block.data.type.Lectern ld) {
                ld.setFacing(face);
                lecternBlock.setBlockData(ld, false);
            }
            if (lecternBlock.getState() instanceof Lectern lec) {
                lec.getInventory().setItem(0, book(books.get(i)));
                lec.update(true, false);
            }
            if (lecternBlock.getBlockData() instanceof org.bukkit.block.data.type.Lectern ld2) {
                ld2.setHasBook(true);
                lecternBlock.setBlockData(ld2, false);
            }
            // name sign on the wall above the lectern
            wallSign(w, x, cy + 1, signZ, face, "§e" + showcaseItems.get(i).getItemMeta().getDisplayName());
        }
        // entrance sign at the south end of the corridor
        sign(w, cx, cy, gz + 7, BlockFace.NORTH, "§b§lГАЛЕРЕЯ ПРЕДМЕТОВ", "§7ПКМ по кафедре — открыть книгу", "§7Рамки на стене — для вида", "§7Каждый предмет со своей книгой");
    }

    private void spawnFrame(Location loc, BlockFace facing, ItemStack item) {
        try {
            ItemFrame frame = (ItemFrame) loc.getWorld().spawnEntity(loc, EntityType.ITEM_FRAME);
            frame.setFacingDirection(facing, true);
            frame.setFixed(true);
            frame.setItemDropChance(0f);
            frame.setInvulnerable(true);
            frame.setItem(item.clone());
        } catch (Throwable t) {
            plugin.getLogger().warning("frame: " + t.getMessage());
        }
    }

    private List<ItemStack> galleryItems() {
        List<ItemStack> list = new ArrayList<>();
        for (Items.Tier t : Items.tiers()) {
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                list.add(items.clothing(t, part));
            }
        }
        list.add(items.woolPadding());
        list.add(items.furHide());
        list.add(items.liveCoal());
        list.add(items.warmStone());
        list.add(warmer.make());
        list.add(plugin.hearthMagic().makeCharm());
        list.add(items.thawScroll());
        list.add(plugin.bag().bag());
        list.add(items.handWarmer());
        list.add(items.thermometer());
        list.add(items.barometer());
        list.add(items.flax());
        list.add(items.cottonGrass());
        list.add(items.thyme());
        list.add(items.fabric());
        list.add(items.tea());
        return list;
    }

    private List<String[]> galleryBooks() {
        List<String[]> books = new ArrayList<>();
        for (Items.Tier t : Items.tiers()) {
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                books.add(clothBook(t, part));
            }
        }
        books.add(new String[]{"Шерстяная подкладка", "§7Материал для стёганой одежды.", "§7Крафт: 2 шерсти + нить,", "§7или 2 ткани + нить.", "", "§7Ткань: 2 льна."});
        books.add(new String[]{"Шкура", "§7Снимается с замёрзших зверей:", "§7коза — всегда, белый","§7медведь — 1-2, stray и", "§7frostbite — с шансом.", "§7Нужна для меховой брони."});
        books.add(new String[]{"Живой уголь", "§7Горит жарче обычного.", "§7Крафт: уголь + смола.", "§7Нужен для пламенной", "§7брони и большого очага.", "§7Топливо для костра: 15 мин."});
        books.add(new String[]{"Тёплый камень", "§7В руке греет на +2°C.", "§7Крафт: кремень + уголь.", "§7Остывает и греется у огня.", "§7Нужен для грелки."});
        books.add(new String[]{"Грелка для рук", "§7Греет на +2°C и", "§7защищает руки от", "§7замедления копания.", "§7Работает в руке или", "§7в слотах 1-2 хотбара."});
        books.add(new String[]{"Очаговый оберег", "§7При обморожении", "§7возвращает +25 тепла.", "§73 заряда. Перезарядка —", "§7ПКМ по костру с живым углём.", "§7Крафт: аметист + уголь + золото."});
        books.add(new String[]{"Свиток оттепели", "§7ПКМ — тёплый оазис", "§7радиусом 12 на 15 мин:", "§7+10°C внутри.", "§7Спасает теплицу в стужу.", "§7Крафт: бумага + светокамень + уголь."});
        books.add(new String[]{"Мешок", "§7Девять слотов.", "§7ПКМ — открыть.", "§7Содержимое хранится", "§7в самом предмете."});
        books.add(new String[]{"Грелка (детали)", "§7Заряд 100. Тратится", "§7сам (≈6-7 минут).", "§7Заряжается у огня.", "§7Крафт: тёплый камень", "§7+ шерстяная подкладка."});
        books.add(new String[]{"Термометр", "§7ПКМ — узнать воздух,", "§7ощущаемую температуру,", "§7одежду, уровень фронта", "§7и тепло тела.", "§7Крафт: стекло + редстоун + золото."});
        books.add(new String[]{"Барометр фронта", "§7ПКМ — через сколько", "§7дней сменится фронт", "§7и каким он станет.", "§7Крафт: стекло + редстоун + железо."});
        books.add(new String[]{"Лён", "§7Растёт в теплице.", "§72 льна → 2 ткани.", "§7Ткань идёт на подкладку.", "§7Заменяет шерсть."});
        books.add(new String[]{"Пушица", "§7Замена перьям.", "§7Растёт в тёплой теплице.", "§7Для стрел и украшений.", "§7Собирается как трава."});
        books.add(new String[]{"Чабрец", "§7Трава для чая.", "§7Крафт чая: чаша + чабрец.", "§7Горячий чай греет", "§7и восстанавливает силы."});
        books.add(new String[]{"Ткань", "§7Из льна. Мягкая основа", "§7для подкладки и одежды.", "§72 ткани + нить =", "§7шерстяная подкладка."});
        books.add(new String[]{"Горячий чай", "§7Согревает на пару минут", "§7и даёт тепло телу.", "§7Крафт: чаша + чабрец.", "§7Пить в тепле."});
        return books;
    }

    private String[] clothBook(Items.Tier t, String part) {
        String name = t.title + " " + t.partName(part);
        String warm = "§7Тепло: §b+" + (int) t.warmthOf(part) + "°C.";
        String[] how;
        if (t.id.equals("quilted")) {
            how = new String[]{"§7Крафт: вокруг кожаной", "§7части — 4 подкладки."};
        } else if (t.id.equals("fur")) {
            how = new String[]{"§7Крафт: стёганая часть,", "§72 шкуры и подкладка."};
        } else {
            how = new String[]{"§7Крафт: меховая часть,", "§72 живого угля и подкладка."};
        }
        return new String[]{
                name,
                warm,
                "§7Свой уровень: " + (t.id.equals("quilted") ? "1" : t.id.equals("fur") ? "2" : "3"),
                how[0], how[1],
                "§7Надевается как броня."
        };
    }

    private ItemStack book(String[] lines) {
        ItemStack b = new ItemStack(Material.WRITTEN_BOOK);
        if (b.getItemMeta() instanceof BookMeta bm) {
            bm.setTitle(lines[0].replace("§", "").substring(0, Math.min(32, lines[0].replace("§", "").length())));
            bm.setAuthor("FrostFront");
            StringBuilder page = new StringBuilder();
            page.append("§0§l").append(lines[0]).append("\n\n");
            for (int i = 1; i < lines.length; i++) page.append(lines[i]).append("\n");
            bm.setPages(page.toString());
            b.setItemMeta(bm);
        }
        return b;
    }

    // ---- mechanics stands ----

    private void buildMechanics(Location base) {
        World w = base.getWorld();
        int cx = base.getBlockX(), cy = base.getBlockY(), cz = base.getBlockZ();

        // Stand 1: campfire fuel (a lit campfire with a chest of fuel and a sign)
        int x = cx, z = cz;
        set(w, x, cy - 1, z, Material.POLISHED_ANDESITE);
        Block camp = w.getBlockAt(x, cy, z);
        camp.setType(Material.CAMPFIRE, false);
        sign(w, x, cy + 1, z + 1, BlockFace.NORTH, "§e§lКОСТЁР", "§7ПКМ углём —", "§7подкинуть топливо.", "§7Без топлива гаснет.");
        set(w, x + 2, cy, z, Material.CHEST);
        if (w.getBlockAt(x + 2, cy, z).getState() instanceof org.bukkit.block.Chest ch) {
            ch.getBlockInventory().addItem(new ItemStack(Material.COAL, 8), new ItemStack(Material.OAK_LOG, 8));
        }
        sign(w, x + 2, cy + 1, z + 1, BlockFace.NORTH, "§7Топливо", "§7уголь/брёвна", "§7живой уголь", "§7дольше всех");

        // Stand 2: hand warmer + heat sources
        int x2 = cx, z2 = cz - 4;
        set(w, x2, cy - 1, z2, Material.POLISHED_ANDESITE);
        set(w, x2, cy, z2, Material.LANTERN);
        sign(w, x2, cy, z2 + 1, BlockFace.NORTH, "§e§lГРЕЛКА И ТЕПЛО", "§7Держи грелку в руке", "§7или слотах 1-2.", "§7Заряжается у огня.");
        // a second campfire next to demonstrate recharge
        Block camp2 = w.getBlockAt(x2 + 2, cy, z2);
        camp2.setType(Material.CAMPFIRE, false);

        // Stand 3: altar demo (the real altar structure)
        int x3 = cx + 4, z3 = cz;
        set(w, x3, cy - 1, z3, Material.CRYING_OBSIDIAN);
        set(w, x3, cy, z3, Material.CHISELED_STONE_BRICKS);
        set(w, x3 + 1, cy, z3, Material.NETHER_BRICK_FENCE);
        set(w, x3 - 1, cy, z3, Material.NETHER_BRICK_FENCE);
        set(w, x3, cy, z3 + 1, Material.NETHER_BRICK_FENCE);
        set(w, x3, cy, z3 - 1, Material.NETHER_BRICK_FENCE);
        sign(w, x3 + 2, cy, z3, BlockFace.WEST, "§e§lАЛТАРЬ", "§7ПКМ по центру", "§7с подношением.", "§7На 5 уровне —", "§7Глубинный обряд.");

        // Stand 4: cauldron brewing
        int x4 = cx + 8, z4 = cz;
        set(w, x4, cy - 1, z4, Material.POLISHED_ANDESITE);
        set(w, x4, cy, z4, Material.WATER_CAULDRON);
        sign(w, x4, cy + 1, z4 + 1, BlockFace.NORTH, "§e§lКОТЁЛ", "§7ПКМ дынным ломтиком", "§7или аметистом с", "§7реагентами и бутылкой.");
    }
}
