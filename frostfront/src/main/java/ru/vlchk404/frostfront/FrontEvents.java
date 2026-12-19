package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitRunnable;

/**
 * Random front events: a blizzard rolls in for a few minutes and pushes the
 * effective frost level up by one (max 5). Announced with the cutscene-style
 * title and sound.
 */
public final class FrontEvents {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private final Cutscene cutscene;
    private final Visibility visibility;

    private long nextEventAt;
    private int eventCountdown = -1; // seconds left of the current event

    public FrontEvents(JavaPlugin plugin, Config cfg, FrostFrontState state, Cutscene cutscene, Visibility visibility) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
        this.cutscene = cutscene;
        this.visibility = visibility;
        scheduleNext();
    }

    private void scheduleNext() {
        long minMs = cfg.eventMinMinutes * 60_000L;
        long maxMs = cfg.eventMaxMinutes * 60_000L;
        nextEventAt = System.currentTimeMillis() + minMs
                + (long) (Math.random() * Math.max(1, maxMs - minMs));
    }

    public void tick(int secondCounter) {
        if (!cfg.eventsEnabled) return;
        long now = System.currentTimeMillis();
        if (eventCountdown > 0) {
            eventCountdown--;
            if (eventCountdown == 0) {
                endEvent();
            }
            return;
        }
        if (now >= nextEventAt) {
            startEvent();
        }
    }

    private void startEvent() {
        int duration = cfg.eventDurationSeconds;
        int boost = 1;
        state.applyEventBoost(boost, duration * 1000L);
        state.save();
        eventCountdown = duration;
        FrostLevel nl = FrostLevel.of(state.effectiveLevel());
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendTitle(nl.color + "§l" + nl.title + " §7· §cбуран",
                    "§7Метель усиливается. Держись ближе к огню.", 10, 60, 20);
            p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 0.6f);
            p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 0.5f);
            p.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 60, 1.5, 1.0, 1.5, 0.05);
        }
        visibility.apply(state.effectiveLevel());
        plugin.getLogger().info("Front event: blizzard for " + duration + "s, level -> " + state.effectiveLevel());
    }

    private void endEvent() {
        state.applyEventBoost(0, 0);
        state.save();
        visibility.apply(state.effectiveLevel());
        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendMessage("§7Буран стих. Мороз вернулся к обычному уровню.");
        }
        scheduleNext();
    }

    public boolean active() {
        return eventCountdown > 0;
    }
}
