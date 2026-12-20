package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The single FrostFront admin command: /frost <sub> … (alias /ff).
 *
 * Every subcommand has a short alias and a Russian name:
 *   help (h, справка)
 *   status (st, статус)
 *   set <0-5> (уровень)
 *   auto on|off (авто)
 *   border [radius] (граница)
 *   snow on|off (снег)
 *   give <ник> <вид> [кол-во] (выдать)
 *   items (список видов)
 *   cutscene <0-5> (кат-сцена)
 *   testmap (тест-карта)
 *   showcase (демо-карта)
 *   reload (перечитать)
 *   selftest (самопроверка)
 *
 * Tab-completion covers subcommands, levels, on/off and item kinds.
 */
public final class FrostCommand implements CommandExecutor, TabCompleter {

    private static final String[][] TOP = {
            {"help", "h", "справка", "?", "Список команд"},
            {"status", "st", "статус", "Состояние фронта, границы и твоего тепла"},
            {"set", "уровень", "Установить уровень фронта 0–5"},
            {"auto", "авто", "Авто-расписание по дням сезона: on|off"},
            {"border", "граница", "Показать/задать радиус границы мира"},
            {"snow", "снег", "Снегопад: on|off"},
            {"give", "выдать", "Выдать предмет: give <ник> <вид> [кол-во]"},
            {"items", "виды", "Список всех видов предметов для give"},
            {"cutscene", "сцена", "Проиграть кат-сцену уровня 0–5"},
            {"testmap", "карта", "Собрать тест-карту и телепортироваться"},
            {"showcase", "демо", "Собрать демо-карту в текущем мире"},
            {"reload", "rl", "Перечитать конфиг"},
            {"selftest", "тест", "Проверить предметы и компоненты"},
    };

    private static final String[] LEVELS = {"0", "1", "2", "3", "4", "5"};
    private static final String[] TOGGLE = {"on", "off"};

    private final FrostFrontPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final WarmthService warmth;
    private final Cutscene cutscene;
    private final Items items;
    private final Showcase showcase;

    public FrostCommand(FrostFrontPlugin plugin, Config cfg, FrostFrontState state, WarmthService warmth,
                        Cutscene cutscene, Items items, Showcase showcase) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.warmth = warmth;
        this.cutscene = cutscene;
        this.items = items;
        this.showcase = showcase;
    }

    // ---- command ----

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!s.hasPermission("frostfront.admin")) {
            msg(s, "§cНет прав. Нужно разрешение frostfront.admin.");
            return true;
        }
        if (args.length == 0) {
            help(s);
            return true;
        }
        String sub = canon(args[0]);
        switch (sub) {
            case "help" -> help(s);
            case "status" -> status(s);
            case "set" -> set(s, args);
            case "auto" -> auto(s, args);
            case "border" -> border(s, args);
            case "snow" -> snow(s, args);
            case "give" -> give(s, args);
            case "items" -> items(s);
            case "cutscene" -> cutscene(s, args);
            case "testmap" -> testmap(s);
            case "showcase" -> showcase(s);
            case "reload" -> {
                plugin.reloadAll();
                msg(s, "§aКонфиг перечитан.");
            }
            case "selftest" -> selftest(s);
            default -> {
                msg(s, "§cНеизвестная подкоманда: §f" + args[0]);
                msg(s, "§7Список команд: §f/" + label + " help");
            }
        }
        return true;
    }

    /** Maps any alias (English short, Russian) to the canonical subcommand id. */
    static String canon(String raw) {
        String a = raw.toLowerCase(Locale.ROOT);
        return switch (a) {
            case "h", "справка", "?" -> "help";
            case "st", "статус" -> "status";
            case "уровень" -> "set";
            case "авто" -> "auto";
            case "граница" -> "border";
            case "снег" -> "snow";
            case "выдать" -> "give";
            case "виды" -> "items";
            case "сцена" -> "cutscene";
            case "карта" -> "testmap";
            case "демо" -> "showcase";
            case "rl", "перечитать", "reloadcfg" -> "reload";
            case "тест", "проверка" -> "selftest";
            default -> a;
        };
    }

    // ---- help ----

    private void help(CommandSender s) {
        msg(s, "§8§m───§r §b§lFrostFront §7— команды §8§m───");
        msg(s, "§7Основные:");
        msg(s, " §b/frost status §7(st, статус) — фронт, день сезона, граница и твоё тепло");
        msg(s, " §b/frost set <0-5> §7(уровень) — сразу сменить уровень фронта");
        msg(s, " §b/frost auto <on|off> §7(авто) — авто-расписание по дням сезона");
        msg(s, " §b/frost border [радиус] §7(граница) — посмотреть или задать границу мира");
        msg(s, " §b/frost snow <on|off> §7(снег) — снегопад");
        msg(s, "§7Предметы:");
        msg(s, " §b/frost give <ник> <вид> [кол-во] §7(выдать) — выдать предмет");
        msg(s, " §b/frost items §7(виды) — список видов предметов");
        msg(s, "§7Тесты и карты:");
        msg(s, " §b/frost testmap §7(карта) — собрать тест-карту и перейти на неё");
        msg(s, " §b/frost showcase §7(демо) — демо-карта в текущем мире");
        msg(s, " §b/frost cutscene <0-5> §7(сцена) — кат-сцена смены фронта");
        msg(s, " §b/frost selftest §7(тест) — проверить предметы и компоненты");
        msg(s, "§7Прочее:");
        msg(s, " §b/frost reload §7(rl) — перечитать конфиг");
        msg(s, "§8Быстрый алиас: §7/ff §8| Уровни: §e0 Оттепель §7· §b1 Иней §32 Заморозки §7· §93 Метель §7· §54 Стужа §7· §c5 Лютый мороз");
    }

    // ---- status ----

    private void status(CommandSender s) {
        FrostLevel l = FrostLevel.of(state.effectiveLevel());
        msg(s, "§8§m───§r §b§lFrostFront §7— статус §8§m───");
        msg(s, "§7Фронт: §f" + l.level + " §7(" + l.color + l.title + "§7)§8 · §7эффективный: §f" + state.effectiveLevel());
        String drop = state.tempDropUntil() > System.currentTimeMillis() ? " §8(временная оттепель)" : "";
        msg(s, "§7День сезона: §f" + plugin.seasonDay() + drop + " §8· §7старт: §f" + state.seasonStart());
        if (plugin.frontEvents().active()) {
            msg(s, "§cБуран: §fещё " + plugin.frontEvents().remainingSeconds() + " с §8(+1 уровень)");
        }
        msg(s, "§7Авто: " + (cfg.auto && state.auto() ? "§aвкл" : "§cвыкл") + " §8· §7точек расписания: §f" + cfg.schedule.size());
        if (cfg.borderEnabled) {
            int radius = plugin.border().radiusForDay(plugin.seasonDay());
            msg(s, "§7Граница: §fрадиус " + radius + " §7блоков");
        }
        msg(s, "§7Животные: шанс спавна §f" + Math.round(cfg.animalSpawnChance[Math.max(0, Math.min(5, state.effectiveLevel()))] * 100)
                + "% §7(уровень " + state.effectiveLevel() + ")");
        if (s instanceof Player p) {
            var st = warmth.stateOf(p);
            msg(s, "§7Ты: тепло §f" + Math.round(st.warmth) + "§7/100, ощущ. §f" + Math.round(st.lastEff)
                    + "°§7, одежда §f+" + Math.round(st.lastClothes) + "°§7, укрытие "
                    + (st.sheltered ? "§aда" : "§7нет"));
        }
    }

    // ---- set ----

    private void set(CommandSender s, String[] args) {
        if (args.length < 2) {
            msg(s, "§cФормат: §f/frost set <0-5>");
            return;
        }
        Integer lv = parseInt(args[1]);
        if (lv == null || lv < 0 || lv > 5) {
            msg(s, "§cУровень должен быть числом 0–5. Например: §f/frost set 4");
            return;
        }
        int old = state.level();
        state.setLevel(lv);
        state.save();
        cutscene.play(state.level(), old, false);
        plugin.visibility().apply(state.level());
        FrostLevel fl = FrostLevel.of(state.level());
        msg(s, "§aУровень фронта: §f" + state.level() + " §7(" + fl.color + fl.title + "§7)");
    }

    // ---- auto ----

    private void auto(CommandSender s, String[] args) {
        if (args.length < 2) {
            msg(s, "§cФормат: §f/frost auto <on|off>");
            return;
        }
        Boolean on = parseToggle(args[1]);
        if (on == null) {
            msg(s, "§cУкажи on или off. Например: §f/frost auto on");
            return;
        }
        state.setAuto(on);
        state.save();
        msg(s, "§aАвто-расписание: " + (on ? "включено" : "выключено"));
    }

    // ---- border ----

    private void border(CommandSender s, String[] args) {
        if (args.length >= 2) {
            Integer r = parseInt(args[1]);
            if (r == null || r < 16) {
                msg(s, "§cРадиус должен быть числом не меньше 16. Например: §f/frost border 1200");
                return;
            }
            for (World w : Bukkit.getWorlds()) {
                if (w.getEnvironment() == World.Environment.NORMAL) {
                    w.getWorldBorder().setCenter(w.getSpawnLocation().getX(), w.getSpawnLocation().getZ());
                    w.getWorldBorder().setSize(r * 2.0);
                }
            }
            state.setLastBorderRadius(r);
            state.save();
            msg(s, "§aГраница мира: радиус §f" + r + " §7блоков");
            return;
        }
        int radius = plugin.border().radiusForDay(plugin.seasonDay());
        msg(s, "§7Граница по расписанию: радиус §f" + radius + " §7(день " + plugin.seasonDay()
                + "). Задать вручную: §f/frost border <радиус>");
    }

    // ---- snow ----

    private void snow(CommandSender s, String[] args) {
        if (args.length < 2) {
            msg(s, "§cФормат: §f/frost snow <on|off>");
            return;
        }
        Boolean on = parseToggle(args[1]);
        if (on == null) {
            msg(s, "§cУкажи on или off. Например: §f/frost snow on");
            return;
        }
        state.setSnowDisabled(!on);
        state.save();
        if (!on) {
            for (World w : Bukkit.getWorlds()) {
                if (w.getEnvironment() == World.Environment.NORMAL) {
                    w.setStorm(false);
                    w.setWeatherDuration(0);
                }
            }
        }
        msg(s, "§aСнег: " + (on ? "включён" : "выключен"));
    }

    // ---- give ----

    private void give(CommandSender s, String[] args) {
        if (args.length < 3) {
            msg(s, "§cФормат: §f/frost give <ник> <вид> [кол-во]");
            msg(s, "§7Виды: §f/frost items");
            return;
        }
        Player p = Bukkit.getPlayerExact(args[1]);
        if (p == null) {
            msg(s, "§cИгрок §f" + args[1] + "§c не в сети.");
            return;
        }
        String kind = args[2].toLowerCase(Locale.ROOT);
        org.bukkit.inventory.ItemStack item = plugin.itemOfKind(kind);
        if (item == null) {
            msg(s, "§cНеизвестный вид: §f" + args[2]);
            msg(s, "§7Все виды: §f/frost items");
            return;
        }
        int amount = 1;
        if (args.length >= 4) {
            Integer n = parseInt(args[3]);
            if (n == null || n < 1 || n > 64) {
                msg(s, "§cКоличество — число 1–64.");
                return;
            }
            amount = n;
        }
        int left = amount;
        while (left > 0) {
            int batch = Math.min(left, item.getMaxStackSize() > 0 ? item.getMaxStackSize() : 64);
            org.bukkit.inventory.ItemStack copy = item.clone();
            copy.setAmount(batch);
            for (org.bukkit.inventory.ItemStack rest : p.getInventory().addItem(copy).values()) {
                p.getWorld().dropItemNaturally(p.getLocation(), rest);
            }
            left -= batch;
        }
        String name = item.getItemMeta() != null && item.getItemMeta().getDisplayName() != null
                && !item.getItemMeta().getDisplayName().isBlank()
                ? stripColors(item.getItemMeta().getDisplayName())
                : kind;
        msg(s, "§aВыдано: §f" + name + (amount > 1 ? " §7×" + amount : "") + " §7→ " + p.getName());
    }

    /** All item kinds accepted by give / admin-gift, sorted. */
    static List<String> itemKinds() {
        return List.of(
                "quilted-helmet", "quilted-chestplate", "quilted-leggings", "quilted-boots",
                "fur-helmet", "fur-chestplate", "fur-leggings", "fur-boots",
                "flame-helmet", "flame-chestplate", "flame-leggings", "flame-boots",
                "wool-padding", "fur-hide", "live-coal", "warm-stone", "hearth-charm", "thaw-scroll",
                "flax", "cotton-grass", "thyme", "fabric", "tea", "hand-warmer",
                "thermometer", "barometer", "bag", "elytra");
    }

    private void items(CommandSender s) {
        msg(s, "§8§m───§r §b§lВиды предметов для /frost give §8§m───");
        msg(s, "§7Одежда (§bстёганая §7→ §6меховая §7→ §cпламенная§7):");
        msg(s, " §fquilted-helmet §8| §fquilted-chestplate §8| §fquilted-leggings §8| §fquilted-boots");
        msg(s, " §ffur-helmet §8| §ffur-chestplate §8| §ffur-leggings §8| §ffur-boots");
        msg(s, " §fflame-helmet §8| §fflame-chestplate §8| §fflame-leggings §8| §fflame-boots");
        msg(s, "§7Материалы и вещи:");
        msg(s, " §fwool-padding §8| §ffur-hide §8| §flive-coal §8| §fwarm-stone §8| §fhearth-charm §8| §fthaw-scroll");
        msg(s, " §fflax §8| §fcotton-grass §8| §fthyme §8| §ffabric §8| §ftea §8| §fhand-warmer");
        msg(s, " §fthermometer §8| §fbarometer §8| §fbag §8| §felytra");
        msg(s, "§8Пример: §7/frost give <ник> flame-helmet 1");
    }

    // ---- cutscene ----

    private void cutscene(CommandSender s, String[] args) {
        int lv = 5;
        if (args.length >= 2) {
            Integer parsed = parseInt(args[1]);
            if (parsed == null || parsed < 0 || parsed > 5) {
                msg(s, "§cУровень должен быть числом 0–5. Например: §f/frost cutscene 5");
                return;
            }
            lv = parsed;
        }
        int current = state.effectiveLevel();
        int from = current == lv ? (lv == 0 ? 1 : lv - 1) : current;
        cutscene.play(lv, from, false);
        FrostLevel fl = FrostLevel.of(lv);
        msg(s, "§aКат-сцена: уровень " + lv + " (" + fl.color + fl.title + "§a)");
    }

    // ---- maps ----

    private void testmap(CommandSender s) {
        if (s instanceof Player p) {
            plugin.testMap().open(p);
        } else {
            World w = plugin.testMap().ensureWorld();
            plugin.testMap().build(w);
            msg(s, "§aТест-карта собрана в мире §f" + w.getName());
        }
    }

    private void showcase(CommandSender s) {
        World w = (s instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
        showcase.build(w);
        var hub = showcase.hubLocation(w);
        msg(s, "§aДемо-карта FrostFront собрана в мире §f" + w.getName()
                + "§a. Хаб: §f" + hub.getBlockX() + " " + hub.getBlockY() + " " + hub.getBlockZ());
    }

    // ---- selftest ----

    private void selftest(CommandSender s) {
        int ok = 0, fail = 0;
        List<String> failed = new ArrayList<>();
        for (Items.Tier t : Items.tiers()) {
            for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                try {
                    org.bukkit.inventory.ItemStack it = items.clothing(t, part);
                    boolean hasModel = it.hasData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL);
                    boolean hasEq = it.hasData(io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE);
                    if (!hasModel || !hasEq) {
                        fail++;
                        failed.add(t.id + "_" + part + " (model=" + hasModel + ", equippable=" + hasEq + ")");
                    } else ok++;
                } catch (Throwable ex) {
                    fail++;
                    failed.add(t.id + "_" + part + " (" + ex.getClass().getSimpleName() + ")");
                }
            }
        }
        for (String kind : itemKinds()) {
            if (kind.contains("-helmet") || kind.contains("-chestplate") || kind.contains("-leggings") || kind.contains("-boots")) continue;
            try {
                if (plugin.itemOfKind(kind) == null) {
                    fail++;
                    failed.add(kind + " (null)");
                } else ok++;
            } catch (Throwable ex) {
                fail++;
                failed.add(kind + " (" + ex.getClass().getSimpleName() + ")");
            }
        }
        for (String f : failed) plugin.getLogger().warning("selftest: " + f);
        if (!failed.isEmpty()) msg(s, "§cНе прошло: §f" + String.join(", ", failed));
        msg(s, "§aСамопроверка: §fok=" + ok + " §7fail=" + fail);
    }

    // ---- tab completion ----

    @Override
    public List<String> onTabComplete(CommandSender s, Command cmd, String label, String[] args) {
        if (!s.hasPermission("frostfront.admin")) return List.of();
        if (args.length == 1) {
            List<String> out = new ArrayList<>();
            for (String[] t : TOP) if (t[0].startsWith(args[0].toLowerCase(Locale.ROOT))) out.add(t[0]);
            return out;
        }
        String sub = canon(args[0]);
        if (args.length == 2) {
            switch (sub) {
                case "set", "cutscene" -> { return filter(LEVELS, args[1]); }
                case "auto", "snow" -> { return filter(TOGGLE, args[1]); }
                case "give" -> { return filter(playerNames(), args[1]); }
                case "border" -> { return filter(new String[]{"1000", "1200", "1500", "2000"}, args[1]); }
                default -> { }
            }
        }
        if (args.length == 3 && sub.equals("give")) return filter(itemKinds(), args[2]);
        if (args.length == 4 && sub.equals("give")) return filter(new String[]{"1", "2", "4", "8", "16", "32", "64"}, args[3]);
        return List.of();
    }

    private static List<String> playerNames() {
        List<String> names = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) names.add(p.getName());
        return names;
    }

    private static List<String> filter(String[] options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase(Locale.ROOT).startsWith(p)) out.add(o);
        return out;
    }

    private static List<String> filter(List<String> options, String prefix) {
        String p = prefix.toLowerCase(Locale.ROOT);
        List<String> out = new ArrayList<>();
        for (String o : options) if (o.toLowerCase(Locale.ROOT).startsWith(p)) out.add(o);
        return out;
    }

    // ---- helpers ----

    private static void msg(CommandSender s, String line) {
        s.sendMessage(line);
    }

    static Integer parseInt(String raw) {
        try {
            return Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    static Boolean parseToggle(String raw) {
        String a = raw.toLowerCase(Locale.ROOT);
        if (a.equals("on") || a.equals("вкл") || a.equals("true") || a.equals("1") || a.equals("да")) return true;
        if (a.equals("off") || a.equals("выкл") || a.equals("false") || a.equals("0") || a.equals("нет")) return false;
        return null;
    }

    static String stripColors(String s) {
        return s.replaceAll("(?i)§[0-9a-fk-or]", "");
    }
}
