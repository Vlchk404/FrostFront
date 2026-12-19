package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

/**
 * /frost status|set <0-5>|auto on|off|give <player> <kind>|cutscene test [level]|reload
 */
public final class FrostCommand implements CommandExecutor {

    private final FrostFrontPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final FrontScheduler scheduler;
    private final WarmthService warmth;
    private final Clothing clothing;
    private final Cutscene cutscene;
    private final Climate climate;
    private final Items items;
    private final HandWarmer handWarmer;
    private final Showcase showcase;

    public FrostCommand(FrostFrontPlugin plugin, Config cfg, FrostFrontState state, FrontScheduler scheduler,
                        WarmthService warmth, Clothing clothing, Cutscene cutscene, Climate climate, Items items,
                        HandWarmer handWarmer, Showcase showcase) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.scheduler = scheduler;
        this.warmth = warmth;
        this.clothing = clothing;
        this.cutscene = cutscene;
        this.climate = climate;
        this.items = items;
        this.handWarmer = handWarmer;
        this.showcase = showcase;
    }

    @Override
    public boolean onCommand(CommandSender s, Command cmd, String label, String[] args) {
        if (!s.hasPermission("frostfront.admin")) {
            s.sendMessage("§cНет прав.");
            return true;
        }
        if (args.length == 0) {
            s.sendMessage("§7/frost status | set <0-5> | auto on|off | give <player> <kind> | cutscene test [level] | reload");
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "status" -> {
                FrostLevel l = FrostLevel.of(state.level());
                s.sendMessage("§7Уровень: §f" + l.level + " §7(" + l.color + l.title + "§7)");
                s.sendMessage("§7День сезона: §f" + plugin.seasonDay() + " §7| старт: §f" + state.seasonStart());
                s.sendMessage("§7Авто: §f" + (cfg.auto && state.auto()) + " §7| расписание: §f" + cfg.schedule.size() + " точек");
                if (cfg.borderEnabled) {
                    int radius = plugin.border().radiusForDay(plugin.seasonDay());
                    s.sendMessage("§7Граница: §fрадиус " + radius + " §7(день " + plugin.seasonDay() + ")");
                }
                s.sendMessage("§7Животные: шанс спавна §f" + cfg.animalSpawnChance[Math.max(0, Math.min(5, state.effectiveLevel()))]);
                if (s instanceof Player p) {
                    var st = warmth.stateOf(p);
                    s.sendMessage("§7Ты: тепло §f" + Math.round(st.warmth) + "§7, ощущ. §f" + Math.round(st.lastEff)
                            + "°§7, одежда §f+" + Math.round(st.lastClothes) + "°§7, укрытие §f" + st.sheltered);
                }
            }
            case "border" -> {
                int radius = plugin.border().radiusForDay(plugin.seasonDay());
                if (args.length >= 2) {
                    try {
                        int r = Integer.parseInt(args[1]);
                        for (org.bukkit.World w : Bukkit.getWorlds()) {
                            if (w.getEnvironment() == org.bukkit.World.Environment.NORMAL) {
                                w.getWorldBorder().setCenter(w.getSpawnLocation().getX(), w.getSpawnLocation().getZ());
                                w.getWorldBorder().setSize(r * 2.0);
                            }
                        }
                        state.setLastBorderRadius(r);
                        state.save();
                        s.sendMessage("§aГраница: радиус " + r);
                    } catch (NumberFormatException e) {
                        s.sendMessage("§cНе число.");
                    }
                } else {
                    s.sendMessage("§7Граница по расписанию: радиус §f" + radius + " §7(день " + plugin.seasonDay() + ")");
                }
            }
            case "set" -> {
                if (args.length < 2) { s.sendMessage("§c/frost set <0-5>"); return true; }
                try {
                    int lv = Integer.parseInt(args[1]);
                    int old = state.level();
                    state.setLevel(lv);
                    state.save();
                    cutscene.play(state.level(), old, false);
                    plugin.visibility().apply(state.level());
                    s.sendMessage("§aУровень фронта: " + state.level() + " (" + FrostLevel.of(state.level()).title + ")");
                } catch (NumberFormatException e) {
                    s.sendMessage("§cНе число.");
                }
            }
            case "auto" -> {
                if (args.length < 2) { s.sendMessage("§7/frost auto on|off"); return true; }
                boolean on = args[1].equalsIgnoreCase("on");
                state.setAuto(on);
                state.save();
                s.sendMessage("§aАвто-расписание: " + (on ? "включено" : "выключено"));
            }
            case "give" -> {
                if (args.length < 3) { s.sendMessage("§c/frost give <player> <kind>"); return true; }
                Player p = Bukkit.getPlayerExact(args[1]);
                if (p == null) { s.sendMessage("§cИгрок не найден."); return true; }
                String kind = args[2].toLowerCase();
                org.bukkit.inventory.ItemStack item = plugin.itemOfKind(kind);
                if (item == null) { s.sendMessage("§cНеизвестный вид. quilted-*|fur-*|flame-*|wool-padding|fur-hide|live-coal|warm-stone|hearth-charm|thaw-scroll|flax|cotton-grass|thyme|fabric|tea|bag|thermometer|barometer|hand-warmer"); return true; }
                p.getInventory().addItem(item);
                s.sendMessage("§aВыдано.");
            }
            case "cutscene" -> {
                if (args.length >= 2 && args[1].equalsIgnoreCase("test")) {
                    int lv = args.length >= 3 ? parseIntOr(args[2], 5) : 5;
                    cutscene.play(lv, Math.max(0, lv - 1), false);
                    s.sendMessage("§aКат-сцена уровня " + lv);
                } else {
                    s.sendMessage("§7/frost cutscene test [level]");
                }
            }
            case "snow" -> {
                if (args.length < 2) { s.sendMessage("§7/frost snow on|off"); return true; }
                boolean off = args[1].equalsIgnoreCase("off");
                state.setSnowDisabled(off);
                state.save();
                if (off) {
                    for (org.bukkit.World w : Bukkit.getWorlds()) {
                        if (w.getEnvironment() == org.bukkit.World.Environment.NORMAL) { w.setStorm(false); w.setWeatherDuration(0); }
                    }
                }
                s.sendMessage("§aСнег: " + (off ? "выключен" : "включён"));
            }
            case "showcase" -> {
                org.bukkit.World w = (s instanceof Player p) ? p.getWorld() : Bukkit.getWorlds().get(0);
                showcase.build(w);
                var hub = showcase.hubLocation(w);
                String msg = "§aДемо-карта FrostFront построена. Хаб: " + hub.getBlockX() + " " + hub.getBlockY() + " " + hub.getBlockZ();
                s.sendMessage(msg);
                if (s instanceof Player p) { p.sendMessage(msg); }
            }
            case "testmap" -> {
                if (s instanceof Player p) {
                    plugin.testMap().open(p);
                } else {
                    org.bukkit.World w = plugin.testMap().ensureWorld();
                    plugin.testMap().build(w);
                    s.sendMessage("§aТест-карта собрана в мире " + w.getName());
                }
            }
            case "reload" -> {
                plugin.reloadAll();
                s.sendMessage("§aКонфиг перечитан.");
            }
            case "selftest" -> {
                int ok = 0, fail = 0;
                for (Items.Tier t : Items.tiers()) {
                    for (String part : new String[]{"helmet", "chestplate", "leggings", "boots"}) {
                        try {
                            org.bukkit.inventory.ItemStack it = items.clothing(t, part);
                            boolean hasModel = it.hasData(io.papermc.paper.datacomponent.DataComponentTypes.ITEM_MODEL);
                            boolean hasEq = it.hasData(io.papermc.paper.datacomponent.DataComponentTypes.EQUIPPABLE);
                            if (!hasModel || !hasEq) {
                                fail++;
                                plugin.getLogger().warning("selftest: " + t.id + "_" + part + " model=" + hasModel + " equippable=" + hasEq);
                            } else ok++;
                        } catch (Throwable ex) {
                            fail++;
                            plugin.getLogger().warning("selftest: " + t.id + "_" + part + " threw " + ex);
                        }
                    }
                }
                try {
                    items.woolPadding(); items.furHide(); items.liveCoal(); items.warmStone();
                    plugin.hearthMagic().makeCharm(); plugin.hearthMagic().makeScroll();
                    plugin.singleElytra().make();
                    ok += 7;
                } catch (Throwable ex) {
                    fail++;
                    plugin.getLogger().warning("selftest: material item threw " + ex);
                }
                plugin.getLogger().info("selftest: ok=" + ok + " fail=" + fail);
                s.sendMessage("§aSelftest: ok=" + ok + " fail=" + fail);
            }
            default -> s.sendMessage("§cНеизвестная подкоманда.");
        }
        return true;
    }

    private int parseIntOr(String s, int def) {
        try { return Integer.parseInt(s); } catch (NumberFormatException e) { return def; }
    }
}
