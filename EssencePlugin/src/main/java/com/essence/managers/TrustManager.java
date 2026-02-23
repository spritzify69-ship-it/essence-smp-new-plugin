package com.essence.managers;

import org.bukkit.entity.Player;

import java.util.*;

public class TrustManager {

    private final Map<UUID, Set<UUID>> trustedMap = new HashMap<>();

    public TrustManager(com.essence.EssencePlugin plugin) {}

    public void trust(Player owner, Player target) {
        trustedMap.computeIfAbsent(owner.getUniqueId(), k -> new HashSet<>()).add(target.getUniqueId());
    }

    public void untrust(Player owner, Player target) {
        trustedMap.getOrDefault(owner.getUniqueId(), new HashSet<>()).remove(target.getUniqueId());
    }

    public boolean isTrusted(Player owner, Player target) {
        if (owner.getUniqueId().equals(target.getUniqueId())) return true;
        return trustedMap.getOrDefault(owner.getUniqueId(), new HashSet<>()).contains(target.getUniqueId());
    }

    public Set<UUID> getTrusted(Player owner) {
        return trustedMap.getOrDefault(owner.getUniqueId(), new HashSet<>());
    }

    public int getTrustedNearby(Player owner, double radius) {
        int count = 0;
        for (Player nearby : owner.getWorld().getPlayers()) {
            if (nearby.equals(owner)) continue;
            if (nearby.getLocation().distanceSquared(owner.getLocation()) <= radius * radius) {
                if (isTrusted(owner, nearby)) count++;
            }
        }
        return count;
    }
}
