package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.managers.EssenceManager;
import com.essence.models.EssenceType;
import org.bukkit.Material;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.util.Random;

public class CombatListener implements Listener {

    private final EssencePlugin plugin;
    private final Random random = new Random();

    public CombatListener(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onDamage(EntityDamageByEntityEvent event) {
        // --- Attacker passives ---
        if (event.getDamager() instanceof Player attacker) {
            EssenceManager em = plugin.getEssenceManager();
            EssenceType type = em.getEssence(attacker);
            if (type != null) {
                handleAttackerPassive(attacker, event, type, em);
            }
        }

        // --- Defender passives ---
        if (event.getEntity() instanceof Player defender) {
            EssenceManager em = plugin.getEssenceManager();
            EssenceType type = em.getEssence(defender);
            if (type != null) {
                handleDefenderPassive(defender, event, type, em);
            }

            // Banshee charging - blindness on attacker
            if (type == EssenceType.BANSHEE && em.hasTag(defender, "banshee_charging")) {
                if (event.getDamager() instanceof Player attacker) {
                    attacker.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 3, 0));
                    attacker.sendMessage("§bEthereal Veil! You are blinded!");
                }
            }

            // Wither skull: no terrain damage
            if (event.getDamager() instanceof WitherSkull skull) {
                Entity shooter = skull.getShooter() instanceof Entity e ? e : null;
                if (shooter instanceof Player p && plugin.getEssenceManager().hasTag(p, "wither_skull_fired")) {
                    // allow damage to players, handled normally
                }
            }
        }
    }

    private void handleAttackerPassive(Player attacker, EntityDamageByEntityEvent event, EssenceType type, EssenceManager em) {
        Entity target = event.getEntity();
        boolean isTrustedTarget = target instanceof Player tp && plugin.getTrustManager().isTrusted(attacker, tp);

        // Life Tap (Reaper) - 30% heal 0.5 hearts
        if (type == EssenceType.REAPER && !isTrustedTarget && random.nextInt(100) < 30) {
            var maxHealth = attacker.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
            double newHp = maxHealth != null ? Math.min(maxHealth.getValue(), attacker.getHealth() + 1.0) : attacker.getHealth() + 1.0;
            attacker.setHealth(newHp);
        }

        // Venomous Strike (Gorgon) - 20% wither
        if (type == EssenceType.GORGON && !isTrustedTarget && random.nextInt(100) < 20) {
            if (target instanceof LivingEntity le) le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 20 * 3, 0));
        }

        // Fireball proc (Dragon) - 1/30 chance 2.5 heart explosion
        if (type == EssenceType.DRAGON && !isTrustedTarget && random.nextInt(30) == 0) {
            if (target instanceof LivingEntity le) {
                le.damage(5.0, attacker);
                le.getWorld().spawnParticle(org.bukkit.Particle.EXPLOSION, le.getLocation(), 3);
                attacker.sendMessage("§5Fireball proc!");
            }
        }

        // Mist Dash (Vampire) - 1/30 chance
        if (type == EssenceType.VAMPIRE && random.nextInt(30) == 0) {
            attacker.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 10, 3));
            em.setTag(attacker, "mist_dash_invuln");
            new org.bukkit.scheduler.BukkitRunnable() {
                public void run() { em.removeTag(attacker, "mist_dash_invuln"); }
            }.runTaskLater(plugin, 10L);
        }

        // Chilled (Yeti) - 10% slowness
        if (type == EssenceType.YETI && !isTrustedTarget && random.nextInt(100) < 10) {
            if (target instanceof LivingEntity le) le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 3, 0));
        }

        // Deadly (Wither) - 20% wither
        if (type == EssenceType.WITHER && !isTrustedTarget && random.nextInt(100) < 20) {
            if (target instanceof LivingEntity le) le.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 20 * 3, 0));
        }

        // Harpoon (Kraken) - 25% pull if below 4 hearts
        if (type == EssenceType.KRAKEN && !isTrustedTarget && target instanceof LivingEntity le) {
            if (le.getHealth() <= 8.0 && random.nextInt(100) < 25) {
                org.bukkit.util.Vector pull = attacker.getLocation().toVector().subtract(le.getLocation().toVector()).normalize().multiply(1.5);
                le.setVelocity(pull);
                attacker.sendMessage("§9Harpoon!");
            }
        }

        // Agility (Kitsune) - 5% speed III 10s
        if (type == EssenceType.KITSUNE && random.nextInt(100) < 5) {
            attacker.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 10, 2));
            attacker.sendMessage("§dAgility!");
        }

        // Primal Leap bonus damage
        if (type == EssenceType.WEREWOLF && em.hasTag(attacker, "primal_leap_next_hit")) {
            event.setDamage(event.getDamage() + 4.0); // +2 hearts
            em.removeTag(attacker, "primal_leap_next_hit");
        }
        
        // Werewolf attack bonus from leap
        if (type == EssenceType.WEREWOLF && em.hasTag(attacker, "werewolf_attack_bonus_5")) {
            event.setDamage(event.getDamage() + 5.0); // +5 attack damage (additional)
            em.removeTag(attacker, "werewolf_attack_bonus_5");
        }
    }

    private void handleDefenderPassive(Player defender, EntityDamageByEntityEvent event, EssenceType type, EssenceManager em) {
        // Toxic Blood (Gorgon) - 10% poison attacker
        if (type == EssenceType.GORGON && random.nextInt(100) < 10) {
            if (event.getDamager() instanceof LivingEntity attacker) {
                attacker.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 20 * 3, 0));
            }
        }

        // Mist Dash invuln
        if (type == EssenceType.VAMPIRE && em.hasTag(defender, "mist_dash_invuln")) {
            event.setCancelled(true);
            return;
        }

        // Berserk (Werewolf) - below 3 hearts
        if (type == EssenceType.WEREWOLF && defender.getHealth() <= 6.0) {
            if (!defender.hasPotionEffect(PotionEffectType.STRENGTH)) {
                defender.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 20 * 5, 1));
            }
        }

        // Kraken tidal strength - in water
        if (type == EssenceType.KRAKEN) {
            if (defender.isInWater()) {
                defender.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 40, 1, false, false));
                defender.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 40, 0, false, false));
            }
        }

        // Soul Shield (Wither) - 20% magic resistance
        if (type == EssenceType.WITHER && event.getCause() == EntityDamageEvent.DamageCause.MAGIC && random.nextInt(100) < 20) {
            event.setCancelled(true);
            defender.sendMessage("§0Soul Shield blocked magic damage!");
        }
    }

    @EventHandler
    public void onKill(EntityDeathEvent event) {
        if (!(event.getEntity() instanceof Player victim)) return; // only player kills count
        if (!(victim.getKiller() instanceof Player killer)) return;
        
        EssenceType type = plugin.getEssenceManager().getEssence(killer);
        if (type == EssenceType.WEREWOLF) {
            // Bloodlust on killing players ONLY - Strength III + Speed IV for 5s
            killer.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 20 * 5, 2));
            killer.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 5, 3));
            killer.sendMessage("§4Bloodlust!");
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        EssenceType type = plugin.getEssenceManager().getEssence(player);
        if (type == EssenceType.PHOENIX) {
            // Ashes - explode and respawn at bed
            event.setCancelled(false);
            player.getLocation().getWorld().createExplosion(player.getLocation(), 0f, false, false);
            player.getLocation().getWorld().spawnParticle(org.bukkit.Particle.FLAME, player.getLocation(), 50, 1, 1, 1, 0.1);

            new org.bukkit.scheduler.BukkitRunnable() {
                public void run() {
                    // Respawn is triggered naturally; we teleport to bed on respawn via another listener
                    plugin.getEssenceManager().setTag(player, "phoenix_ashes");
                }
            }.runTask(plugin);
        }
        // Drop and remove essence on death
        if (type != null) {
            // Create the item stack and drop it
            org.bukkit.inventory.ItemStack drop = com.essence.utils.ItemFactory.createEssence(type);
            player.getWorld().dropItemNaturally(player.getLocation(), drop);
            plugin.getEssenceManager().removeEssence(player);
        }
    }

    @EventHandler
    public void onRespawn(org.bukkit.event.player.PlayerRespawnEvent event) {
        Player player = event.getPlayer();
        if (plugin.getEssenceManager().hasTag(player, "phoenix_ashes")) {
            plugin.getEssenceManager().removeTag(player, "phoenix_ashes");
            // The respawn location is already set to bed by default; just send message
            player.sendMessage("§eAshes! You have risen from the flames!");
        }
    }

    @EventHandler
    public void onFallDamage(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (event.getCause() != EntityDamageEvent.DamageCause.FALL) return;
        EssenceType type = plugin.getEssenceManager().getEssence(player);
        if (type == EssenceType.PHOENIX || type == EssenceType.SYLPH) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onWitherSkullHit(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof WitherSkull skull && skull.getShooter() instanceof Player shooter) {
            if (plugin.getEssenceManager().hasTag(shooter, "wither_skull_dmg_4.5")) {
                // Apply 9 hearts (18 damage) true damage to hit entity
                if (event.getEntity() instanceof LivingEntity target) {
                    event.setDamage(0.1); // minimal base damage
                    // Apply 4.5 hearts (9.0 HP) true damage in next tick
                    new org.bukkit.scheduler.BukkitRunnable() {
                        public void run() {
                            double dmg = 9.0; // 4.5 hearts
                            if (target instanceof Player p) {
                                double before = p.getHealth();
                                p.damage(dmg, shooter);
                                double after = p.getHealth();
                                double dealt = Math.max(0.0, before - after);
                                if (dealt < dmg) {
                                    p.setHealth(Math.max(0.0, p.getHealth() - (dmg - dealt)));
                                }
                            } else {
                                target.damage(dmg, shooter);
                            }
                            // Impact particles
                            target.getWorld().spawnParticle(org.bukkit.Particle.SOUL_FIRE_FLAME, target.getLocation(), 40, 0.5, 0.5, 0.5, 0.05);
                            target.getWorld().spawnParticle(org.bukkit.Particle.EXPLOSION, target.getLocation(), 10, 0.3, 0.3, 0.3);
                            target.getWorld().spawnParticle(org.bukkit.Particle.SMOKE, target.getLocation(), 20, 0.4, 0.4, 0.4, 0.05);
                        }
                    }.runTaskLater(plugin, 1L);
                }
            }
        }
    }

    @EventHandler
    public void onExplosion(EntityExplodeEvent event) {
        if (event.getEntity() instanceof WitherSkull skull && skull.getShooter() instanceof Player p) {
            if (p.hasPermission("essence.use")) {
                event.blockList().clear(); // No terrain damage for Wither essence skulls
            }
        }
    }
}
