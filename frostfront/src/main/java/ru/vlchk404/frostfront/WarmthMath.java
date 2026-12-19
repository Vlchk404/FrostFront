package ru.vlchk404.frostfront;

/**
 * Pure warmth dynamics, kept separate from Bukkit so it can be unit-tested.
 * Called once per second per player; {@link WarmthService} supplies the inputs.
 */
public final class WarmthMath {

    private WarmthMath() {
    }

    /**
     * Next body-warmth value (0..100) for one tick.
     *
     * @param warmth       current warmth
     * @param level        effective frost level 0..5
     * @param eff          felt temperature
     * @param clothes      clothing warmth (already wet-adjusted)
     * @param heatBlocks   nearby block heat
     * @param sheltered    inside a roofed, walled room
     * @param depth        underground depth bonus
     * @param fullFlame    wearing the full tier-3 (flame) set
     * @param sprinting    player is sprinting
     * @param walking      player moved faster than 0.5 blocks/s (and not sprinting)
     * @param gliding      player is gliding with an elytra
     */
    public static double nextWarmth(Config cfg, double warmth, int level, double eff, double clothes,
                                    double heatBlocks, boolean sheltered, double depth,
                                    boolean fullFlame, boolean sprinting, boolean walking, boolean gliding) {
        int lvl = Math.max(0, Math.min(5, level));
        if (heatBlocks >= 3.0) {
            // next to a fire: always warms up
            return Math.min(100.0, warmth + cfg.warmFire);
        }
        if (sheltered) {
            if (eff >= cfg.warmHysteresis) {
                return Math.min(100.0, warmth + cfg.warmShelter);
            }
            double below = cfg.warmHysteresis - eff;
            double rate = cfg.coolingPerDegree * 0.5;
            if (depth > 0) rate *= 0.7;
            return Math.max(0.0, warmth - below * rate);
        }
        // outdoors: always losing warmth at this frost level, faster when colder
        boolean protectedSet = fullFlame && lvl >= 4;
        if (!protectedSet) {
            double drain = cfg.outsideDrain[lvl];
            if (eff < -10) drain *= 1.0 + (-10 - eff) * cfg.lowTempDrainBoost;
            // clothes slow the loss: 2% per degree, capped
            double red = Math.min(cfg.clothingDrainReductionCap, clothes * cfg.clothingDrainReductionPerDegree);
            drain *= (1.0 - red);
            // movement: running slows the chill, standing still speeds it up
            if (sprinting) drain *= cfg.moveDrainSprint;
            else if (walking) drain *= cfg.moveDrainWalk;
            else drain *= cfg.moveDrainStill;
            // elytra: the faster you fly, the faster you freeze
            if (gliding) drain *= cfg.elytraGlideDrainMult;
            return Math.max(0.0, warmth - drain);
        }
        if (eff >= cfg.warmHysteresis) {
            return Math.min(100.0, warmth + cfg.warmOutdoor);
        }
        // underground still softens the bite
        return depth > 0 ? Math.min(100.0, warmth + 0.3) : warmth;
    }
}
