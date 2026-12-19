package ru.vlchk404.frostfront;

import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.CreatureSpawnEvent;
import org.bukkit.event.entity.EntitySpawnEvent;

/**
 * Animals thin out as the frost front grows: every natural animal spawn is
 * kept with a probability that falls with the frost level and hits zero at
 * level 4 (no new animals in the severe frost). Bride/egg/spawner spawns are
 * left alone; only natural world spawns are thinned.
 */
public final class AnimalSpawns implements Listener {

    private final Config cfg;
    private final FrostFrontState state;
    private final Heaters heaters;

    public AnimalSpawns(Config cfg, FrostFrontState state, Heaters heaters) {
        this.cfg = cfg;
        this.state = state;
        this.heaters = heaters;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onSpawn(CreatureSpawnEvent e) {
        CreatureSpawnEvent.SpawnReason r = e.getSpawnReason();
        if (r != CreatureSpawnEvent.SpawnReason.NATURAL && r != CreatureSpawnEvent.SpawnReason.CHUNK_GEN) return;
        var cat = e.getEntityType().getSpawnCategory();
        if (cat != org.bukkit.entity.SpawnCategory.ANIMAL && cat != org.bukkit.entity.SpawnCategory.WATER_ANIMAL) return;
        int lvl = Math.max(0, Math.min(5, state.effectiveLevel()));
        double chance = cfg.animalSpawnChance[lvl];
        if (chance >= 1.0) return;
        if (chance <= 0.0 || Math.random() >= chance) {
            e.setCancelled(true);
        }
    }
}
