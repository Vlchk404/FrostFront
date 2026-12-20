package ru.vlchk404.frostfront;

import org.bukkit.Bukkit;
import org.bukkit.Color;
import org.bukkit.Location;
import org.bukkit.Sound;
import org.bukkit.entity.Display;
import org.bukkit.entity.Player;
import org.bukkit.entity.TextDisplay;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.Transformation;
import org.joml.AxisAngle4f;
import org.joml.Vector3f;

/**
 * The front cutscene: title, sound, sound layers, snow swirl and the big
 * "thermometer" — a scaled TextDisplay column whose mercury block drops (or
 * rises) while the reading slides from the old temperature to the new one.
 *
 * The TextDisplay is client-side only per player: one shared display entity is
 * spawned in the world where the player looks and moved per player, or, when
 * the player has no world, skipped. Ten lines of block characters make the
 * column: high-lived mercury chars light up up to the current level.
 */
public final class Cutscene implements Listener {

    private final JavaPlugin plugin;
    private final Config cfg;
    private final FrostFrontState state;
    private org.bukkit.scheduler.BukkitTask animTask = null;
    private org.bukkit.boss.BossBar bar;
    private final java.util.Map<java.util.UUID, TextDisplay> displays = new java.util.HashMap<>();

    public Cutscene(JavaPlugin plugin, Config cfg, FrostFrontState state) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.state = state;
    }

    private String tempStr(FrostLevel l, long time) {
        int t = (int) Math.round(l.tempAt(time));
        return (t >= 0 ? "+" : "") + t + "°C";
    }

    public void play(int newLevel, int oldLevel, boolean auto) {
        if (!cfg.cutsceneEnabled) return;
        if (newLevel == oldLevel) return;
        FrostLevel nl = FrostLevel.of(newLevel);
        FrostLevel ol = FrostLevel.of(oldLevel);
        boolean firstLutoy = newLevel == 5 && !state.seenLutoy();
        int duration = firstLutoy ? cfg.firstLutoyTicks : cfg.cutsceneTicks;

        long time = 6000;
        try {
            var w = Bukkit.getWorlds().get(0);
            if (w != null) time = w.getTime();
        } catch (Throwable ignored) {
        }
        double fromT = ol.tempAt(time);
        double toT = nl.tempAt(time);
        final double[] fromTo = {fromT, toT};
        final String[] labels = {tempStr(ol, time), tempStr(nl, time)};

        if (bar != null) bar.removeAll();
        bar = Bukkit.createBossBar(nl.color + "§l" + Roman.of(newLevel) + " §r§f" + labels[0] + "  §8→  " + nl.color + labels[1],
                barColor(nl), org.bukkit.boss.BarStyle.SEGMENTED_10);
        bar.setProgress(1.0);
        for (Player p : Bukkit.getOnlinePlayers()) bar.addPlayer(p);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.sendTitle(nl.color + "§l" + Roman.of(newLevel),
                    (newLevel > oldLevel ? "§7Фронт усиливается. Укройтесь и разожгите огонь"
                            : "§7Стало теплее. Оттепель."), 10, 60, 20);
            p.playSound(p.getLocation(), Sound.ENTITY_BREEZE_WIND_BURST, 1.0f, 0.7f);
            p.playSound(p.getLocation(), Sound.BLOCK_ICE_BREAK, 1.0f, 1.0f);
        }

        if (animTask != null) { animTask.cancel(); animTask = null; }
        final int dur = duration;
        animTask = Bukkit.getScheduler().runTaskTimer(plugin, new Runnable() {
            int t = 0;

            @Override
            public void run() {
                if (t >= dur) {
                    cleanup();
                    return;
                }
                double k = Math.min(1.0, (double) t / Math.max(1, dur * 0.6)); // column slides in first 60%
                double nowT = fromTo[0] + (fromTo[1] - fromTo[0]) * k;
                int pct = (int) Math.round(Math.max(0.0, Math.min(1.0, (nowT + 45.0) / 60.0)) * 100.0); // -45..+15 -> 0..100
                String text = thermometer(nowT, pct, newLevel);
                if (bar != null) {
                    bar.setProgress(Math.max(0.01, Math.min(1.0, pct / 100.0)));
                    bar.setTitle("§f" + (nowT >= 0 ? "+" : "") + Math.round(nowT) + "°C  §8— " + Roman.of(newLevel));
                }
                for (Player p : Bukkit.getOnlinePlayers()) {
                    showThermometer(p, text);
                }
                t++;
            }
        }, 0L, 2L);

        if (firstLutoy) {
            state.markLutoy();
            state.save();
            new org.bukkit.scheduler.BukkitRunnable() {
                int n = 0;

                @Override
                public void run() {
                    if (n++ >= 4) {
                        cancel();
                        return;
                    }
                    for (Player p : Bukkit.getOnlinePlayers()) {
                        p.playSound(p.getLocation(), Sound.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f, 0.4f);
                        p.spawnParticle(org.bukkit.Particle.SNOWFLAKE, p.getLocation().add(0, 1, 0), 40, 1.5, 1.0, 1.5);
                    }
                }
            }.runTaskTimer(plugin, 0L, 20L);
        }
    }

    /** 10-cell thermometer: filled cells up to pct, the rest empty. */
    private String thermometer(double nowT, int pct, int level) {
        int cells = 10;
        int filled = (int) Math.round(pct / 100.0 * cells);
        StringBuilder bar = new StringBuilder();
        for (int i = 0; i < cells; i++) {
            bar.append(i < filled ? "█" : "░");
        }
        String sign = nowT >= 0 ? "+" : "";
        return "§f" + sign + Math.round(nowT) + "°C  §8[" + bar + "§8] §7— " + Roman.of(level);
    }

    /** Spawns (once per run) or moves the thermometer TextDisplay above the player's view.
     *  The display is shown only to its owner, so several players never see each other's copy. */
    private void showThermometer(Player p, String text) {
        TextDisplay d = displays.get(p.getUniqueId());
        Location loc = p.getEyeLocation().add(p.getLocation().getDirection().normalize().multiply(2.5));
        if (d == null || !d.isValid()) {
            d = p.getWorld().spawn(loc, TextDisplay.class, td -> {
                td.setBillboard(Display.Billboard.CENTER);
                td.setDefaultBackground(true);
                td.setShadowed(true);
                td.setSeeThrough(false);
                td.setViewRange(1.0f);
                td.setVisibleByDefault(false);
                td.setTransformation(new Transformation(new Vector3f(0, 0, 0), new AxisAngle4f(),
                        new Vector3f(2.6f, 2.6f, 2.6f), new AxisAngle4f()));
            });
            displays.put(p.getUniqueId(), d);
            p.showEntity(plugin, d);
        } else {
            d.teleport(loc);
        }
        d.text(net.kyori.adventure.text.Component.text(text));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) {
        TextDisplay d = displays.remove(e.getPlayer().getUniqueId());
        if (d != null && d.isValid()) d.remove();
    }

    /** Ends the running animation and removes every display and the boss bar. */
    public void cleanup() {
        if (animTask != null) { animTask.cancel(); animTask = null; }
        if (bar != null) { bar.setVisible(false); bar.removeAll(); bar = null; }
        for (TextDisplay d : displays.values()) {
            if (d != null && d.isValid()) d.remove();
        }
        displays.clear();
    }

    private static org.bukkit.boss.BarColor barColor(FrostLevel l) {
        return switch (l.level) {
            case 0 -> org.bukkit.boss.BarColor.GREEN;
            case 1 -> org.bukkit.boss.BarColor.WHITE;
            case 2 -> org.bukkit.boss.BarColor.BLUE;
            case 3 -> org.bukkit.boss.BarColor.YELLOW;
            case 4 -> org.bukkit.boss.BarColor.PURPLE;
            default -> org.bukkit.boss.BarColor.RED;
        };
    }

    private static final class Roman {
        static String of(int n) {
            return switch (n) {
                case 0 -> "0 · ОТТЕПЕЛЬ";
                case 1 -> "I · ИНЕЙ";
                case 2 -> "II · ЗАМОРОЗКИ";
                case 3 -> "III · МЕТЕЛЬ";
                case 4 -> "IV · СТУЖА";
                default -> "V · ЛЮТЫЙ МОРОЗ";
            };
        }
    }
}
