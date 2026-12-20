package ru.vlchk404.frostfront;

import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

/**
 * Right-click tools: thermometer (current temperature and felt temperature)
 * and barometer (when the front will change next).
 */
public final class Tools implements Listener {

    private final FrostFrontPlugin plugin;
    private final Config cfg;
    private final Items items;
    private final WarmthService warmth;

    public Tools(FrostFrontPlugin plugin, Config cfg, Items items, WarmthService warmth) {
        this.plugin = plugin;
        this.cfg = cfg;
        this.items = items;
        this.warmth = warmth;
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onUse(PlayerInteractEvent e) {
        if (e.getAction() != Action.RIGHT_CLICK_AIR && e.getAction() != Action.RIGHT_CLICK_BLOCK) return;
        if (e.getHand() != EquipmentSlot.HAND) return;
        ItemStack it = e.getItem();
        if (it == null || it.getType().isAir()) return;
        Player p = e.getPlayer();

        if (items.isItem(it, "thermometer")) {
            e.setCancelled(true);
            var st = warmth.stateOf(p);
            FrostLevel l = FrostLevel.of(plugin.state().effectiveLevel());
            p.sendMessage("§bТермометр: §fвоздух " + signed(st.lastAir)
                    + "° §7| ощущ. " + signed(st.lastEff) + "°"
                    + " §7| одежда +" + Math.round(st.lastClothes) + "°");
            p.sendMessage("§7Фронт: " + l.color + l.title + "§7, тепло тела: " + Math.round(st.warmth)
                    + (st.sheltered ? " §7(в укрытии)" : " §7(на открытом воздухе)"));
            if (plugin.frontEvents().active()) {
                p.sendMessage("§cБуран: ещё " + plugin.frontEvents().remainingSeconds() + " с.");
            }
            p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 0.5f, 1.2f);
            return;
        }
        if (items.isItem(it, "barometer")) {
            e.setCancelled(true);
            int day = plugin.seasonDay();
            int lvl = plugin.state().level();
            int nextDay = -1;
            int nextLvl = lvl;
            if (cfg.schedule != null) {
                for (int[] e2 : cfg.schedule) {
                    if (e2[0] > day) { nextDay = e2[0]; nextLvl = e2[1]; break; }
                }
            }
            if (nextDay < 0) {
                p.sendMessage("§bБарометр: §7дальше по расписанию фронт не меняется.");
            } else {
                int days = nextDay - day;
                FrostLevel nl = FrostLevel.of(nextLvl);
                p.sendMessage("§bБарометр: §7смена фронта через §f" + days + " дн."
                        + " §7(день " + nextDay + "): " + nl.color + nl.title
                        + "§7, " + (nextLvl > lvl ? "холод станет сильнее" : nextLvl < lvl ? "потеплеет" : "без изменений"));
            }
            p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BELL, 0.5f, 0.8f);
        }
    }

    private String signed(double v) {
        int n = (int) Math.round(v);
        return (n > 0 ? "+" : "") + n;
    }
}
