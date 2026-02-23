package com.essence.models;

public enum TrophyType {
    VAMPIRE(2001, "§4Ancient Blood Vial"),
    WEREWOLF(2002, "§6Alpha Wolf Fang"),
    REAPER(2003, "§8Soul Bound Blade"),
    PHOENIX(2004, "§eEverburning Feather"),
    DRAGON(2005, "§5Crystallised Dragon Head"),
    SKINWALKER(2006, "§2Shifting Totem"),
    BANSHEE(2007, "§bWarden Heart"),
    KRAKEN(2008, "§9Depth Dweller Eye"),
    YETI(2009, "§fFrozen Mammoth Tusk"),
    GORGON(2010, "§2Petrified Scale"),
    TITAN(2011, "§7Bedrock Shard"),
    SYLPH(2012, "§3Gale Membrane"),
    KITSUNE(2013, "§dSpirit Fox Tail"),
    WITHER(2014, "§0Fragment of Star"),
    DRUID(2015, "§aHeart of Forest");

    private final int customModelData;
    private final String displayName;

    TrophyType(int customModelData, String displayName) {
        this.customModelData = customModelData;
        this.displayName = displayName;
    }

    public int getCustomModelData() { return customModelData; }
    public String getDisplayName() { return displayName; }
    public EssenceType getEssenceType() { return EssenceType.values()[ordinal()]; }

    public static TrophyType fromModelData(int data) {
        for (TrophyType t : values()) if (t.customModelData == data) return t;
        return null;
    }
}
