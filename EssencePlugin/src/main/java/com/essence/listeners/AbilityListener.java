package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.events.UseAbilityEvent;
import com.essence.managers.EssenceManager;
import com.essence.managers.SkinwalkerManager;
import com.essence.models.EssenceType;
import org.bukkit.*;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class AbilityListener implements Listener {

    private final EssencePlugin plugin;
    private com.essence.listeners.SkinwalkerListener skinwalkerListener;
    // SkinwalkerManager now handled by SkinwalkerListener.SWM
    // Track banshee charge states
    private final Map<UUID, Boolean> charging = new HashMap<>();
    // Track sylph flight tasks
    private final Map<UUID, org.bukkit.scheduler.BukkitTask> flightTasks = new HashMap<>();
    // Tail flick cooldown
    private final Map<UUID, Long> tailFlickCd = new HashMap<>();
    // Banshee charge start time
    private final Map<UUID, Long> chargeStart = new HashMap<>();

    public AbilityListener(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    public void setSkinwalkerListener(com.essence.listeners.SkinwalkerListener swl) {
        this.skinwalkerListener = swl;
    }

    // removed

    @EventHandler
    public void onUseAbility(UseAbilityEvent event) {
        Player player = event.getPlayer();
        EssenceManager em = plugin.getEssenceManager();
        EssenceType type = em.getEssence(player);

        if (type == null) {
            player.sendMessage("§cYou have no essence!");
            return;
        }
        if (em.isOnCooldown(player)) {
            player.sendMessage("§cAbility on cooldown! §e" + (em.getRemainingCooldown(player) / 1000) + "s remaining.");
            return;
        }

        // Only set cooldown if ability executes successfully
        boolean success = switch (type) {
            case VAMPIRE -> doBloodSiphon(player);
            case WEREWOLF -> doPrimalLeap(player);
            case REAPER -> doSoulShackle(player);
            case PHOENIX -> doTalonSlice(player);
            case DRAGON -> doDragonBreath(player);
            case SKINWALKER -> doFeralStrike(player);
            case BANSHEE -> doSonicScream(player);
            case KRAKEN -> doInkCloud(player);
            case YETI -> doFrostNova(player);
            case GORGON -> doStoneGaze(player);
            case TITAN -> doEarthquake(player);
            case SYLPH -> doZephyr(player);
            case KITSUNE -> doFoxFire(player);
            case WITHER -> doWitherSkull(player);
            case DRUID -> doRooted(player);
        };
        
        if (success) {
            em.setCooldown(player);
        }
    }

    // ==================== ABILITY IMPLEMENTATIONS ====================

    private boolean doBloodSiphon(Player caster) {
        Player target = getNearestPlayer(caster, 10);
        if (target == null || plugin.getTrustManager().isTrusted(caster, target)) {
            caster.sendMessage("§cNo valid target nearby!");
            return false;
        }
        // New behaviour: temporarily steal a chunk of max health from the victim
        double stealAmount = 4.0; // amount of max health to steal (hp units)
        var victAttr = target.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        var casterAttr = caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
        double victMax = victAttr != null ? victAttr.getBaseValue() : 20.0;
        double casterMax = casterAttr != null ? casterAttr.getBaseValue() : 20.0;

        // Never reduce victim below 6 hp (3 hearts) and cap caster max at 40 hp
        double actualSteal = Math.min(stealAmount, Math.max(0, victMax - 6.0));
        if (actualSteal > 0) {
            plugin.getEssenceManager().setMaxHealth(target, victMax - actualSteal);
            plugin.getEssenceManager().setMaxHealth(caster, Math.min(40.0, casterMax + actualSteal));

            // Apply a small instant true damage to represent the drain and heal caster a bit
            applyTrueDamage(target, Math.min(target.getHealth(), actualSteal * 1.0), caster);
            caster.setHealth(Math.min(caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH).getBaseValue(), caster.getHealth() + actualSteal));

            // Revert after 8 seconds
            double stolen = actualSteal;
            new BukkitRunnable() {
                public void run() {
                    if (caster.isOnline()) plugin.getEssenceManager().setMaxHealth(caster, casterMax);
                    if (target.isOnline()) plugin.getEssenceManager().setMaxHealth(target, victMax);
                }
            }.runTaskLater(plugin, 20L * 8);

            caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 20 * 8, 0));
            caster.sendMessage("§4BLOOD SIPHON! §cYou stole " + (int)actualSteal + " max health from " + target.getName() + " for 8s!");
            target.sendMessage("§4Your life essence was stolen by " + caster.getName() + "! Lost " + (int)actualSteal + " max health temporarily.");
            caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_PHANTOM_HURT, 1.8f, 0.7f);
        } else {
            caster.sendMessage("§cBlood Siphon failed - target too weak to steal from.");
            return false;
        }
        // Blood drain effect - heavy particles
        for (int i = 0; i < 15; i++) {
            Location p = caster.getLocation().clone().add(
                Math.random() * 2 - 1,
                Math.random() * 3 - 1,
                Math.random() * 2 - 1
            );
            caster.getWorld().spawnParticle(Particle.DUST, p, 15, 0.4, 0.4, 0.4, new Particle.DustOptions(Color.RED, 1.0f));
            caster.getWorld().spawnParticle(Particle.DUST, p, 10, 0.3, 0.3, 0.3, new Particle.DustOptions(Color.RED, 0.8f));
            caster.getWorld().spawnParticle(Particle.SOUL, p, 5, 0.2, 0.2, 0.2);
        }
        spawnParticles(target.getLocation(), Particle.DUST_PILLAR, Material.REDSTONE_BLOCK.createBlockData(), 80);
        return true;
    }

    private boolean doPrimalLeap(Player caster) {
        // Leap in look direction: stronger forward and upward impulse
        Vector direction = caster.getLocation().getDirection().normalize();
        direction.setY(0.6); // stronger upward impulse
        caster.setVelocity(direction.multiply(1.6)); // increased forward distance
        plugin.getEssenceManager().setTag(caster, "primal_leap_next_hit");
        plugin.getEssenceManager().setTag(caster, "werewolf_attack_bonus_5"); // +5 attack damage
        caster.sendMessage("§6PRIMAL LEAP!");
        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_PLAYER_ATTACK_CRIT, 2.2f, 1.3f);
        // Launch effect - claw marks
        spawnParticles(caster.getLocation(), Particle.CLOUD, null, 50);
        spawnParticles(caster.getLocation(), Particle.CRIT, null, 30);
        spawnParticles(caster.getLocation(), Particle.ENCHANT, null, 20);
        caster.getWorld().spawnParticle(Particle.BLOCK, caster.getLocation(), 40, 0.5, 0.5, 0.5, Material.DIRT.createBlockData());
        // Trail particles
        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                if (ticks++ > 20 || !caster.isOnline()) { cancel(); return; }
                caster.getWorld().spawnParticle(Particle.CLOUD, caster.getLocation(), 8, 0.4, 0.4, 0.4);
                caster.getWorld().spawnParticle(Particle.CRIT, caster.getLocation(), 3, 0.3, 0.3, 0.3);
            }
        }.runTaskTimer(plugin, 0L, 2L);

        // Clear tags after 5s if not used
        new BukkitRunnable() {
            public void run() {
                plugin.getEssenceManager().removeTag(caster, "primal_leap_next_hit");
                plugin.getEssenceManager().removeTag(caster, "werewolf_attack_bonus_5");
            }
        }.runTaskLater(plugin, 100L);
        return true;
    }

    private boolean doSoulShackle(Player caster) {
        Player target = getNearestPlayer(caster, 8);
        if (target == null || plugin.getTrustManager().isTrusted(caster, target)) {
            caster.sendMessage("§cNo valid target nearby!");
            return false;
        }
        if (!hasLineOfSight(caster, target)) {
            caster.sendMessage("§cNo line of sight to target!");
            return false;
        }
        plugin.getEssenceManager().setTag(target, "soul_shackled");
        plugin.getEssenceManager().setTag(target, "true_frozen");
        caster.sendMessage("§8Soul Shackle! §7Tethered to " + target.getName());
        target.sendMessage("§8You are soul-shackled by " + caster.getName() + "!");

        final Player victim = target;
        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                if (!victim.isOnline() || !caster.isOnline() || ticks >= 4) {
                    // cleanup
                    plugin.getEssenceManager().removeTag(victim, "soul_shackled");
                    plugin.getEssenceManager().removeTag(victim, "true_frozen");
                    cancel();
                    return;
                }
                // Each tick does 1 heart (2.0) true damage and heals caster same amount
                applyTrueDamage(victim, 2.0, caster);
                var maxHealth = caster.getAttribute(org.bukkit.attribute.Attribute.MAX_HEALTH);
                if (maxHealth != null) {
                    caster.setHealth(Math.min(maxHealth.getValue(), caster.getHealth() + 2.0));
                }
                // Particles: darker reaper feel
                for (int i = 0; i < 8; i++) {
                    spawnParticles(victim.getLocation().add(Math.random()-0.5, Math.random()*1.2, Math.random()-0.5), Particle.ENCHANT, null, 1);
                    spawnParticles(victim.getLocation().add(Math.random()-0.5, Math.random()*1.2, Math.random()-0.5), Particle.CRIT, null, 1);
                    spawnParticles(victim.getLocation().add(Math.random()-0.5, Math.random()*1.2, Math.random()-0.5), Particle.SOUL, null, 1);
                    spawnParticles(victim.getLocation().add(Math.random()-0.5, Math.random()*1.2, Math.random()-0.5), Particle.SOUL_FIRE_FLAME, null, 1);
                    spawnParticles(victim.getLocation().add(Math.random()-0.5, Math.random()*1.2, Math.random()-0.5), Particle.SQUID_INK, null, 1);
                }
                ticks++;
            }
        }.runTaskTimer(plugin, 20L, 20L);
        return true;
    }

    private boolean doTalonSlice(Player caster) {
        Player target = getNearestPlayer(caster, 15);
        if (target == null || plugin.getTrustManager().isTrusted(caster, target)) {
            caster.sendMessage("§cNo valid target nearby!");
            return false;
        }
        if (!hasLineOfSight(caster, target)) {
            caster.sendMessage("§cNo line of sight to target!");
            return false;
        }
        final Player victim = target;
        caster.sendMessage("§eTalon Slice!");

        // 3 cinematic dashes, 1.75 hearts each via true damage
        new BukkitRunnable() {
            int dash = 0;
            public void run() {
                if (dash >= 3 || !victim.isOnline()) { cancel(); return; }
                Vector dir = victim.getLocation().toVector().subtract(caster.getLocation().toVector()).normalize();
                caster.setVelocity(dir.multiply(1.5));
                new BukkitRunnable() {
                    public void run() {
                        applyTrueDamage(victim, 3.5, caster); // 1.75 hearts per slash
                        // Phoenix/flame themed particle suite for each hit
                        spawnParticles(victim.getLocation(), Particle.FLAME, null, 25);
                        spawnParticles(victim.getLocation(), Particle.ENCHANT, null, 10);
                        victim.getWorld().spawnParticle(Particle.INSTANT_EFFECT, victim.getLocation(), 6, 0.2, 0.2, 0.2);
                        victim.getWorld().spawnParticle(Particle.LAVA, victim.getLocation(), 8, 0.2, 0.2, 0.2, 0.03);
                        // green dust-like sparkle
                        try {
                            victim.getWorld().spawnParticle(Particle.DUST, victim.getLocation().add(0,0.5,0), 6, 0.2, 0.2, 0.2, new Particle.DustOptions(Color.fromRGB(50,200,50), 0.8f));
                        } catch (Exception ignored) { victim.getWorld().spawnParticle(Particle.ENCHANT, victim.getLocation(), 6); }
                        victim.getWorld().spawnParticle(Particle.FALLING_SPORE_BLOSSOM, victim.getLocation(), 8, 0.3, 0.6, 0.3);
                        victim.getWorld().playSound(victim.getLocation(), Sound.ENTITY_PLAYER_ATTACK_SWEEP, 1.5f, 1.2f);
                        // Regen burst after ability
                        if (dash == 2) {
                            caster.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 20 * 5, 1));
                        }
                    }
                }.runTaskLater(plugin, 5L);
                dash++;
            }
        }.runTaskTimer(plugin, 0L, 8L);
        return true;
    }

    private boolean doDragonBreath(Player caster) {
        // Breath centers on player and follows them; area ~5x5 (radius 2.5)
        caster.sendMessage("§5Dragon Breath!");
        Location loc = caster.getLocation().add(0, 1.5, 0);
        caster.sendMessage("§5Dragon Breath!");
        caster.getWorld().playSound(loc, Sound.ENTITY_ENDER_DRAGON_GROWL, 1.5f, 1.0f);

        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                if (ticks >= 3) { cancel(); return; }
                // Update center to follow caster
                Location center = caster.getLocation().add(0,1.5,0);

                // Damage entities in 5x5 area around player (radius 2.5)
                for (Entity nearby : center.getWorld().getNearbyEntities(center, 2.5, 2.5, 2.5)) {
                    if (nearby == caster) continue;
                    if (nearby instanceof LivingEntity le) {
                        if (nearby instanceof Player p && !plugin.getTrustManager().isTrusted(caster, p)) {
                            applyTrueDamage(p, 3.0, caster); // 1.5 hearts/s x 3sec = 4.5 total
                        } else if (!(nearby instanceof Player)) {
                            applyTrueDamage(le, 3.0, caster);
                        }
                    }
                }

                // Spread particles across the 5x5 area more densely
                for (double x = -2.0; x <= 2.0; x += 0.6) {
                    for (double z = -2.0; z <= 2.0; z += 0.6) {
                        Location point = center.clone().add(x, 0, z);
                        try {
                            point.getWorld().spawnParticle(Particle.DUST, point, 6, 0.2, 0.2, 0.2, new Particle.DustOptions(Color.fromRGB(153,51,204), 0.9f));
                        } catch (Exception ignored) {
                            point.getWorld().spawnParticle(Particle.SOUL, point, 6, 0.2, 0.2, 0.2);
                        }
                        point.getWorld().spawnParticle(Particle.FLAME, point, 4, 0.15, 0.15, 0.15, 0.05);
                        point.getWorld().spawnParticle(Particle.LAVA, point, 3, 0.12, 0.12, 0.12, 0.02);
                        point.getWorld().spawnParticle(Particle.ENCHANT, point, 3, 0.2, 0.2, 0.2, 0.03);
                    }
                }

                // Central core
                center.getWorld().spawnParticle(Particle.DUST_PILLAR, center, 30, Material.AMETHYST_BLOCK.createBlockData());
                ticks++;
            }
        }.runTaskTimer(plugin, 0L, 20L);
        return true;
    }

    private boolean doFeralStrike(Player caster) {
        // Delegate entirely to SkinwalkerListener.activateTransform which handles:
        // form selection, announcements, passives, disguise, and expiry cleanup
        skinwalkerListener.activateTransform(caster);
        return true;
    }

    private final Map<UUID, BukkitRunnable> chargeRunnables = new HashMap<>();

    private boolean doSonicScream(Player caster) {
        caster.sendMessage("§bCharging Sonic Scream... §7(6 seconds)");
        plugin.getEssenceManager().setTag(caster, "banshee_charging");
        chargeStart.put(caster.getUniqueId(), System.currentTimeMillis());

        BukkitRunnable run = new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                if (!caster.isOnline()) { cancel(); return; }
                if (ticks >= 6 * 4) { // 6 seconds at 5-tick intervals
                    plugin.getEssenceManager().removeTag(caster, "banshee_charging");
                    // Release: AOE stun and damage
                    double radius = 6 + (ticks / 10.0);
                    for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
                        if (e instanceof Player p && !plugin.getTrustManager().isTrusted(caster, p)) {
                            applyTrueDamage(p, 9.0, caster);
                            p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 3, 10));
                            p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 3, 0));
                            p.sendMessage("§bYou were hit by a Sonic Scream!");
                        } else if (e instanceof LivingEntity le) {
                            applyTrueDamage(le, 9.0, caster);
                        }
                    }
                    caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_WARDEN_SONIC_BOOM, 2.0f, 0.5f);
                    // Shockwave + particles + warden blast effect
                    Location blastLoc = caster.getLocation().add(0,1.0,0);
                    spawnShockwaveParticles(caster.getWorld(), blastLoc, radius);
                    try {
                        caster.getWorld().spawnParticle(Particle.SCULK_CHARGE, blastLoc, 60, 3.0, 3.0, 3.0, 0);
                    } catch (Exception ignored) { }
                    // Additional warden sonic boom effect
                    for (int i = 0; i < 40; i++) {
                        double angle = Math.random() * Math.PI * 2;
                        double r = Math.random() * radius;
                        Location p = blastLoc.clone().add(Math.cos(angle) * r, Math.random() - 0.5, Math.sin(angle) * r);
                        try {
                            caster.getWorld().spawnParticle(Particle.ENCHANT, p, 2, 0, 0, 0, 0.1);
                        } catch (Exception ignored) { }
                    }
                    caster.sendMessage("§bSonic Scream released!");
                    cancel();
                    return;
                }
                // Ambient charging sound
                caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_WITHER_AMBIENT, 1.0f, 1.0f);
                // Charging particles every few ticks
                if (ticks % 1 == 0) {
                    spawnChargeParticles(caster);
                }
                ticks++;
            }
        };
        chargeRunnables.put(caster.getUniqueId(), run);
        run.runTaskTimer(plugin, 5L, 5L);
        return true;
    }

    private boolean doInkCloud(Player caster) {
        caster.sendMessage("§9Ink Cloud!");
        caster.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 20 * 4, 1));
        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_SQUID_AMBIENT, 2.0f, 0.8f);
        
        // Massive ink explosion
        for (int i = 0; i < 100; i++) {
            spawnParticles(caster.getLocation(), Particle.SQUID_INK, null, 8);
        }
        
        for (Entity e : caster.getNearbyEntities(4, 4, 4)) {
            if (e instanceof Player p && !plugin.getTrustManager().isTrusted(caster, p)) {
                applyTrueDamage(p, 6.0, caster); // 3 hearts true damage
                p.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 8, 0));
                p.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 20 * 8, 1));
                p.sendMessage("§9You are blinded by an ink cloud!");
                // Splash particles on victim
                for (int j = 0; j < 20; j++) {
                    spawnParticles(p.getLocation(), Particle.SQUID_INK, null, 5);
                }
            }
        }
        return true;
    }

    private boolean doFrostNova(Player caster) {
        caster.sendMessage("§fFrost Nova!");
        caster.getWorld().playSound(caster.getLocation(), Sound.BLOCK_POWDER_SNOW_FALL, 2.0f, 1.0f);
        
        // Circular frost explosion
        for (int i = 0; i < 16; i++) {
            double angle = (i / 16.0) * Math.PI * 2;
            for (double dist = 0; dist <= 4; dist += 0.5) {
                Location p = caster.getLocation().add(Math.cos(angle) * dist, 0.5, Math.sin(angle) * dist);
                caster.getWorld().spawnParticle(Particle.SNOWFLAKE, p, 5, 0.2, 0.2, 0.2);
            }
        }
        spawnParticles(caster.getLocation(), Particle.BLOCK, Material.POWDER_SNOW.createBlockData(), 80);
        
        for (Entity e : caster.getNearbyEntities(4, 4, 4)) {
            if (e instanceof Player p && !plugin.getTrustManager().isTrusted(caster, p)) {
                // True freeze: max slowness prevents all movement and tag to block jumping
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 5, 100, false, true)); // slowness max = no move
                plugin.getEssenceManager().setTag(p, "true_frozen");
                // Schedule tag removal
                new BukkitRunnable() { public void run() { plugin.getEssenceManager().removeTag(p, "true_frozen"); } }.runTaskLater(plugin, 20L * 5);
                p.sendMessage("§fYou are frozen!");
                // Frost effect on victim
                for (int j = 0; j < 25; j++) {
                    caster.getWorld().spawnParticle(Particle.SNOWFLAKE, p.getLocation().add(Math.random() - 0.5, Math.random(), Math.random() - 0.5), 3);
                    caster.getWorld().spawnParticle(Particle.DUST, p.getLocation().add(Math.random()-0.5, Math.random(), Math.random()-0.5), 1, 0,0,0, new Particle.DustOptions(Color.fromRGB(30,30,80), 0.8f));
                }
            } else if (e instanceof LivingEntity le) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 5, 100, false, true));
            }
        }
        return true;
    }

    private boolean doStoneGaze(Player caster) {
        Player target = getNearestPlayer(caster, 8);
        if (target == null || plugin.getTrustManager().isTrusted(caster, target)) {
            caster.sendMessage("§cNo valid target in sight!");
            return false;
        }
        // Check LOS
        if (!hasLineOfSight(caster, target)) {
            caster.sendMessage("§cNo line of sight to target!");
            return false;
        }
        target.addPotionEffect(new PotionEffect(PotionEffectType.BLINDNESS, 20 * 5, 0));
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 5, 100)); // max slowness = no move
        plugin.getEssenceManager().setTag(target, "true_frozen");
        new BukkitRunnable() { public void run() { plugin.getEssenceManager().removeTag(target, "true_frozen"); } }.runTaskLater(plugin, 20L * 5);
        target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 20 * 5, 0));
        caster.sendMessage("§2Stone Gaze! §aPetrified " + target.getName() + "!");
        target.sendMessage("§2You have been petrified by " + caster.getName() + "!");
        caster.getWorld().playSound(target.getLocation(), Sound.BLOCK_METAL_PLACE, 2.0f, 0.5f);
        spawnParticles(target.getLocation(), Particle.DUST_PILLAR, Material.STONE.createBlockData(), 80);
        // Rock fragments
        for (int i = 0; i < 30; i++) {
            caster.getWorld().spawnParticle(Particle.BLOCK, target.getLocation(), 5, 0.5, 0.5, 0.5, Material.STONE.createBlockData());
            caster.getWorld().spawnParticle(Particle.SMOKE, target.getLocation().add(Math.random()-0.5, Math.random()*0.6, Math.random()-0.5), 1);
        }
        return true;
    }

    private boolean doEarthquake(Player caster) {
        caster.sendMessage("§7EARTHQUAKE!");
        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 2.5f, 0.3f);
        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 0.5f);
        
        int radius = 10;
        Location casterLoc = caster.getLocation();
        
        // Throw blocks in all directions with upward velocity
        for (double x = -radius; x <= radius; x += 2) {
            for (double z = -radius; z <= radius; z += 2) {
                double dist = Math.sqrt(x*x + z*z);
                if (dist < radius && dist > 1) {
                    Location blockLoc = casterLoc.clone().add(x, 0.5, z);
                    caster.getWorld().spawnParticle(Particle.BLOCK, blockLoc, 50, 0.5, 0.5, 0.5, Material.STONE.createBlockData());
                    caster.getWorld().spawnParticle(Particle.DUST_PILLAR, blockLoc, 20, Material.STONE.createBlockData());
                }
            }
        }
        
        // Heavy shockwave effect
        for (double i = 0; i < 12; i += 0.5) {
            double angle = i * 30;
            double rad = Math.toRadians(angle);
            Location p = casterLoc.clone().add(Math.cos(rad) * i, 0.5, Math.sin(rad) * i);
            caster.getWorld().spawnParticle(Particle.BLOCK, p, 30, 0.3, 0.3, 0.3, Material.STONE.createBlockData());
            caster.getWorld().spawnParticle(Particle.DUST_PILLAR, p, 25, Material.STONE.createBlockData());
            caster.getWorld().spawnParticle(Particle.EXPLOSION, p, 3, 0.2, 0.2, 0.2);
        }
        
        for (Entity e : caster.getNearbyEntities(radius, radius, radius)) {
            if (e instanceof Player p && !plugin.getTrustManager().isTrusted(caster, p)) {
                applyTrueDamage(p, 9.0, caster); // 4.5 hearts true damage
                p.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 3, 4));
                p.sendMessage("§7§lEarthquake hit! You are slowed!");
                // Knockback - 5 blocks up and away
                Vector dir = p.getLocation().toVector().subtract(casterLoc.toVector()).normalize();
                p.setVelocity(dir.multiply(1.2).setY(0.6)); // stronger horizontal and upward launch
            } else if (e instanceof LivingEntity le && !(e instanceof Player)) {
                applyTrueDamage(le, 9.0, caster);
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 3, 4));
            }
        }
        return true;
    }

    private boolean doZephyr(Player caster) {
        // Dash in the direction you're looking
        Vector direction = caster.getLocation().getDirection().normalize();
        direction.setY(0.4); // slightly more upward angle
        caster.setVelocity(direction.multiply(1.4)); // increased dash distance
        caster.sendMessage("§3Zephyr Dash!");
        caster.getWorld().playSound(caster.getLocation(), Sound.BLOCK_AMETHYST_CLUSTER_BREAK, 2.0f, 2.0f);
        spawnParticles(caster.getLocation(), Particle.CLOUD, null, 50);
        spawnParticles(caster.getLocation(), Particle.ENCHANT, null, 30);

        // Damage target if dashed into them
        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                if (ticks++ >= 10 || !caster.isOnline()) { cancel(); return; }
                caster.getWorld().spawnParticle(Particle.CLOUD, caster.getLocation(), 8, 0.3, 0.3, 0.3);
                caster.getWorld().spawnParticle(Particle.ENCHANT, caster.getLocation(), 3, 0.3, 0.3, 0.3);
                
                // Check if dashing into a player in look direction
                Player target = getNearestPlayer(caster, 30);
                if (target != null && !plugin.getTrustManager().isTrusted(caster, target) && caster.getLocation().distance(target.getLocation()) < 2) {
                    applyTrueDamage(target, 7.0, caster); // 3.5 hearts
                    target.sendMessage("§3You were hit by a Zephyr dash!");
                    target.getWorld().spawnParticle(Particle.CRIT, target.getLocation(), 15, 0.4, 0.4, 0.4);
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 1L);
        return true;
    }

    private boolean doFoxFire(Player caster) {
        caster.sendMessage("§dFox Fire!");
        Player target = getNearestPlayer(caster, 15);
        if (target == null || plugin.getTrustManager().isTrusted(caster, target)) {
            caster.sendMessage("§cNo valid target!");
            return false;
        }
        if (!hasLineOfSight(caster, target)) {
            caster.sendMessage("§cNo line of sight to target!");
            return false;
        }
        final Player victim = target;
        caster.getWorld().playSound(victim.getLocation(), Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 2.0f, 1.5f);
        // 3 spirits, 1.5 hearts each via true damage (4.5 total)
        new BukkitRunnable() {
            int spirit = 0;
            public void run() {
                if (spirit >= 3 || !victim.isOnline()) { cancel(); return; }
                applyTrueDamage(victim, 3.0, caster); // 1.5 hearts per spirit
                spawnParticles(victim.getLocation(), Particle.FLAME, null, 40);
                caster.getWorld().spawnParticle(Particle.LAVA, victim.getLocation(), 20, 0.5, 0.5, 0.5, 0.1);
                caster.getWorld().playSound(victim.getLocation(), Sound.ENTITY_BLAZE_HURT, 1.5f, 1.0f);
                spirit++;
            }
        }.runTaskTimer(plugin, 0L, 10L);
        return true;
    }

    private boolean doWitherSkull(Player caster) {
        WitherSkull skull = caster.launchProjectile(WitherSkull.class);
        skull.setCharged(false);
        skull.setDirection(caster.getLocation().getDirection().multiply(2));
        // Custom: no terrain damage handled by event
        plugin.getEssenceManager().setTag(caster, "wither_skull_dmg_4.5"); // Mark for 4.5 hearts damage
        caster.sendMessage("§0Wither Skull launched!");
        caster.getWorld().playSound(caster.getLocation(), Sound.ENTITY_WITHER_SHOOT, 2.0f, 0.7f);
        spawnParticles(skull.getLocation(), Particle.SMOKE, null, 30);
        spawnParticles(skull.getLocation(), Particle.SOUL, null, 20);
        new BukkitRunnable() {
            public void run() { plugin.getEssenceManager().removeTag(caster, "wither_skull_dmg_4.5"); }
        }.runTaskLater(plugin, 40L);
        return true;
    }

    private boolean doRooted(Player caster) {
        Player target = getNearestPlayer(caster, 8);
        if (target == null || plugin.getTrustManager().isTrusted(caster, target)) {
            caster.sendMessage("§cNo valid target!");
            return false;
        }
        if (!hasLineOfSight(caster, target)) {
            caster.sendMessage("§cNo line of sight to target!");
            return false;
        }
        // True freeze for 3s: max slowness prevents all movement and jumping
        target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 3, 100)); // max slowness = no move/jump
        plugin.getEssenceManager().setTag(target, "true_frozen");
        new BukkitRunnable() { public void run() { plugin.getEssenceManager().removeTag(target, "true_frozen"); } }.runTaskLater(plugin, 20L * 3);
        caster.sendMessage("§aRooted! § 2Bound " + target.getName() + " in vines!");
        target.sendMessage("§aYou are rooted in place by " + caster.getName() + "!");
        target.getWorld().playSound(target.getLocation(), Sound.BLOCK_VINE_STEP, 2.0f, 0.8f);
        spawnParticles(target.getLocation(), Particle.FALLING_SPORE_BLOSSOM, null, 80);
        // Druid additional particles: compost/green happy + enchant hits
        for (int i = 0; i < 20; i++) {
            target.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, target.getLocation().add(Math.random()-0.5, Math.random()*1.0, Math.random()-0.5), 2);
            target.getWorld().spawnParticle(Particle.ENCHANT, target.getLocation().add(Math.random()-0.5, Math.random()*1.0, Math.random()-0.5), 2);
            target.getWorld().spawnParticle(Particle.CRIT, target.getLocation().add(Math.random()-0.5, Math.random()*1.0, Math.random()-0.5), 1);
            try { target.getWorld().spawnParticle(Particle.COMPOSTER, target.getLocation().add(Math.random()-0.5, Math.random()*1.0, Math.random()-0.5), 1); } catch (Exception ignored) {}
        }
        // Vine wrapping effect with more particles
        for (int i = 0; i < 30; i++) {
            double angle = (i / 30.0) * Math.PI * 2;
            Location p = target.getLocation().add(Math.cos(angle) * 1.2, 0.5, Math.sin(angle) * 1.2);
            target.getWorld().spawnParticle(Particle.BLOCK, p, 8, 0.3, 0.3, 0.3, Material.VINE.createBlockData());
            target.getWorld().spawnParticle(Particle.FALLING_SPORE_BLOSSOM, p, 5, 0.2, 0.2, 0.2);
        }
        return true;
    }

    // ==================== HELPERS ====================

    @EventHandler
    public void onPlayerMovePreventJump(org.bukkit.event.player.PlayerMoveEvent event) {
        Player p = event.getPlayer();
        if (plugin.getEssenceManager().hasTag(p, "true_frozen")) {
            double dy = event.getTo().getY() - event.getFrom().getY();
            if (dy > 0.15) {
                // Cancel upward motion
                p.setVelocity(p.getVelocity().setY(0));
                // Keep player at previous Y to avoid jump
                Location to = event.getTo().clone();
                to.setY(event.getFrom().getY());
                p.teleport(to);
            }
            // also prevent flight toggles
            if (p.isFlying()) p.setFlying(false);
        }
    }

    private Player getNearestPlayer(Player caster, double range) {
        Player nearest = null;
        double nearestDist = range * range;
        for (Player p : caster.getWorld().getPlayers()) {
            if (p == caster) continue;
            double dist = p.getLocation().distanceSquared(caster.getLocation());
            if (dist < nearestDist) {
                nearestDist = dist;
                nearest = p;
            }
        }
        return nearest;
    }

    private boolean hasLineOfSight(Player a, Player b) {
        return a.hasLineOfSight(b);
    }

    @SuppressWarnings("unchecked")
    private <T extends Particle.DustOptions> void spawnParticles(Location loc, Particle particle, Object data, int count) {
        try {
            if (data != null) {
                loc.getWorld().spawnParticle(particle, loc, count, 0.5, 0.5, 0.5, data);
            } else {
                loc.getWorld().spawnParticle(particle, loc, count, 0.5, 0.5, 0.5);
            }
        } catch (Exception ignored) {
            loc.getWorld().spawnParticle(particle, loc, count);
        }
    }

    private void applyTrueDamage(LivingEntity target, double amount, Entity source) {
        if (target == null) return;
        if (target instanceof Player p) {
            // Respect trust: if source is a player and trusts the target, skip damage
            if (source instanceof Player srcPlayer && plugin.getTrustManager().isTrusted(srcPlayer, p)) return;
            double before = p.getHealth();
            p.damage(amount, source);
            double after = p.getHealth();
            double dealt = Math.max(0.0, before - after);
            if (dealt < amount) {
                double deficit = amount - dealt;
                p.setHealth(Math.max(0.0, p.getHealth() - deficit));
            }
        } else {
            target.damage(amount, source);
        }
    }

    // Charge particle ring (around player)
    private void spawnChargeParticles(Player p) {
        World w = p.getWorld();
        Location base = p.getLocation().add(0, 1.0, 0);
        double radius = 1.8;
        for (int i = 0; i < 12; i++) {
            double angle = (Math.PI * 2 * i) / 12.0;
            double x = base.getX() + Math.cos(angle) * radius;
            double z = base.getZ() + Math.sin(angle) * radius;
            double y = base.getY() + (Math.random() * 0.6);
            w.spawnParticle(Particle.SOUL_FIRE_FLAME, x, y, z, 1, 0, 0.02, 0, 0);
        }
    }

    // Three-ring shockwave + electric sparks
    private void spawnShockwaveParticles(World w, Location center, double radius) {
        // Three rings
        for (int ring = 0; ring < 3; ring++) {
            double r = radius * ((ring + 1) / 3.0);
            double py = center.getY() + 0.3 * ring;
            for (int i = 0; i < 20; i++) {
                double angle = (Math.PI * 2 * i) / 20.0;
                double x = center.getX() + Math.cos(angle) * r;
                double z = center.getZ() + Math.sin(angle) * r;
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, x, py, z, 1, 0, 0.02, 0, 0);
            }
        }

        // Electric sparks inside radius
        for (int i = 0; i < 10; i++) {
            double angle = Math.random() * Math.PI * 2;
            double r = radius * Math.random();
            double x = center.getX() + Math.cos(angle) * r;
            double z = center.getZ() + Math.sin(angle) * r;
            double y = center.getY() + Math.random() * 1.5;
            try {
                w.spawnParticle(Particle.ELECTRIC_SPARK, x, y, z, 0, 0, 0.05, 0, 1);
            } catch (Exception ignored) {
                // Fallback: small soul_fire particles if ELECTRIC_SPARK unavailable
                w.spawnParticle(Particle.SOUL_FIRE_FLAME, x, y, z, 1, 0, 0.02, 0, 0);
            }
        }
    }
}
