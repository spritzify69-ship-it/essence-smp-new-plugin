package com.essence.managers;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import org.bukkit.attribute.Attribute;
import org.bukkit.entity.Player;

import java.util.*;

public class EssenceManager {

    private final EssencePlugin plugin;
    private final Map<UUID, EssenceType> playerEssences = new HashMap<>();
    private final Map<UUID, Long> abilityCooldowns = new HashMap<>();
    private final Map<UUID, Long> secondaryCooldowns = new HashMap<>();
    private final Map<UUID, Set<String>> activeTags = new HashMap<>();

    public EssenceManager(EssencePlugin plugin) {
        this.plugin = plugin;
        com.essence.utils.ItemFactory.init(plugin);
    }

    public void setEssence(Player player, EssenceType type) {
        removeEssence(player);
        playerEssences.put(player.getUniqueId(), type);
        applyPassiveAttributes(player, type);
        player.sendMessage("§6§lESSENCE §r§eYou have received the " + type.getDisplayName() + "§e!");
    }

    public void removeEssence(Player player) {
        EssenceType old = playerEssences.remove(player.getUniqueId());
        if (old != null) {
            removePassiveAttributes(player, old);
            // Remove any active Skinwalker disguise
            com.essence.EssencePlugin.getInstance().getDisguiseManager().removeDisguise(player);
            com.essence.listeners.SkinwalkerListener.SWM.reset(player);
        }
        abilityCooldowns.remove(player.getUniqueId());
        secondaryCooldowns.remove(player.getUniqueId());
        activeTags.getOrDefault(player.getUniqueId(), new HashSet<>()).clear();
    }

    public EssenceType getEssence(Player player) {
        return playerEssences.get(player.getUniqueId());
    }

    public boolean hasEssence(Player player) {
        return playerEssences.containsKey(player.getUniqueId());
    }

    // --- Cooldown system ---
    public boolean isOnCooldown(Player player) {
        Long last = abilityCooldowns.get(player.getUniqueId());
        if (last == null) return false;
        EssenceType type = getEssence(player);
        if (type == null) return false;
        long cd = getMainCooldownMs(type);
        return System.currentTimeMillis() - last < cd;
    }

    public long getRemainingCooldown(Player player) {
        Long last = abilityCooldowns.get(player.getUniqueId());
        if (last == null) return 0;
        EssenceType type = getEssence(player);
        if (type == null) return 0;
        long cd = getMainCooldownMs(type);
        long remaining = cd - (System.currentTimeMillis() - last);
        return Math.max(0, remaining);
    }

    public void setCooldown(Player player) {
        abilityCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    public boolean isOnSecondaryCooldown(Player player, long ms) {
        Long last = secondaryCooldowns.get(player.getUniqueId());
        if (last == null) return false;
        return System.currentTimeMillis() - last < ms;
    }

    public void setSecondaryCooldown(Player player) {
        secondaryCooldowns.put(player.getUniqueId(), System.currentTimeMillis());
    }

    private long getMainCooldownMs(EssenceType type) {
        return switch (type) {
            case SKINWALKER -> 180000L;
            case VAMPIRE -> 90000L;
            case WEREWOLF -> 90000L;
            case REAPER -> 90000L;
            case PHOENIX -> 90000L;
            case DRAGON -> 90000L;
            case BANSHEE -> 90000L;
            case KRAKEN -> 90000L;
            case YETI -> 90000L;
            case GORGON -> 90000L;
            case TITAN -> 90000L;
            case SYLPH -> 90000L;
            case KITSUNE -> 90000L;
            case WITHER -> 90000L;
            case DRUID -> 90000L;
        };
    }

    // --- Active tags (e.g. "charging", "transformed", etc.) ---
    public void setTag(Player player, String tag) {
        activeTags.computeIfAbsent(player.getUniqueId(), k -> new HashSet<>()).add(tag);
    }

    public void removeTag(Player player, String tag) {
        activeTags.getOrDefault(player.getUniqueId(), new HashSet<>()).remove(tag);
    }

    public boolean hasTag(Player player, String tag) {
        return activeTags.getOrDefault(player.getUniqueId(), new HashSet<>()).contains(tag);
    }

    // --- Passive attribute application ---
    private void applyPassiveAttributes(Player player, EssenceType type) {
        switch (type) {
            case TITAN -> setMaxHealth(player, 30.0); // +5 hearts = +10 hp
            case YETI -> {} // handled by biome check in listener
            case VAMPIRE -> {}
            default -> {}
        }
    }

    private void removePassiveAttributes(Player player, EssenceType old) {
        if (old == EssenceType.TITAN) {
            setMaxHealth(player, 20.0);
        }
    }

    public void setMaxHealth(Player player, double hp) {
        var attr = player.getAttribute(Attribute.MAX_HEALTH);
        if (attr != null) {
            attr.setBaseValue(hp);
            if (player.getHealth() > hp) player.setHealth(hp);
        }
    }
}
