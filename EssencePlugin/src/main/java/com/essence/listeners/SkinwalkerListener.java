package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.managers.SkinwalkerManager;
import com.essence.managers.SkinwalkerManager.MobForm;
import com.essence.models.EssenceType;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.player.*;
import org.bukkit.potion.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.util.Vector;

import java.util.*;

public class SkinwalkerListener implements Listener {

    private final EssencePlugin plugin;
    // Shared static manager so AbilityListener can also reference it
    public static final SkinwalkerManager SWM = new SkinwalkerManager();

    // Per-player cooldowns for the F-key Feral Strike
    private final Map<UUID, Long> feralStrikeCd = new HashMap<>();
    // Track players using Thermal Hover (holding jump)
    private final Map<UUID, Boolean> thermalHover = new HashMap<>();
    // Wall climb task per player
    private final Map<UUID, org.bukkit.scheduler.BukkitTask> climbTasks = new HashMap<>();

    public SkinwalkerListener(EssencePlugin plugin) {
        this.plugin = plugin;
        startPassiveTick();
    }

    // ── MAIN TRANSFORM TRIGGER (called from AbilityListener when /ea used) ──────

    public void activateTransform(Player player) {
        MobForm form = SWM.activateRandomForm(player);
        announceForm(player, form);
        applyFormPassives(player, form);
        // Apply visual disguise
        plugin.getDisguiseManager().applyDisguise(player, form);

        // Schedule expiry cleanup
        new BukkitRunnable() {
            public void run() {
                if (!player.isOnline()) { cancel(); return; }
                if (!SWM.isTransformed(player)) {
                    removeFormPassives(player, form);
                    plugin.getDisguiseManager().removeDisguise(player);
                    player.sendMessage("§6Your §e" + form.getDisplayName() + " §6form has ended.");
                    cancel();
                }
            }
        }.runTaskTimer(plugin, 20L, 20L);
    }

    private void announceForm(Player player, MobForm form) {
        player.sendMessage("§6§lSKINWALKER §r§eYou transformed into: " + form.getDisplayName() + "§e!");
        player.sendMessage("§7Main: §f" + form.getMainAbility());
        player.sendMessage("§7Passives: §f" + form.getSide1() + " §8| §f" + form.getSide2() + " §8| §f" + form.getSide3());
        player.sendMessage("§7Weakness: §f" + form.getWeakness());
        player.sendMessage("§7Duration: §e90s §7— Press §eShift+F §7for your main ability");
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDERMAN_TELEPORT, 1.5f, 0.7f);
    }

    // ── PASSIVE APPLICATION ──────────────────────────────────────────────────────

    private void applyFormPassives(Player player, MobForm form) {
        switch (form) {
            case IRON_GOLEM -> {
                // +10 hearts (20 extra hp)
                plugin.getEssenceManager().setMaxHealth(player, 40.0);
                player.setHealth(40.0);
            }
            case CREEPER -> {
                // Frighten: cats and ocelots will flee - handled in tick
            }
            case BLAZE -> {
                // Fire/Lava immunity
                player.setFireTicks(0);
            }
            case ENDERMAN, SPIDER -> {}
        }
    }

    private void removeFormPassives(Player player, MobForm form) {
        if (form == MobForm.IRON_GOLEM) {
            plugin.getEssenceManager().setMaxHealth(player, 20.0);
            if (player.getHealth() > 20.0) player.setHealth(20.0);
        }
        player.removePotionEffect(PotionEffectType.NIGHT_VISION);
        player.removePotionEffect(PotionEffectType.RESISTANCE);
        player.removePotionEffect(PotionEffectType.SLOW_FALLING);
        player.removePotionEffect(PotionEffectType.FIRE_RESISTANCE);
    }

    // ── PASSIVE TICK ─────────────────────────────────────────────────────────────

    private void startPassiveTick() {
        new BukkitRunnable() {
            public void run() {
                for (Player player : plugin.getServer().getOnlinePlayers()) {
                    if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) continue;
                    MobForm form = SWM.getCurrentForm(player);
                    if (form == null) continue;
                    tickFormPassives(player, form);
                }
            }
        }.runTaskTimer(plugin, 10L, 10L);
    }

    private void tickFormPassives(Player player, MobForm form) {
        switch (form) {
            case ENDERMAN -> {
                // Night Vision
                applyEffect(player, PotionEffectType.NIGHT_VISION, 0);
                // Rain/water weakness - extra damage in rain
                if (player.getWorld().hasStorm() || player.isInWater()) {
                    if (!plugin.getEssenceManager().hasTag(player, "enderman_wet_warned")) {
                        player.sendMessage("§cYou are weakened by rain/water!");
                        plugin.getEssenceManager().setTag(player, "enderman_wet_warned");
                    }
                } else {
                    plugin.getEssenceManager().removeTag(player, "enderman_wet_warned");
                }
            }
            case IRON_GOLEM -> {
                // Resistance I
                applyEffect(player, PotionEffectType.RESISTANCE, 0);
            }
            case CREEPER -> {
                // Frighten nearby cats/ocelots
                for (Entity e : player.getNearbyEntities(8, 8, 8)) {
                    if (e instanceof Cat || e instanceof Ocelot) {
                        Vector flee = e.getLocation().toVector().subtract(player.getLocation().toVector()).normalize().multiply(1.0);
                        flee.setY(0.3);
                        e.setVelocity(flee);
                    }
                }
            }
            case BLAZE -> {
                // Fire/Lava immunity
                applyEffect(player, PotionEffectType.FIRE_RESISTANCE, 0);
                player.setFireTicks(0);
                // Rain/water weakness
                if (player.getWorld().hasStorm() || player.isInWater()) {
                    if (!plugin.getEssenceManager().hasTag(player, "blaze_wet_warned")) {
                        player.sendMessage("§cYou are weakened by rain/water!");
                        plugin.getEssenceManager().setTag(player, "blaze_wet_warned");
                    }
                } else {
                    plugin.getEssenceManager().removeTag(player, "blaze_wet_warned");
                }
            }
            case SPIDER -> {
                // No passive tick needed here — wall climb and hunter sense handled by events
            }
        }
    }

    private void applyEffect(Player p, PotionEffectType type, int amp) {
        if (!p.hasPotionEffect(type) || (p.getPotionEffect(type) != null && p.getPotionEffect(type).getDuration() < 30))
            p.addPotionEffect(new PotionEffect(type, 60, amp, false, false, false));
    }

    // ── FERAL STRIKE (Shift + F) ─────────────────────────────────────────────────

    @EventHandler
    public void onOffhandSwap(PlayerSwapHandItemsEvent event) {
        Player player = event.getPlayer();
        if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
        event.setCancelled(true);

        if (!player.isSneaking()) return; // only Shift+F triggers ability

        MobForm form = SWM.getCurrentForm(player);
        if (form == null) {
            player.sendMessage("§cYou are not transformed! Use §e/ea §cto transform first.");
            return;
        }

        long now = System.currentTimeMillis();
        Long last = feralStrikeCd.get(player.getUniqueId());
        if (last != null && now - last < 15_000L) {
            player.sendMessage("§cFeral Strike on cooldown! §e" + ((15000L - (now - last)) / 1000) + "s");
            return;
        }
        feralStrikeCd.put(player.getUniqueId(), now);
        doFeralStrike(player, form);
    }

    private void doFeralStrike(Player player, MobForm form) {
        switch (form) {
            case ENDERMAN -> doEndermanPearl(player);
            case IRON_GOLEM -> doSeismicToss(player);
            case CREEPER -> doGuidedBlast(player);
            case BLAZE -> doFireballVolley(player);
            case SPIDER -> doWebSnare(player);
        }
    }

    // ── ENDERMAN: 15s Pearl ──────────────────────────────────────────────────────
    private void doEndermanPearl(Player player) {
        EnderPearl pearl = player.launchProjectile(EnderPearl.class);
        player.sendMessage("§5Enderman Pearl!");
        // Pearl lasts 15s then teleports player to it
        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                ticks++;
                if (!pearl.isValid() || ticks > 15 * 20) { cancel(); return; }
                pearl.getWorld().spawnParticle(Particle.PORTAL, pearl.getLocation(), 3, 0.1, 0.1, 0.1, 0.01);
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    // ── IRON GOLEM: Seismic Toss ─────────────────────────────────────────────────
    private void doSeismicToss(Player player) {
        player.sendMessage("§7SEISMIC TOSS!");
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_IRON_GOLEM_ATTACK, 2.5f, 0.3f);
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 2.0f, 0.5f);
        
        int radius = 8;
        Location playerLoc = player.getLocation();
        
        // Massive stone/dust effect around impact
        for (double x = -radius; x <= radius; x += 2) {
            for (double z = -radius; z <= radius; z += 2) {
                double dist = Math.sqrt(x*x + z*z);
                if (dist < radius && dist > 1) {
                    Location blockLoc = playerLoc.clone().add(x, 0.5, z);
                    player.getWorld().spawnParticle(Particle.BLOCK, blockLoc, 40, 0.5, 0.5, 0.5, Material.STONE.createBlockData());
                    player.getWorld().spawnParticle(Particle.DUST_PILLAR, blockLoc, 15, Material.STONE.createBlockData());
                }
            }
        }
        
        // Shockwave rings
        for (double i = 0; i < 10; i += 0.5) {
            double angle = i * 36;
            double rad = Math.toRadians(angle);
            Location p = playerLoc.clone().add(Math.cos(rad) * i, 0.3, Math.sin(rad) * i);
            player.getWorld().spawnParticle(Particle.BLOCK, p, 25, 0.2, 0.2, 0.2, Material.STONE.createBlockData());
            player.getWorld().spawnParticle(Particle.EXPLOSION, p, 2, 0.1, 0.1, 0.1);
        }
        
        for (Entity e : player.getNearbyEntities(radius, radius, radius)) {
                if (e instanceof LivingEntity le && !(e instanceof Player p2 && plugin.getTrustManager().isTrusted(player, p2))) {
                applyTrueDamage(le, 10.0, player); // 5 hearts true damage
                Vector launch = e.getLocation().toVector().subtract(playerLoc.toVector()).normalize();
                // Allow a stronger upward launch
                launch.setY(1.2);
                le.setVelocity(launch.multiply(1.2));
                if (le instanceof Player p2) p2.sendMessage("§7§lYOU WERE LAUNCHED by Seismic Toss!");
                // Impact particles
                player.getWorld().spawnParticle(Particle.DUST_PILLAR, e.getLocation(), 30, 0.5, 0.5, 0.5, Material.STONE.createBlockData());
            }
        }
    }

    // ── CREEPER: Guided Blast ────────────────────────────────────────────────────
    private void doGuidedBlast(Player player) {
        player.sendMessage("§2GUIDED BLAST!");
        Location target = player.getTargetBlock(null, 15).getLocation().add(0.5, 1.0, 0.5);
        // Safe explosion — damages entities, no block damage
        player.getWorld().playSound(target, Sound.ENTITY_GENERIC_EXPLODE, 2.5f, 1.0f);
        player.getWorld().spawnParticle(Particle.EXPLOSION, target, 15, 2.0, 2.0, 2.0, 0.1);
        player.getWorld().spawnParticle(Particle.EXPLOSION_EMITTER, target, 5, 1.0, 1.0, 1.0);
        player.getWorld().spawnParticle(Particle.SMOKE, target, 40, 1.5, 1.5, 1.5, 0.1);
        player.getWorld().spawnParticle(Particle.FLAME, target, 30, 1.5, 1.5, 1.5, 0.15);
        
        for (Entity e : target.getWorld().getNearbyEntities(target, 5, 5, 5)) {
            if (e instanceof LivingEntity le && !(e instanceof Player p2 && plugin.getTrustManager().isTrusted(player, p2))) {
                applyTrueDamage(le, 10.0, player); // 5 hearts true damage
                // Knockback
                Vector dir = e.getLocation().toVector().subtract(target.toVector()).normalize();
                le.setVelocity(dir.multiply(2.0).setY(1.0));
            }
        }
    }

    // ── BLAZE: Fireball Volley ───────────────────────────────────────────────────
    private void doFireballVolley(Player player) {
        player.sendMessage("§6FIREBALL VOLLEY!");
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 2.0f, 1.0f);
        new BukkitRunnable() {
            int shot = 0;
            public void run() {
                if (shot >= 3) { cancel(); return; }
                Fireball fb = player.launchProjectile(Fireball.class);
                fb.setDirection(player.getLocation().getDirection().multiply(2.5));
                fb.setIsIncendiary(true);
                fb.setYield(0.5f); // Reduced yield for custom damage handling
                plugin.getEssenceManager().setTag(player, "fireball_uuid_" + fb.getUniqueId());
                // Sound and particles for each fireball
                player.getWorld().playSound(player.getLocation(), Sound.ENTITY_BLAZE_HURT, 1.5f, 1.2f);
                player.getWorld().spawnParticle(Particle.FLAME, fb.getLocation(), 20, 0.3, 0.3, 0.3, 0.1);
                player.getWorld().spawnParticle(Particle.LAVA, fb.getLocation(), 10, 0.2, 0.2, 0.2, 0.05);
                shot++;
            }
        }.runTaskTimer(plugin, 0L, 6L);
    }

    // ── SPIDER: Web Snare Projectile ─────────────────────────────────────────────
    private void doWebSnare(Player player) {
        player.sendMessage("§8WEB SNARE!");
        // Launch a snowball as proxy, on land place cobweb effect
        Snowball ball = player.launchProjectile(Snowball.class);
        plugin.getEssenceManager().setTag(player, "web_snare_active");
        player.getWorld().playSound(player.getLocation(), Sound.ENTITY_SPIDER_STEP, 1.5f, 1.0f);
        
        new BukkitRunnable() {
            int ticks = 0;
            public void run() {
                ticks++;
                if (!ball.isValid() || ticks > 60) {
                    plugin.getEssenceManager().removeTag(player, "web_snare_active");
                    cancel(); return;
                }
                ball.getWorld().spawnParticle(Particle.CLOUD, ball.getLocation(), 3, 0.2, 0.2, 0.2, 0.05);
                ball.getWorld().spawnParticle(Particle.BLOCK, ball.getLocation(), 2, 0.1, 0.1, 0.1, Material.COBWEB.createBlockData());
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    @EventHandler
    public void onProjectileHit(ProjectileHitEvent event) {
        // Handle Fireball Volley damage
        if (event.getEntity() instanceof Fireball fb) {
            if (!(fb.getShooter() instanceof Player player)) return;
            if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
            if (SWM.getCurrentForm(player) != MobForm.BLAZE) return;
            if (plugin.getEssenceManager().hasTag(player, "fireball_uuid_" + fb.getUniqueId())) {
                plugin.getEssenceManager().removeTag(player, "fireball_uuid_" + fb.getUniqueId());
                // Deal damage to nearby entities
                Location loc = fb.getLocation();
                for (Entity e : loc.getWorld().getNearbyEntities(loc, 3, 3, 3)) {
                    if (e == player) continue;
                    if (e instanceof Player p && plugin.getTrustManager().isTrusted(player, p)) continue;
                    if (e instanceof LivingEntity le) {
                        applyTrueDamage(le, 3.0, player); // 1.5 hearts per fireball
                        if (e instanceof Player p) p.sendMessage("§cHit by Fireball!");
                    }
                }
            }
            return;
        }
        
        // Handle Web Snare
        if (!(event.getEntity() instanceof Snowball ball)) return;
        if (!(ball.getShooter() instanceof Player player)) return;
        if (!plugin.getEssenceManager().hasTag(player, "web_snare_active")) return;

        plugin.getEssenceManager().removeTag(player, "web_snare_active");
        Location loc = ball.getLocation();

        // Place a temporary 3x3 of cobwebs centered at the impact location (if air)
        org.bukkit.World w = loc.getWorld();
        java.util.Map<Location, org.bukkit.block.BlockState> original = new java.util.HashMap<>();
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Location bpos = loc.clone().add(dx, 0, dz);
                org.bukkit.block.Block b = w.getBlockAt(bpos);
                original.put(bpos, b.getState());
                if (b.getType().isAir()) {
                    b.setType(Material.COBWEB);
                }
            }
        }

        // Apply slowness to nearby entities
        for (Entity e : loc.getWorld().getNearbyEntities(loc, 2, 2, 2)) {
            if (e instanceof Player p2 && plugin.getTrustManager().isTrusted(player, p2)) continue;
            if (e instanceof LivingEntity le) {
                le.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 20 * 5, 10));
                if (e instanceof Player p2) p2.sendMessage("§8Caught in a web!");
            }
        }
        loc.getWorld().spawnParticle(Particle.CLOUD, loc, 30, 1, 1, 1, 0.02);
        loc.getWorld().playSound(loc, Sound.BLOCK_COBWEB_PLACE, 1f, 1f);

        // Revert cobwebs after 5 seconds
        new BukkitRunnable() {
            public void run() {
                for (java.util.Map.Entry<Location, org.bukkit.block.BlockState> e : original.entrySet()) {
                    Location l = e.getKey();
                    org.bukkit.block.Block b = w.getBlockAt(l);
                    // Only remove cobwebs we placed
                    if (b.getType() == Material.COBWEB) {
                        e.getValue().update(true, false);
                    }
                }
            }
        }.runTaskLater(plugin, 20L * 5);
    }

    // ── COMBAT EVENTS ────────────────────────────────────────────────────────────

    @EventHandler
    public void onEntityDamage(EntityDamageByEntityEvent event) {
        if (!(event.getDamager() instanceof Player player)) return;
        if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
        MobForm form = SWM.getCurrentForm(player);
        if (form == null) return;

        Entity target = event.getEntity();
        boolean trusted = target instanceof Player tp && plugin.getTrustManager().isTrusted(player, tp);
        if (trusted) return;

        switch (form) {
            case BLAZE -> {
                // Heated Touch: ignite on hit
                if (target instanceof LivingEntity le) le.setFireTicks(60);
            }
            case SPIDER -> {
                // Venom: 25% Poison
                if (target instanceof LivingEntity le && new Random().nextInt(100) < 25) {
                    le.addPotionEffect(new PotionEffect(PotionEffectType.POISON, 20 * 5, 0));
                    player.sendMessage("§8Venom!");
                }
            }
            default -> {}
        }
    }

    // Enderman & Blaze weakness in rain/water
    @EventHandler
    public void onDamageReceived(EntityDamageEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
        MobForm form = SWM.getCurrentForm(player);
        if (form == null) return;

        if ((form == MobForm.ENDERMAN || form == MobForm.BLAZE)) {
            if (player.isInWater() || event.getCause() == EntityDamageEvent.DamageCause.DROWNING) {
                event.setDamage(event.getDamage() * 2.0); // double damage
            }
        }

        // Creeper: Blast Proof
        if (form == MobForm.CREEPER) {
            if (event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION ||
                event.getCause() == EntityDamageEvent.DamageCause.ENTITY_EXPLOSION) {
                event.setCancelled(true);
            }
        }

        // Iron Golem: 50% knockback resist handled by reducing velocity after hit
        if (form == MobForm.IRON_GOLEM) {
            new BukkitRunnable() {
                public void run() {
                    if (player.isOnline()) {
                        Vector vel = player.getVelocity();
                        vel.setX(vel.getX() * 0.5);
                        vel.setZ(vel.getZ() * 0.5);
                        player.setVelocity(vel);
                    }
                }
            }.runTaskLater(plugin, 1L);
        }
    }

    // Enderman: Arrow Dodge (50%)
    @EventHandler
    public void onProjectileDamage(EntityDamageByEntityEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;
        if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
        MobForm form = SWM.getCurrentForm(player);
        if (form != MobForm.ENDERMAN) return;
        if (!(event.getDamager() instanceof Arrow || event.getDamager() instanceof SpectralArrow)) return;

        if (new Random().nextInt(100) < 50) {
            event.setCancelled(true);
            player.sendMessage("§5Arrow Dodge!");
            player.getWorld().spawnParticle(Particle.PORTAL, player.getLocation(), 10, 0.3, 0.5, 0.3, 0.05);
        }
    }


    // Blaze: Thermal Hover — slow fall while sneaking/holding jump
    @EventHandler
    public void onPlayerToggleSneak(PlayerToggleSneakEvent event) {
        Player player = event.getPlayer();
        if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
        MobForm form = SWM.getCurrentForm(player);
        if (form != MobForm.BLAZE) return;

        if (event.isSneaking()) {
            player.addPotionEffect(new PotionEffect(PotionEffectType.SLOW_FALLING, 20 * 10, 0));
        }
    }

    // Spider: Wall Climb
    @EventHandler
    public void onPlayerMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        if (plugin.getEssenceManager().getEssence(player) != EssenceType.SKINWALKER) return;
        MobForm form = SWM.getCurrentForm(player);
        if (form != MobForm.SPIDER) return;

        // Check if player is against a wall and pressing forward (sneaking to climb)
        if (player.isSneaking() && isAgainstWall(player)) {
            Vector vel = player.getVelocity();
            vel.setY(0.2); // slow upward movement
            player.setVelocity(vel);
            player.getWorld().spawnParticle(Particle.CLOUD, player.getLocation(), 1, 0.1, 0.1, 0.1, 0.0);
        }
    }

    private boolean isAgainstWall(Player player) {
        Location loc = player.getLocation();
        for (int[] offset : new int[][]{{1,0},{-1,0},{0,1},{0,-1}}) {
            Block b = loc.clone().add(offset[0], 1, offset[1]).getBlock();
            if (b.getType().isSolid()) return true;
        }
        return false;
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

    // Spider: Hunter Sense — particles shown through walls in passive tick

    // ── HUD: show form timer in actionbar (appended to main HUD) ─────────────────
    public String getFormHudSuffix(Player player) {
        MobForm form = SWM.getCurrentForm(player);
        if (form == null) return "";
        long remaining = SWM.getRemainingFormMs(player);
        String secs = remaining >= 10000 ? String.format("%.0f", remaining/1000.0) : String.format("%.1f", remaining/1000.0);
        return " §8| " + form.getDisplayName() + " §7" + secs + "s";
    }
}
