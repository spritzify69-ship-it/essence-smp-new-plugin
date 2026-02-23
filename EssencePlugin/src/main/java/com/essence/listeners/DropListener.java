package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.models.TrophyType;
import com.essence.utils.ItemFactory;
import io.papermc.paper.world.MoonPhase;
import org.bukkit.*;
import org.bukkit.block.Biome;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.*;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

import java.util.Random;

public class DropListener implements Listener {

    private final EssencePlugin plugin;
    private final Random random = new Random();

    public DropListener(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onDeath(EntityDeathEvent event) {
        LivingEntity entity = event.getEntity();
        Player killer = entity.getKiller();
        if (killer == null) return;

        int lootingLevel = killer.getInventory().getItemInMainHand().getEnchantmentLevel(Enchantment.LOOTING);

        // Determine drop
        TrophyType trophy = null;
        double baseChance = 0;
        double lootingBonus = 0;

        if (entity instanceof WitherSkeleton) {
            trophy = TrophyType.VAMPIRE;
            baseChance = 2; lootingBonus = 8;
        } else if (entity instanceof Wolf) {
            // ONLY during full moons
            if (!isFullMoon(entity.getWorld())) return;
            trophy = TrophyType.WEREWOLF;
            baseChance = 5; lootingBonus = 20;
        } else if (entity instanceof Blaze || entity instanceof MagmaCube) {
            trophy = TrophyType.PHOENIX;
            baseChance = 2; lootingBonus = 8;
        } else if (entity instanceof Stray && isColdBiome(entity.getLocation().getBlock().getBiome())) {
            trophy = TrophyType.YETI;
            baseChance = 5; lootingBonus = 20;
        } else if (entity instanceof Fox && isTaigaBiome(entity.getLocation().getBlock().getBiome())) {
            trophy = TrophyType.KITSUNE;
            baseChance = 5; lootingBonus = 20;
        } else if (entity instanceof Sniffer) {
            trophy = TrophyType.DRUID;
            baseChance = 10; lootingBonus = 40;
        } else if (entity instanceof EnderDragon) {
            trophy = TrophyType.DRAGON;
            baseChance = 100; // 100% drop
        } else if (entity instanceof Evoker) {
            // Check if level 5 raid
            Raid raid = entity.getWorld().locateNearestRaid(entity.getLocation(), 100);
            if (raid != null && raid.getStatus() == Raid.RaidStatus.ONGOING && isWave5OrHigher(raid)) {
                trophy = TrophyType.SKINWALKER;
                baseChance = 100;
            }
        } else if (entity instanceof Warden) {
            trophy = TrophyType.BANSHEE;
            baseChance = 100;
        } else if (entity instanceof ElderGuardian) {
            trophy = TrophyType.KRAKEN;
            baseChance = 100;
        } else if (entity instanceof Wither) {
            trophy = TrophyType.WITHER;
            baseChance = 100;
        }

        if (trophy == null) return;

        double chance = lootingLevel >= 3 ? lootingBonus : baseChance + (lootingLevel * ((lootingBonus - baseChance) / 3.0));
        if (random.nextDouble() * 100 < chance) {
            event.getDrops().add(ItemFactory.createTrophy(trophy));
            killer.sendMessage("§6§l✦ TROPHY DROP! §r§eYou received: §e" + trophy.getDisplayName());
        }
    }

    private boolean isFullMoon(World world) {
        // Moon phase: FULL_MOON = full moon
        return world.getMoonPhase() == io.papermc.paper.world.MoonPhase.FULL_MOON;
    }

    private boolean isColdBiome(Biome biome) {
        String n = biome.name();
        return n.contains("ICE") || n.contains("SNOW") || n.contains("FROZEN") || n.contains("COLD") || n.contains("TUNDRA");
    }

    private boolean isTaigaBiome(Biome biome) {
        return biome.name().contains("TAIGA");
    }

    private boolean isWave5OrHigher(Raid raid) {
        // Wave 5 = final wave. getSpawnedGroups() returns spawned waves
        return raid.getSpawnedGroups() >= 4;
    }
}
