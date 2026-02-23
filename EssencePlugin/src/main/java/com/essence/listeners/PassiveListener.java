package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import org.bukkit.Material;
import org.bukkit.block.Biome;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

import java.util.*;

public class PassiveListener implements Listener {

    private final EssencePlugin plugin;
    private BukkitRunnable passiveTick;

    // Track double jump state for Dragon
    private final Map<UUID, Integer> dragonJumps = new HashMap<>();

    public PassiveListener(EssencePlugin plugin) {
        this.plugin = plugin;
        startPassiveTick();
    }

    private void startPassiveTick() {
        passiveTick = new BukkitRunnable() {
            @Override
            public void run() {
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    EssenceType type = plugin.getEssenceManager().getEssence(player);
                    if (type == null) continue;
                    applyPassives(player, type);
                }
            }
        };
        passiveTick.runTaskTimer(plugin, 20L, 20L); // Every second
    }

    private void applyPassives(Player player, EssenceType type) {
        switch (type) {
            case VAMPIRE -> {
                // Permanent Regen I
                applyEffect(player, PotionEffectType.REGENERATION, 0);
            }
            case WEREWOLF -> {
                // Pack Leader - Strength I + Resistance I near 2+ trusted
                if (plugin.getTrustManager().getTrustedNearby(player, 20) >= 2) {
                    applyEffect(player, PotionEffectType.STRENGTH, 0);
                    applyEffect(player, PotionEffectType.RESISTANCE, 0);
                }
                // Scent Tracker - Speed II
                applyEffect(player, PotionEffectType.SPEED, 1);
                // Berserk handled in CombatListener
            }
            case REAPER -> {
                // Death Guard - Resistance I
                applyEffect(player, PotionEffectType.RESISTANCE, 0);
                // Night Stalker
                applyEffect(player, PotionEffectType.NIGHT_VISION, 0);
            }
            case PHOENIX -> {
                // Regen Burst after ability - handled in AbilityListener
                // Fall damage - in CombatListener
            }
            case DRAGON -> {
                // Strength I
                applyEffect(player, PotionEffectType.STRENGTH, 0);
            }
            case SKINWALKER -> {
                // Thick Hide while transformed
                // Handled in SkinwalkerListener
            }
            case BANSHEE -> {
                // Spectral Phase - Speed I
                applyEffect(player, PotionEffectType.SPEED, 0);
                // Vibration Sense - handled by sneak
                if (player.isSneaking()) applyVibrationSense(player);
            }
            case KRAKEN -> {
                // Tidal Strength - in water/rain
                if (player.isInWater() || player.getWorld().hasStorm()) {
                    applyEffect(player, PotionEffectType.STRENGTH, 1);
                    applyEffect(player, PotionEffectType.RESISTANCE, 0);
                }
                // Depth Armor - in water
                if (player.isInWater()) {
                    applyEffect(player, PotionEffectType.RESISTANCE, 0);
                }
            }
            case YETI -> {
                // Frozen Plate - Resistance I
                applyEffect(player, PotionEffectType.RESISTANCE, 0);
                // Frost Hearts - +2 hearts in cold biomes
                Biome biome = player.getLocation().getBlock().getBiome();
                if (isColdBiome(biome)) {
                    plugin.getEssenceManager().setMaxHealth(player, 24.0); // 12 hearts
                } else {
                    plugin.getEssenceManager().setMaxHealth(player, 20.0); // 10 hearts
                }
            }
            case GORGON -> {
                // Snake Skin - Resistance I
                applyEffect(player, PotionEffectType.RESISTANCE, 0);
                // Toxic Blood + Venomous Strike in CombatListener
            }
            case TITAN -> {
                // Unyielding - Resistance II
                applyEffect(player, PotionEffectType.RESISTANCE, 1);
                // Colossal already applied on essence grant
            }
            case SYLPH -> {
                // Aerodynamics - Speed II
                applyEffect(player, PotionEffectType.SPEED, 1);
                // Wind Shield handled in projectile event
            }
            case KITSUNE -> {
                // Spirit Cloak - Invisibility when holding nothing
                ItemStack main = player.getInventory().getItemInMainHand();
                if (main == null || main.getType() == Material.AIR) {
                    applyEffect(player, PotionEffectType.INVISIBILITY, 0);
                } else {
                    player.removePotionEffect(PotionEffectType.INVISIBILITY);
                }
            }
            case WITHER -> {
                // Abyssal Power - Strength I
                applyEffect(player, PotionEffectType.STRENGTH, 0);
            }
            case DRUID -> {
                // Nature Grace - Regen II on grass/leaves
                Block below = player.getLocation().subtract(0, 1, 0).getBlock();
                if (below.getType() == Material.GRASS_BLOCK || below.getType().name().contains("LEAVES")) {
                    applyEffect(player, PotionEffectType.REGENERATION, 1);
                }
                // Ironwood - Resistance I
                applyEffect(player, PotionEffectType.RESISTANCE, 0);
            }
        }
    }

    private void applyEffect(Player player, PotionEffectType type, int amplifier) {
        if (!player.hasPotionEffect(type) || needsRefresh(player, type, amplifier)) {
            player.addPotionEffect(new PotionEffect(type, 60, amplifier, false, false, false));
        }
    }

    private boolean needsRefresh(Player player, PotionEffectType type, int amplifier) {
        PotionEffect existing = player.getPotionEffect(type);
        if (existing == null) return true;
        return existing.getDuration() < 40 || existing.getAmplifier() != amplifier;
    }

    private void applyVibrationSense(Player player) {
        // Show particles through walls to nearby players below 10hp
        for (Player target : player.getWorld().getPlayers()) {
            if (target == player) continue;
            double dist = target.getLocation().distanceSquared(player.getLocation());
            if (dist <= 20 * 20) {
                player.spawnParticle(org.bukkit.Particle.SOUL_FIRE_FLAME, target.getLocation(), 5, 0.3, 0.5, 0.3, 0.0);
            }
        }
    }

    private boolean isColdBiome(Biome biome) {
        String name = biome.name();
        return name.contains("ICE") || name.contains("SNOW") || name.contains("FROZEN") ||
               name.contains("COLD") || name.contains("TUNDRA") || name.contains("TAIGA") ||
               biome == Biome.SNOWY_PLAINS || biome == Biome.SNOWY_TAIGA || biome == Biome.GROVE;
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        // Re-apply any persistent attributes
        Player player = event.getPlayer();
        EssenceType type = plugin.getEssenceManager().getEssence(player);
        if (type == EssenceType.TITAN) {
            plugin.getEssenceManager().setMaxHealth(player, 30.0);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        // Nothing needed for now - rituals handle pause on their own timer
    }
}
