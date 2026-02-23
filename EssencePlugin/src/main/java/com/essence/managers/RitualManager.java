package com.essence.managers;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import com.essence.utils.ItemFactory;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public class RitualManager {

    private final EssencePlugin plugin;
    private final Map<UUID, RitualData> activeRituals = new HashMap<>();

    public RitualManager(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    public boolean isRitualsEnabled() {
        return plugin.getConfig().getBoolean("rituals-enabled", false);
    }

    public void setRitualsEnabled(boolean enabled) {
        plugin.getConfig().set("rituals-enabled", enabled);
        plugin.saveConfig();
    }

    public boolean hasActiveRitual(Player player) {
        return activeRituals.containsKey(player.getUniqueId());
    }

    public void startRitual(Player player, EssenceType type, Location tableLocation) {
        if (activeRituals.containsKey(player.getUniqueId())) return;

        String dim = tableLocation.getWorld().getName();
        int x = tableLocation.getBlockX();
        int y = tableLocation.getBlockY();
        int z = tableLocation.getBlockZ();

        String bossBarTitle = "§6Ritual: §e" + type.getDisplayName() + " §7at §b" + x + " " + y + " " + z + " §7[" + dim + "]";

        BossBar bossBar = BossBar.bossBar(
            Component.text(bossBarTitle),
            1.0f,
            BossBar.Color.YELLOW,
            BossBar.Overlay.PROGRESS
        );

        // Show to all players
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            p.showBossBar(bossBar);
        }

        RitualData data = new RitualData(type, tableLocation, bossBar, 15 * 60); // 15 minutes in seconds
        activeRituals.put(player.getUniqueId(), data);

        plugin.getServer().broadcastMessage("§6§lRITUAL §r§eA ritual for " + type.getDisplayName() + " §ehas begun at §b" + x + ", " + y + ", " + z + " §7[" + dim + "]");

        startTimer(player, data);
    }

    private void startTimer(Player player, RitualData data) {
        data.task = new BukkitRunnable() {
            @Override
            public void run() {
                // Check if player is within 20 blocks or online
                Player p = plugin.getServer().getPlayer(player.getUniqueId());

                if (p == null || !p.isOnline()) {
                    // Pause - turn red
                    pauseRitual(data);
                    return;
                }

                double dist = p.getLocation().distanceSquared(data.tableLocation);
                if (dist > 20 * 20) {
                    pauseRitual(data);
                    return;
                }

                // Resume if was paused
                if (data.paused) {
                    resumeRitual(data);
                }

                data.secondsRemaining--;
                float progress = (float) data.secondsRemaining / (15 * 60);
                data.bossBar.progress(Math.max(0, progress));

                int mins = data.secondsRemaining / 60;
                int secs = data.secondsRemaining % 60;
                String timeStr = String.format("%02d:%02d", mins, secs);
                String dim = data.tableLocation.getWorld().getName();
                int x = data.tableLocation.getBlockX();
                int y = data.tableLocation.getBlockY();
                int z = data.tableLocation.getBlockZ();

                data.bossBar.name(Component.text(
                    "§6Ritual: §e" + data.type.getDisplayName() + " §7at §b" + x + " " + y + " " + z + " §7[" + dim + "] §f" + timeStr
                ));

                if (data.secondsRemaining <= 0) {
                    completeRitual(p, data);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void pauseRitual(RitualData data) {
        if (!data.paused) {
            data.paused = true;
            data.bossBar.color(BossBar.Color.RED);
        }
    }

    private void resumeRitual(RitualData data) {
        data.paused = false;
        data.bossBar.color(BossBar.Color.YELLOW);
    }

    private void completeRitual(Player player, RitualData data) {
        // Spawn essence item at table
        data.tableLocation.getWorld().dropItemNaturally(data.tableLocation, ItemFactory.createEssence(data.type));

        // Remove boss bar
        for (Player p : plugin.getServer().getOnlinePlayers()) {
            p.hideBossBar(data.bossBar);
        }
        activeRituals.remove(player.getUniqueId());

        plugin.getServer().broadcastMessage("§6§lRITUAL COMPLETE §r§eThe " + data.type.getDisplayName() + " §ehas manifested!");
        player.sendMessage("§a§lThe Essence has appeared at the ritual table!");
    }

    public void cancelRitual(Player player) {
        RitualData data = activeRituals.remove(player.getUniqueId());
        if (data != null) {
            if (data.task != null) data.task.cancel();
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                p.hideBossBar(data.bossBar);
            }
        }
    }

    public void cancelAll() {
        for (RitualData data : activeRituals.values()) {
            if (data.task != null) data.task.cancel();
            for (Player p : plugin.getServer().getOnlinePlayers()) {
                p.hideBossBar(data.bossBar);
            }
        }
        activeRituals.clear();
    }

    // Called every second by the timer; paused rituals don't decrement
    public boolean isRitualPaused(Player player) {
        RitualData data = activeRituals.get(player.getUniqueId());
        return data != null && data.paused;
    }

    private static class RitualData {
        EssenceType type;
        Location tableLocation;
        BossBar bossBar;
        int secondsRemaining;
        boolean paused = false;
        BukkitTask task;

        RitualData(EssenceType type, Location loc, BossBar bar, int seconds) {
            this.type = type;
            this.tableLocation = loc;
            this.bossBar = bar;
            this.secondsRemaining = seconds;
        }
    }
}
