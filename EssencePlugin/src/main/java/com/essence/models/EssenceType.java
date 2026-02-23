package com.essence.models;

public enum EssenceType {
    VAMPIRE(1001, "§4Vampire Essence", "§cBlood Siphon"),
    WEREWOLF(1002, "§6Werewolf Essence", "§6Primal Leap"),
    REAPER(1003, "§8Reaper Essence", "§7Soul Shackle"),
    PHOENIX(1004, "§ePhoenix Essence", "§eTalon Slice"),
    DRAGON(1005, "§5Dragon Essence", "§5Dragon Breath"),
    SKINWALKER(1006, "§2Skinwalker Essence", "§aFeral Strike"),
    BANSHEE(1007, "§bBanshee Essence", "§bSonic Scream"),
    KRAKEN(1008, "§9Kraken Essence", "§9Ink Cloud"),
    YETI(1009, "§fYeti Essence", "§fFrost Nova"),
    GORGON(1010, "§2Gorgon Essence", "§2Stone Gaze"),
    TITAN(1011, "§7Titan Essence", "§7Earthquake"),
    SYLPH(1012, "§3Sylph Essence", "§3Zephyr"),
    KITSUNE(1013, "§dKitsune Essence", "§dFox Fire"),
    WITHER(1014, "§0Wither Essence", "§0Wither Skull"),
    DRUID(1015, "§aDruid Essence", "§aRooted");

    private final int customModelData;
    private final String displayName;
    private final String abilityName;

    EssenceType(int customModelData, String displayName, String abilityName) {
        this.customModelData = customModelData;
        this.displayName = displayName;
        this.abilityName = abilityName;
    }

    public int getCustomModelData() { return customModelData; }
    public String getDisplayName() { return displayName; }
    public String getAbilityName() { return abilityName; }

    public static EssenceType fromModelData(int data) {
        for (EssenceType t : values()) if (t.customModelData == data) return t;
        return null;
    }
}
