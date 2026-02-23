package com.essence.managers;

import org.bukkit.entity.Player;

import java.util.*;

public class SkinwalkerManager {

    public enum MobForm {
        ENDERMAN(
            "§5Enderman",
            "15s Pearl",
            "Arrow Dodge (50%)",
            "Night Vision",
            "Silk Touch mining",
            "§cWeak in rain/water"
        ),
        IRON_GOLEM(
            "§7Iron Golem",
            "Seismic Toss",
            "+10 hearts (Titan Health)",
            "50% Knockback Resist",
            "Resistance I (Plated Skin)",
            "§aNone"
        ),
        CREEPER(
            "§2Creeper",
            "Guided Blast",
            "Blast Proof (100% explosion immunity)",
            "Silent Step (no Sculk triggers)",
            "Frighten (Cats & Ocelots flee)",
            "§aNone"
        ),
        BLAZE(
            "§6Blaze",
            "Fireball Volley (3 fireballs)",
            "Fireborn (Fire/Lava immunity)",
            "Thermal Hover (slow fall while holding jump)",
            "Heated Touch (ignite on hit)",
            "§cWeak in rain/water"
        ),
        SPIDER(
            "§8Spider",
            "Web Snare projectile",
            "Wall Climb",
            "Venom (25% Poison on hit)",
            "Hunter Sense (see nameplates through walls 15b)",
            "§aNone"
        );

        private final String displayName, mainAbility, side1, side2, side3, weakness;

        MobForm(String dn, String ma, String s1, String s2, String s3, String w) {
            this.displayName = dn; this.mainAbility = ma;
            this.side1 = s1; this.side2 = s2; this.side3 = s3; this.weakness = w;
        }

        public String getDisplayName() { return displayName; }
        public String getMainAbility() { return mainAbility; }
        public String getSide1()       { return side1; }
        public String getSide2()       { return side2; }
        public String getSide3()       { return side3; }
        public String getWeakness()    { return weakness; }
    }

    private static final MobForm[] FORMS = MobForm.values();
    private static final Random RANDOM = new Random();

    private final Map<UUID, MobForm> activeForm  = new HashMap<>();
    private final Map<UUID, Long>    formExpiry   = new HashMap<>();

    public MobForm activateRandomForm(Player player) {
        MobForm form = FORMS[RANDOM.nextInt(FORMS.length)];
        activeForm.put(player.getUniqueId(), form);
        formExpiry.put(player.getUniqueId(), System.currentTimeMillis() + 90_000L);
        return form;
    }

    public boolean isTransformed(Player player) {
        Long expiry = formExpiry.get(player.getUniqueId());
        if (expiry == null) return false;
        if (System.currentTimeMillis() > expiry) {
            activeForm.remove(player.getUniqueId());
            formExpiry.remove(player.getUniqueId());
            return false;
        }
        return true;
    }

    public MobForm getCurrentForm(Player player) {
        if (!isTransformed(player)) return null;
        return activeForm.get(player.getUniqueId());
    }

    public long getRemainingFormMs(Player player) {
        Long expiry = formExpiry.get(player.getUniqueId());
        if (expiry == null) return 0;
        return Math.max(0, expiry - System.currentTimeMillis());
    }

    public void clearForm(Player player) {
        activeForm.remove(player.getUniqueId());
        formExpiry.remove(player.getUniqueId());
    }

    public void reset(Player player) { clearForm(player); }
}
