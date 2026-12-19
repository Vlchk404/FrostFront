package ru.vlchk404.frostfront;

import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;

/**
 * Immutable snapshot of the plugin settings, loaded from config.yml.
 */
public final class Config {

    public final double startWarmth;
    public final double coolingPerDegree;
    public final double warmHysteresis;
    public final double warmFire;
    public final double warmShelter;
    public final double warmOutdoor;
    public final int wetSeconds;
    public final double wetPenalty;
    public final double wetClothesFactor;
    public final double[] outsideDrain; // per frost level 0..5
    public final double lowTempDrainBoost;
    public final double clothingDrainReductionPerDegree;
    public final double clothingDrainReductionCap;
    public final double moveDrainStill;
    public final double moveDrainWalk;
    public final double moveDrainSprint;

    public final double chilly;
    public final double hypothermia;
    public final double frostbite;
    public final double dead;

    public final int hypoSlow;
    public final int hypoFatigue;
    public final int frostSlow;
    public final int frostFatigue;
    public final int frostDamageEvery;
    public final double frostDamage;
    public final double deadDamage;

    public final int roofScanHeight;
    public final int roofRadius;
    public final int wallScanRadius;
    public final int wallHeight;
    public final double roomBonus;
    public final int depthStep;
    public final int depthStartY;
    public final double depthMax;

    public final java.util.Map<String, double[]> heatSources; // material -> [heat, radius]

    public final java.util.Map<String, Double> hotFood; // material -> warmth

    public final boolean heldItemsEnabled;
    public final java.util.Map<String, Double> heldItems; // material -> warmth
    public final boolean nearbyHeldEnabled;
    public final double nearbyHeldRadius;
    public final double nearbyHeldFalloff;
    public final boolean nearbyHeldIncludeWarmer;
    public final double heatFalloff;
    public final double leatherHelmet;
    public final double leatherChest;
    public final double leatherLegs;
    public final double leatherBoots;

    public final int stormFromLevel;
    public final boolean snowParticles;
    public final double[] snowAccumulationChance; // index = frost level 0..5

    public final int handsFromLevel;
    public final int handsFatigueAmplifier;
    public final boolean handsOnlyWhenCold;

    public final boolean handWarmerEnabled;
    public final double handWarmerCapacity;
    public final double handWarmerDrain;
    public final double handWarmerRecharge;
    public final double handWarmerRechargeMinHeat;
    public final double handWarmerWarmth;

    public final boolean campfireEnabled;
    public final int campfireInitialFuel;
    public final int campfireTouchInterval;
    public final java.util.Map<String, Integer> campfireFuels;

    public final boolean breathEnabled;
    public final int breathInterval;
    public final double breathMinTemp;

    public final boolean freezeWaterEnabled;
    public final int freezeWaterFromLevel;
    public final int freezeWaterRadius;
    public final int freezeWaterAttempts;
    public final int freezeWaterInterval;

    public final boolean greenhouseEnabled;
    public final double growMinTemp;
    public final double glassBonus;
    public final double insulatedGlassBonus;
    public final java.util.Set<String> glassMaterials;
    public final java.util.Set<String> insulatedGlassMaterials;

    public final boolean auto;
    public final String seasonStart;
    public final java.util.List<int[]> schedule; // [day, level]

    public final boolean cutsceneEnabled;
    public final int cutsceneTicks;
    public final int firstLutoyTicks;

    public final boolean visibilityEnabled;
    public final int[] visibilityByLevel;

    // Admin gift package handed out once when a player first joins (elytra etc.).
    public final java.util.List<String> adminGift; // give kinds, see FrostCommand

    // Elytra: cheap to craft, cold and costly to fly with (needs gunpowder for rockets).
    public final boolean elytraEnabled;
    public final double elytraGlideDrainMult;

    // Animals thin out as the frost grows; none spawn at level 4+.
    public final double[] animalSpawnChance; // index = frost level 0..5

    // Furnace-family heaters: lit while fed, capped with a metal block, heats a room.
    public final boolean heatersEnabled;
    public final java.util.List<String> heaterCapBlocks;
    public final java.util.Map<String, Integer> heaterFuelTicks; // material/item -> burn ticks
    public final org.bukkit.configuration.file.FileConfiguration raw;

    // World border: starts small and grows by schedule (radius in blocks).
    public final boolean borderEnabled;
    public final int borderStartRadius;
    public final java.util.List<int[]> borderSchedule; // [day, radius]
    public final int borderGrowSeconds;

    public final boolean eventsEnabled;
    public final int eventMinMinutes;
    public final int eventMaxMinutes;
    public final int eventDurationSeconds;

    public final int hearthMinPlayers;
    public final double hearthRadius;
    public final int hearthCost;
    public final int hearthDropLevels;
    public final int hearthDurationMinutes;

    public final boolean charmEnabled;
    public final int charmMaxCharges;
    public final double charmRestore;

    public final boolean thawEnabled;
    public final int thawRadius;
    public final double thawBonus;
    public final int thawDurationMinutes;

    public Config(FileConfiguration c) {
        this.startWarmth = c.getDouble("warmth.start", 100.0);
        this.coolingPerDegree = c.getDouble("warmth.cooling-per-degree", 0.35);
        this.warmHysteresis = c.getDouble("warmth.warm-hysteresis", -2.0);
        this.warmFire = c.getDouble("warmth.warm-fire", 5.0);
        this.warmShelter = c.getDouble("warmth.warm-shelter", 2.0);
        this.warmOutdoor = c.getDouble("warmth.warm-outdoor", 0.8);
        this.wetSeconds = c.getInt("warmth.wet-seconds", 25);
        this.wetPenalty = c.getDouble("warmth.wet-penalty", -3.0);
        this.wetClothesFactor = c.getDouble("warmth.wet-clothes-factor", 0.5);
        this.outsideDrain = new double[6];
        double[] drainDefaults = {0.15, 0.5, 1.0, 1.8, 2.6, 3.6};
        for (int i = 0; i < 6; i++) {
            this.outsideDrain[i] = c.getDouble("warmth.outside-drain." + i, drainDefaults[i]);
        }
        this.lowTempDrainBoost = c.getDouble("warmth.low-temp-drain-boost", 0.05);
        this.clothingDrainReductionPerDegree = c.getDouble("warmth.clothing-drain-reduction-per-degree", 0.02);
        this.clothingDrainReductionCap = c.getDouble("warmth.clothing-drain-reduction-cap", 0.7);
        this.moveDrainStill = c.getDouble("warmth.movement-drain.still", 1.15);
        this.moveDrainWalk = c.getDouble("warmth.movement-drain.walk", 0.85);
        this.moveDrainSprint = c.getDouble("warmth.movement-drain.sprint", 0.65);

        this.chilly = c.getDouble("thresholds.chilly", 70.0);
        this.hypothermia = c.getDouble("thresholds.hypothermia", 40.0);
        this.frostbite = c.getDouble("thresholds.frostbite", 15.0);
        this.dead = c.getDouble("thresholds.dead", 0.0);

        this.hypoSlow = c.getInt("effects.hypothermia-slow", 0);
        this.hypoFatigue = c.getInt("effects.hypothermia-fatigue", 0);
        this.frostSlow = c.getInt("effects.frostbite-slow", 1);
        this.frostFatigue = c.getInt("effects.frostbite-fatigue", 1);
        this.frostDamageEvery = Math.max(20, c.getInt("effects.frostbite-damage-every-ticks", 100));
        this.frostDamage = c.getDouble("effects.frostbite-damage", 1.0);
        this.deadDamage = c.getDouble("effects.dead-damage", 2.0);

        this.roofScanHeight = Math.max(1, c.getInt("shelter.roof-scan-height", 16));
        this.roofRadius = Math.max(0, c.getInt("shelter.roof-radius", 1));
        this.wallScanRadius = Math.max(1, c.getInt("shelter.wall-scan-radius", 5));
        this.wallHeight = Math.max(1, c.getInt("shelter.wall-height", 2));
        this.roomBonus = c.getDouble("shelter.room-bonus", 3.0);
        this.depthStep = Math.max(1, c.getInt("shelter.depth-step", 10));
        this.depthStartY = c.getInt("shelter.depth-start-y", 50);
        this.depthMax = c.getDouble("shelter.depth-max", 5.0);

        this.heatSources = new java.util.HashMap<>();
        if (c.isConfigurationSection("heat-sources")) {
            for (String key : c.getConfigurationSection("heat-sources").getKeys(false)) {
                java.util.List<Double> v = c.getDoubleList("heat-sources." + key);
                if (v.size() >= 2) {
                    this.heatSources.put(key, new double[]{v.get(0), v.get(1)});
                }
            }
        }

        this.hotFood = new java.util.HashMap<>();
        if (c.isConfigurationSection("hot-food")) {
            for (String key : c.getConfigurationSection("hot-food").getKeys(false)) {
                this.hotFood.put(key, c.getDouble("hot-food." + key));
            }
        }

        this.heldItemsEnabled = c.getBoolean("held-items.enabled", true);
        this.heldItems = new java.util.HashMap<>();
        if (c.isConfigurationSection("held-items.items")) {
            for (String key : c.getConfigurationSection("held-items.items").getKeys(false)) {
                this.heldItems.put(key, c.getDouble("held-items.items." + key));
            }
        }
        this.nearbyHeldEnabled = c.getBoolean("nearby-held-items.enabled", true);
        this.nearbyHeldRadius = c.getDouble("nearby-held-items.radius", 3.0);
        this.nearbyHeldFalloff = c.getDouble("nearby-held-items.falloff", 0.2);
        this.nearbyHeldIncludeWarmer = c.getBoolean("nearby-held-items.include-hand-warmer", false);
        this.heatFalloff = c.getDouble("heat-sources.heat-falloff", 0.25);
        this.leatherHelmet = c.getDouble("leather.helmet", 1.0);
        this.leatherChest = c.getDouble("leather.chest", 2.0);
        this.leatherLegs = c.getDouble("leather.legs", 2.0);
        this.leatherBoots = c.getDouble("leather.boots", 1.0);

        this.stormFromLevel = c.getInt("weather.storm-from-level", 1);
        this.snowParticles = c.getBoolean("weather.snow-particles", true);
        this.snowAccumulationChance = new double[6];
        double[] defaults = {0.0, 0.05, 0.25, 0.5, 0.85, 1.0};
        for (int i = 0; i < 6; i++) {
            this.snowAccumulationChance[i] = c.getDouble("weather.snow-accumulation-chance." + i, defaults[i]);
        }

        this.greenhouseEnabled = c.getBoolean("greenhouse.enabled", true);
        this.growMinTemp = c.getDouble("greenhouse.grow-min-temp", 2.0);
        this.glassBonus = c.getDouble("greenhouse.glass-bonus", 10.0);
        this.insulatedGlassBonus = c.getDouble("greenhouse.insulated-glass-bonus", 14.0);
        this.glassMaterials = new java.util.HashSet<>(c.getStringList("greenhouse.glass-materials"));
        this.insulatedGlassMaterials = new java.util.HashSet<>(c.getStringList("greenhouse.insulated-glass-materials"));

        this.auto = c.getBoolean("front.auto", true);
        this.seasonStart = c.getString("front.season-start", "");
        this.schedule = new java.util.ArrayList<>();
        if (c.isList("front.schedule")) {
            for (var m : c.getMapList("front.schedule")) {
                Object d = m.get("day");
                Object l = m.get("level");
                if (d instanceof Number dn && l instanceof Number ln) {
                    this.schedule.add(new int[]{dn.intValue(), ln.intValue()});
                }
            }
        }
        this.schedule.sort(java.util.Comparator.comparingInt(a -> a[0]));

        this.handWarmerEnabled = c.getBoolean("hand-warmer.enabled", true);
        this.handWarmerCapacity = c.getDouble("hand-warmer.capacity", 100.0);
        this.handWarmerDrain = c.getDouble("hand-warmer.drain-per-second", 0.25);
        this.handWarmerRecharge = c.getDouble("hand-warmer.recharge-per-second", 3.0);
        this.handWarmerRechargeMinHeat = c.getDouble("hand-warmer.recharge-min-heat", 3.0);
        this.handWarmerWarmth = c.getDouble("hand-warmer.warmth", 2.0);

        this.campfireEnabled = c.getBoolean("campfire.enabled", true);
        this.campfireInitialFuel = c.getInt("campfire.initial-fuel-seconds", 600);
        this.campfireTouchInterval = Math.max(5, c.getInt("campfire.touch-interval-ticks", 40));
        this.campfireFuels = new java.util.HashMap<>();
        if (c.isConfigurationSection("campfire.fuels")) {
            for (String key : c.getConfigurationSection("campfire.fuels").getKeys(false)) {
                this.campfireFuels.put(key, c.getInt("campfire.fuels." + key, 120));
            }
        }

        this.breathEnabled = c.getBoolean("breath.enabled", true);
        this.breathInterval = Math.max(5, c.getInt("breath.particle-interval-ticks", 40));
        this.breathMinTemp = c.getDouble("breath.min-felt-temp", -5.0);

        this.freezeWaterEnabled = c.getBoolean("freeze-water.enabled", true);
        this.freezeWaterFromLevel = c.getInt("freeze-water.from-level", 4);
        this.freezeWaterRadius = Math.max(2, c.getInt("freeze-water.radius", 8));
        this.freezeWaterAttempts = Math.max(1, c.getInt("freeze-water.attempts-per-player", 8));
        this.freezeWaterInterval = Math.max(20, c.getInt("freeze-water.interval-ticks", 100));

        this.handsFromLevel = c.getInt("hands.mining-fatigue-from-level", 3);
        this.handsFatigueAmplifier = Math.max(0, c.getInt("hands.mining-fatigue-amplifier", 0));
        this.handsOnlyWhenCold = c.getBoolean("hands.only-when-cold", true);

        this.cutsceneEnabled = c.getBoolean("cutscene.enabled", true);
        this.cutsceneTicks = Math.max(20, c.getInt("cutscene.duration-ticks", 140));
        this.firstLutoyTicks = Math.max(20, c.getInt("cutscene.first-lutoy-ticks", 220));

        this.eventsEnabled = c.getBoolean("events.enabled", true);
        this.eventMinMinutes = Math.max(1, c.getInt("events.min-minutes", 40));
        this.eventMaxMinutes = Math.max(this.eventMinMinutes, c.getInt("events.max-minutes", 100));
        this.eventDurationSeconds = Math.max(20, c.getInt("events.duration-seconds", 300));

        this.hearthMinPlayers = Math.max(2, c.getInt("great-hearth.min-players", 3));
        this.hearthRadius = Math.max(2, c.getDouble("great-hearth.radius", 8.0));
        this.hearthCost = Math.max(1, c.getInt("great-hearth.cost", 4));
        this.hearthDropLevels = Math.max(1, c.getInt("great-hearth.drop-levels", 2));
        this.hearthDurationMinutes = Math.max(1, c.getInt("great-hearth.duration-minutes", 120));

        this.charmEnabled = c.getBoolean("hearth-charm.enabled", true);
        this.charmMaxCharges = Math.max(1, c.getInt("hearth-charm.max-charges", 3));
        this.charmRestore = c.getDouble("hearth-charm.restore", 25.0);

        this.thawEnabled = c.getBoolean("thaw-scroll.enabled", true);
        this.thawRadius = Math.max(2, c.getInt("thaw-scroll.radius", 12));
        this.thawBonus = c.getDouble("thaw-scroll.bonus", 10.0);
        this.thawDurationMinutes = Math.max(1, c.getInt("thaw-scroll.duration-minutes", 15));

        this.visibilityEnabled = c.getBoolean("visibility.enabled", false);
        this.visibilityByLevel = new int[6];
        for (int i = 0; i < 6; i++) {
            this.visibilityByLevel[i] = c.getInt("visibility.by-level." + i, 10);
        }

        this.adminGift = new java.util.ArrayList<>(c.getStringList("admin-gift"));
        this.elytraEnabled = c.getBoolean("elytra.enabled", true);
        this.elytraGlideDrainMult = Math.max(1.0, c.getDouble("elytra.glide-drain-mult", 2.0));

        this.animalSpawnChance = new double[6];
        double[] animalDefaults = {1.0, 0.7, 0.4, 0.15, 0.0, 0.0};
        for (int i = 0; i < 6; i++) {
            this.animalSpawnChance[i] = Math.max(0, Math.min(1, c.getDouble("animals.spawn-chance." + i, animalDefaults[i])));
        }

        this.heatersEnabled = c.getBoolean("heaters.enabled", true);
        this.heaterCapBlocks = new java.util.ArrayList<>(c.getStringList("heaters.cap-blocks"));
        this.heaterFuelTicks = new java.util.HashMap<>();
        this.raw = c;
        if (c.isConfigurationSection("heaters.fuels")) {
            for (String key : c.getConfigurationSection("heaters.fuels").getKeys(false)) {
                this.heaterFuelTicks.put(key, c.getInt("heaters.fuels." + key, 1600));
            }
        }

        this.borderEnabled = c.getBoolean("border.enabled", true);
        this.borderStartRadius = Math.max(64, c.getInt("border.start-radius", 1000));
        this.borderSchedule = new java.util.ArrayList<>();
        if (c.isList("border.schedule")) {
            for (var m : c.getMapList("border.schedule")) {
                Object d = m.get("day");
                Object r = m.get("radius");
                if (d instanceof Number dn && r instanceof Number rn) {
                    this.borderSchedule.add(new int[]{dn.intValue(), rn.intValue()});
                }
            }
        }
        this.borderSchedule.sort(java.util.Comparator.comparingInt(a -> a[0]));
        this.borderGrowSeconds = Math.max(0, c.getInt("border.grow-seconds", 30));
    }
}
