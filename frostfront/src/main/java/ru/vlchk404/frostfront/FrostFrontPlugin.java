package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Main plugin: wires front schedule, warmth tick, weather, cutscenes and greenhouse rules.
 */
public final class FrostFrontPlugin extends JavaPlugin {

    private Config cfg;
    private FrostFrontState state;
    private Climate climate;
    private Clothing clothing;
    private WarmthService warmth;
    private FrontScheduler scheduler;
    private Cutscene cutscene;
    private Visibility visibility;
    private GreenhouseListener greenhouse;
    private Items items;
    private Recipes recipes;
    private Drops drops;
    private Bag bag;
    private HandWarmer handWarmer;
    private CampfireFuel campfireFuel;
    private WaterFreezer waterFreezer;
    private Tools tools;
    private Altars altars;
    private CauldronBrew cauldronBrew;
    private GreatHearth greatHearth;
    private HearthMagic hearthMagic;
    private FrontEvents frontEvents;
    private Structures structures;
    private Showcase showcase;
    private TestMap testMap;
    private Heaters heaters;
    private AnimalSpawns animalSpawns;
    private Border border;
    private SingleUseElytra singleElytra;
    private BukkitTask warmTick;
    private BukkitTask scheduleTick;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        cfg = new Config(getConfig());
        state = new FrostFrontState(this);
        state.load();
        wire();

        warmTick = Bukkit.getScheduler().runTaskTimer(this, () -> {
            warmth.tick();
            tickWeather();
            campfireFuel.tick(warmth.secondCounter());
            waterFreezer.tick(warmth.secondCounter());
            frontEvents.tick(warmth.secondCounter());
            hearthMagic.tick();
            heaters.tick();
        }, 20L, 20L);
        scheduleTick = Bukkit.getScheduler().runTaskTimer(this, () -> {
            scheduler.tick();
            border.tick();
        }, 40L, 200L);

        visibility.apply(state.effectiveLevel());
        border.apply();
        Bukkit.getScheduler().runTaskLater(this, () -> {
            var w = Bukkit.getWorlds().isEmpty() ? null : Bukkit.getWorlds().get(0);
            if (w != null) structures.ensure(w);
        }, 60L);
        getLogger().info("FrostFront enabled. Level=" + state.effectiveLevel() + ", seasonStart=" + state.seasonStart());
    }

    private void wire() {
        climate = new Climate(cfg);
        heaters = new Heaters(this, cfg);
        climate.setHeaters(heaters);
        animalSpawns = new AnimalSpawns(cfg, state, heaters);
        border = new Border(this, cfg, state);
        items = new Items(this);
        singleElytra = new SingleUseElytra(this, items);
        clothing = new Clothing(this, cfg);
        visibility = new Visibility(this, cfg);
        cutscene = new Cutscene(this, cfg, state);
        handWarmer = new HandWarmer(this, cfg, items);
        hearthMagic = new HearthMagic(this, cfg, state, items);
        warmth = new WarmthService(this, cfg, state, climate, clothing, cutscene, handWarmer, hearthMagic);
        scheduler = new FrontScheduler(cfg, state, this);
        greenhouse = new GreenhouseListener(this, cfg, state, warmth, climate);
        recipes = new Recipes(this, items, handWarmer);
        drops = new Drops(items);
        bag = new Bag(this);
        campfireFuel = new CampfireFuel(this, cfg, items);
        waterFreezer = new WaterFreezer(this, cfg, state);
        tools = new Tools(this, cfg, items, warmth);
        altars = new Altars(this, cfg, state, items);
        cauldronBrew = new CauldronBrew(this, items);
        greatHearth = new GreatHearth(this, cfg, state, items);
        frontEvents = new FrontEvents(this, cfg, state, cutscene, visibility);
        structures = new Structures(this, items);
        showcase = new Showcase(this, items, handWarmer);
        testMap = new TestMap(this);

        Bukkit.getPluginManager().registerEvents(warmth, this);
        Bukkit.getPluginManager().registerEvents(greenhouse, this);
        Bukkit.getPluginManager().registerEvents(drops, this);
        Bukkit.getPluginManager().registerEvents(bag, this);
        Bukkit.getPluginManager().registerEvents(campfireFuel, this);
        Bukkit.getPluginManager().registerEvents(tools, this);
        Bukkit.getPluginManager().registerEvents(altars, this);
        Bukkit.getPluginManager().registerEvents(cauldronBrew, this);
        Bukkit.getPluginManager().registerEvents(greatHearth, this);
        Bukkit.getPluginManager().registerEvents(hearthMagic, this);
        Bukkit.getPluginManager().registerEvents(singleElytra, this);
        Bukkit.getPluginManager().registerEvents(animalSpawns, this);
        Bukkit.getPluginManager().registerEvents(new SnowAccumulation(this, cfg, state), this);
        Bukkit.getPluginManager().registerEvents(new org.bukkit.event.Listener() {
            @org.bukkit.event.EventHandler(priority = org.bukkit.event.EventPriority.MONITOR)
            public void onJoin(org.bukkit.event.player.PlayerJoinEvent e) {
                var tm = Bukkit.getServerTickManager();
                if (tm.isFrozen()) {
                    tm.setFrozen(false);
                    getLogger().info("FrostFront: unfroze world on first player join (" + e.getPlayer().getName() + ")");
                }
                if (!cfg.adminGift.isEmpty() && !state.isGifted(e.getPlayer().getName())) {
                    state.markGifted(e.getPlayer().getName());
                    state.save();
                    for (String kind : cfg.adminGift) {
                        org.bukkit.inventory.ItemStack it = itemOfKind(kind.trim());
                        if (it != null) e.getPlayer().getInventory().addItem(it);
                    }
                    e.getPlayer().sendMessage("§6Стартовый набор зимнего сервера выдан.");
                }
            }
        }, this);
        recipes.register();
        if (getCommand("frost") != null) {
            FrostCommand fc = new FrostCommand(this, cfg, state, warmth, cutscene, items, showcase);
            getCommand("frost").setExecutor(fc);
            getCommand("frost").setTabCompleter(fc);
        }
    }

    @Override
    public void onDisable() {
        if (warmTick != null) warmTick.cancel();
        if (scheduleTick != null) scheduleTick.cancel();
        if (state != null) state.save();
    }

    /** Weather layer: with the Snowy Weather datapack cold biomes plus storm = snow. */
    private void tickWeather() {
        int lvl = state.effectiveLevel();
        boolean storm = lvl >= cfg.stormFromLevel && !state.snowDisabled();
        for (World w : Bukkit.getWorlds()) {
            if (w.getEnvironment() != World.Environment.NORMAL) continue;
            if (!storm) {
                if (w.hasStorm()) { w.setStorm(false); w.setWeatherDuration(0); }
                continue;
            }
            if (storm) {
                if (!w.hasStorm()) {
                    w.setStorm(true);
                    w.setWeatherDuration(24000);
                } else if (w.getWeatherDuration() < 6000) {
                    w.setWeatherDuration(24000);
                }
            } else if (w.hasStorm() && w.getWeatherDuration() < 6000) {
                w.setStorm(false);
            }
        }
    }

    public Config cfg() { return cfg; }
    public FrostFrontState state() { return state; }
    public Climate climate() { return climate; }
    public Clothing clothing() { return clothing; }
    public WarmthService warmth() { return warmth; }
    public FrontScheduler scheduler() { return scheduler; }
    public Cutscene cutscene() { return cutscene; }
    public Visibility visibility() { return visibility; }
    public GreenhouseListener greenhouse() { return greenhouse; }
    public Items items() { return items; }
    public HandWarmer handWarmer() { return handWarmer; }
    public Altars altars() { return altars; }
    public FrontEvents frontEvents() { return frontEvents; }
    public Structures structures() { return structures; }
    public Showcase showcase() { return showcase; }
    public TestMap testMap() { return testMap; }
    public Bag bag() { return bag; }
    public Recipes recipes() { return recipes; }
    public HearthMagic hearthMagic() { return hearthMagic; }
    public Heaters heaters() { return heaters; }
    public Border border() { return border; }
    public SingleUseElytra singleElytra() { return singleElytra; }

    /** Resolves a /frost give kind (or admin-gift entry) to an item; null if unknown. */
    public org.bukkit.inventory.ItemStack itemOfKind(String kind) {
        return switch (kind.toLowerCase()) {
            case "quilted-helmet" -> items.clothing(Items.QUILTED, "helmet");
            case "quilted-chestplate" -> items.clothing(Items.QUILTED, "chestplate");
            case "quilted-leggings" -> items.clothing(Items.QUILTED, "leggings");
            case "quilted-boots" -> items.clothing(Items.QUILTED, "boots");
            case "fur-helmet" -> items.clothing(Items.FUR, "helmet");
            case "fur-chestplate" -> items.clothing(Items.FUR, "chestplate");
            case "fur-leggings" -> items.clothing(Items.FUR, "leggings");
            case "fur-boots" -> items.clothing(Items.FUR, "boots");
            case "flame-helmet" -> items.clothing(Items.FLAME, "helmet");
            case "flame-chestplate" -> items.clothing(Items.FLAME, "chestplate");
            case "flame-leggings" -> items.clothing(Items.FLAME, "leggings");
            case "flame-boots" -> items.clothing(Items.FLAME, "boots");
            case "wool-padding" -> items.woolPadding();
            case "fur-hide" -> items.furHide();
            case "live-coal" -> items.liveCoal();
            case "warm-stone" -> items.warmStone();
            case "hearth-charm", "charm" -> hearthMagic.makeCharm();
            case "thaw-scroll", "scroll" -> hearthMagic.makeScroll();
            case "flax" -> items.flax();
            case "cotton-grass" -> items.cottonGrass();
            case "thyme" -> items.thyme();
            case "fabric" -> items.fabric();
            case "tea" -> items.tea();
            case "hand-warmer", "warmer" -> handWarmer.make();
            case "thermometer" -> items.thermometer();
            case "barometer" -> items.barometer();
            case "bag" -> bag.bag();
            case "elytra", "winter-elytra" -> singleElytra.make();
            default -> null;
        };
    }

    public void reloadAll() {
        reloadConfig();
        if (warmTick != null) warmTick.cancel();
        if (scheduleTick != null) scheduleTick.cancel();
        org.bukkit.event.HandlerList.unregisterAll(this);
        cfg = new Config(getConfig());
        wire();
        warmTick = Bukkit.getScheduler().runTaskTimer(this, () -> {
            warmth.tick();
            tickWeather();
            campfireFuel.tick(warmth.secondCounter());
            waterFreezer.tick(warmth.secondCounter());
            frontEvents.tick(warmth.secondCounter());
            hearthMagic.tick();
            heaters.tick();
        }, 20L, 20L);
        scheduleTick = Bukkit.getScheduler().runTaskTimer(this, () -> {
            scheduler.tick();
            border.tick();
        }, 40L, 200L);
        visibility.apply(state.effectiveLevel());
        border.apply();
    }

    public int seasonDay() {
        LocalDate start = state.seasonStartDate();
        if (start == null) return 1;
        long d = ChronoUnit.DAYS.between(start, LocalDate.now());
        return (int) Math.max(1, d + 1);
    }
}
