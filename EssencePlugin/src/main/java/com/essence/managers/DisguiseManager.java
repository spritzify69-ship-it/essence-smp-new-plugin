package com.essence.managers;

import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public class DisguiseManager implements Listener {

    private final com.essence.EssencePlugin plugin;
    private final Map<UUID, Entity> fakeEntities = new HashMap<>();
    private final Map<UUID, BukkitRunnable> followTasks = new HashMap<>();

    public DisguiseManager(com.essence.EssencePlugin plugin) {
        this.plugin = plugin;
        plugin.getServer().getPluginManager().registerEvents(this, plugin);
        plugin.getLogger().info("Disguise system enabled - Skinwalker transformations active!");
    }

    public void applyDisguise(Player player, SkinwalkerManager.MobForm form) {
        // If LibsDisguises is present, use it via console command (no compile-time dependency)
        if (plugin.getServer().getPluginManager().getPlugin("LibsDisguises") != null) {
            String mob = switch (form) {
                case ENDERMAN -> "enderman";
                case IRON_GOLEM -> "irongolem";
                case CREEPER -> "creeper";
                case BLAZE -> "blaze";
                case SPIDER -> "spider";
                default -> "player";
            };
            String cmd = "disguise " + player.getName() + " " + mob;
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), cmd);
            player.sendMessage("§6You are now disguised as: " + form.getDisplayName() + " (LibsDisguises)");
            return;
        }

        // Fallback: make player invisible and hide the real player from all other players,
        // then spawn a fake mob entity that other players will see.
        player.addPotionEffect(new PotionEffect(PotionEffectType.INVISIBILITY, Integer.MAX_VALUE, 0, false, false));
        player.setSleepingIgnored(true);

        // Hide the real player from everyone else so they only see the fake mob
        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            if (viewer.equals(player)) continue;
            viewer.hidePlayer(plugin, player);
        }

        // Spawn fake mob entity
        Entity fakeEntity = spawnFakeMob(player, form);
        fakeEntities.put(player.getUniqueId(), fakeEntity);

        // Start following task
        BukkitRunnable followTask = new BukkitRunnable() {
            public void run() {
                if (!player.isOnline() || fakeEntity.isDead()) {
                    cancel();
                    return;
                }
                fakeEntity.teleport(player.getLocation());
            }
        };
        followTask.runTaskTimer(plugin, 0L, 1L);
        followTasks.put(player.getUniqueId(), followTask);

        player.sendMessage("§6You are now disguised as: " + form.getDisplayName());
    }

    private Entity spawnFakeMob(Player player, SkinwalkerManager.MobForm form) {
        Entity fakeEntity = null;
        
        switch (form) {
            case ENDERMAN -> fakeEntity = player.getWorld().spawn(player.getLocation(), Enderman.class, e -> {
                ((LivingEntity) e).setRemoveWhenFarAway(false);
                ((LivingEntity) e).setCustomName("§5" + player.getName());
                ((LivingEntity) e).setCustomNameVisible(true);
                ((LivingEntity) e).setInvulnerable(true);
            });
            case IRON_GOLEM -> fakeEntity = player.getWorld().spawn(player.getLocation(), IronGolem.class, e -> {
                ((LivingEntity) e).setRemoveWhenFarAway(false);
                ((LivingEntity) e).setCustomName("§7" + player.getName());
                ((LivingEntity) e).setCustomNameVisible(true);
                ((LivingEntity) e).setInvulnerable(true);
            });
            case CREEPER -> fakeEntity = player.getWorld().spawn(player.getLocation(), Creeper.class, e -> {
                ((LivingEntity) e).setRemoveWhenFarAway(false);
                ((LivingEntity) e).setCustomName("§2" + player.getName());
                ((LivingEntity) e).setCustomNameVisible(true);
                ((LivingEntity) e).setInvulnerable(true);
            });
            case BLAZE -> fakeEntity = player.getWorld().spawn(player.getLocation(), Blaze.class, e -> {
                ((LivingEntity) e).setRemoveWhenFarAway(false);
                ((LivingEntity) e).setCustomName("§6" + player.getName());
                ((LivingEntity) e).setCustomNameVisible(true);
                ((LivingEntity) e).setInvulnerable(true);
            });
            case SPIDER -> fakeEntity = player.getWorld().spawn(player.getLocation(), Spider.class, e -> {
                ((LivingEntity) e).setRemoveWhenFarAway(false);
                ((LivingEntity) e).setCustomName("§8" + player.getName());
                ((LivingEntity) e).setCustomNameVisible(true);
                ((LivingEntity) e).setInvulnerable(true);
            });
        }

        if (fakeEntity != null) {
            // Make it not have AI so it doesn't move on its own
            if (fakeEntity instanceof LivingEntity living) {
                living.setAI(false);
                living.setCollidable(true);
            }
        }

        return fakeEntity;
    }

    public void removeDisguise(Player player) {
        // If LibsDisguises is present, use undisguise command
        if (plugin.getServer().getPluginManager().getPlugin("LibsDisguises") != null) {
            String cmd = "undisguise " + player.getName();
            plugin.getServer().dispatchCommand(plugin.getServer().getConsoleSender(), cmd);
            player.sendMessage("§6Your disguise has ended. (LibsDisguises)");
            return;
        }

        // Remove invisibility
        player.removePotionEffect(PotionEffectType.INVISIBILITY);

        // Show player to others again
        for (Player viewer : plugin.getServer().getOnlinePlayers()) {
            if (viewer.equals(player)) continue;
            viewer.showPlayer(plugin, player);
        }

        // Remove and kill fake entity
        Entity fake = fakeEntities.remove(player.getUniqueId());
        if (fake != null && !fake.isDead()) {
            fake.remove();
        }

        // Cancel follow task
        BukkitRunnable task = followTasks.remove(player.getUniqueId());
        if (task != null) {
            task.cancel();
        }

        player.sendMessage("§6Your disguise has ended.");
    }

    @EventHandler
    public void onDisguiseMobDamage(EntityDamageByEntityEvent event) {
        // Find if this entity is a disguise mob
        for (Map.Entry<UUID, Entity> entry : fakeEntities.entrySet()) {
            if (entry.getValue() == event.getEntity()) {
                Player player = plugin.getServer().getPlayer(entry.getKey());
                if (player != null && player.isOnline()) {
                    // Cancel damage to the mob
                    event.setCancelled(true);
                    // If hit by player, damage the player instead
                    if (event.getDamager() instanceof Player attacker) {
                        player.damage(event.getDamage(), attacker);
                        attacker.sendMessage("§c§lHit landed BUT the mob is invulnerable!");
                    }
                }
                return;
            }
        }
    }
}

