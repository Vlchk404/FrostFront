package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.concurrent.ThreadLocalRandom;

/**
 * Random front events: a blizzard rolls in for a few minutes and pushes the
 * effective frost level up by one (max 5). Announced with a title, sound and
 * snow burst. An event that was running when the server stopped resumes from
 * its persisted end time instead of being lost or duplicated.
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
        long leftMs = state.eventUntil() - System.currentTimeMillis();
        if (state.eventBoost() > 0 && leftMs > 0) {
            eventCountdown = (int) Math.ceil(leftMs / 1000.0);
        } else {
            if (state.eventBoost() != 0 || state.eventUntil() != 0) {
                state.clearEvent();
                state.save();
            }
            scheduleNext();
        }
    }

    private void scheduleNext() {
        long minMs = cfg.eventMinMinutes * 60_000L;
        long maxMs = cfg.eventMaxMinutes * 60_000L;
        long span = Math.max(1, maxMs - minMs);
        nextEventAt = System.currentTimeMillis() + minMs + ThreadLocalRandom.current().nextLong(span);
    }

    public void tick(int secondCounter) {
        if (!cfg.eventsEnabled) return;
        if (eventCountdown > 0) {
            if (--eventCountdown == 0) endEvent();
            return;
        }
        if (eventCountdown < 0 && System.currentTimeMillis() >= nextEventAt) {
            startEvent();
        }
    }

    private void startEvent() {
        int duration = cfg.eventDurationSeconds;
        state.applyEventBoost(1, duration * 1000L);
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
        eventCountdown = -1;
        scheduleNext();
    }

    public boolean active() {
        return eventCountdown > 0;
    }

    /** Seconds left of the current blizzard, 0 if none. */
    public int remainingSeconds() {
        return Math.max(0, eventCountdown);
    }
}
