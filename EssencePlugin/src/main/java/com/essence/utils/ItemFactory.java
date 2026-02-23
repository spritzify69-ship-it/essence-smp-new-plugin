package com.essence.utils;

import com.essence.models.EssenceType;
import com.essence.models.TrophyType;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.List;

public class ItemFactory {

    private static NamespacedKey ESSENCE_KEY;
    private static NamespacedKey TROPHY_KEY;
    private static NamespacedKey BLANK_CORE_KEY;

    public static void init(JavaPlugin plugin) {
        ESSENCE_KEY = new NamespacedKey(plugin, "essence_type");
        TROPHY_KEY = new NamespacedKey(plugin, "trophy_type");
        BLANK_CORE_KEY = new NamespacedKey(plugin, "blank_core");
    }

    public static NamespacedKey getEssenceKey() { return ESSENCE_KEY; }
    public static NamespacedKey getTrophyKey() { return TROPHY_KEY; }
    public static NamespacedKey getBlankCoreKey() { return BLANK_CORE_KEY; }

    public static ItemStack createEssence(EssenceType type) {
        ItemStack item = new ItemStack(Material.NETHER_STAR);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(type.getDisplayName());
        meta.setCustomModelData(type.getCustomModelData());
        meta.setLore(List.of(
            "§7Main Ability: §e" + type.getAbilityName(),
            "§7Use §e/essence ability §7or §e/ea §7to activate",
            "§8[Divine Essence]"
        ));
        meta.getPersistentDataContainer().set(ESSENCE_KEY, PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createTrophy(TrophyType type) {
        ItemStack item = new ItemStack(Material.PAPER);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(type.getDisplayName());
        meta.setCustomModelData(type.getCustomModelData());
        meta.setLore(List.of(
            "§7Essence: §e" + type.getEssenceType().getDisplayName(),
            "§8[Soul Trophy]",
            "§7Combine with a Blank Core to craft a Specific Core"
        ));
        meta.getPersistentDataContainer().set(TROPHY_KEY, PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createBlankCore() {
        ItemStack item = new ItemStack(Material.ECHO_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§7Blank Core");
        meta.setCustomModelData(3001);
        meta.setLore(List.of(
            "§7Craft with Paper, 4 Netherite Scraps,",
            "§7and 4 Netherite Ingots in a 3x3 pattern",
            "§8[Blank Core]"
        ));
        meta.getPersistentDataContainer().set(BLANK_CORE_KEY, PersistentDataType.BOOLEAN, true);
        item.setItemMeta(meta);
        return item;
    }

    public static ItemStack createSpecificCore(EssenceType type) {
        ItemStack item = new ItemStack(Material.ECHO_SHARD);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName("§6Specific Core: " + type.getDisplayName());
        meta.setCustomModelData(3002 + type.ordinal());
        meta.setLore(List.of(
            "§7Bound to: §e" + type.getDisplayName(),
            "§7Use in the Ritual Crafting Table",
            "§8[Specific Core]",
            "§c§lCANNOT be placed in Ender Chests"
        ));
        meta.getPersistentDataContainer().set(ESSENCE_KEY, PersistentDataType.STRING, type.name());
        item.setItemMeta(meta);
        return item;
    }

    public static EssenceType getEssenceType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String val = item.getItemMeta().getPersistentDataContainer().get(ESSENCE_KEY, PersistentDataType.STRING);
        if (val == null) return null;
        try { return EssenceType.valueOf(val); } catch (Exception e) { return null; }
    }

    public static TrophyType getTrophyType(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        String val = item.getItemMeta().getPersistentDataContainer().get(TROPHY_KEY, PersistentDataType.STRING);
        if (val == null) return null;
        try { return TrophyType.valueOf(val); } catch (Exception e) { return null; }
    }

    public static boolean isBlankCore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(BLANK_CORE_KEY, PersistentDataType.BOOLEAN);
    }

    public static boolean isSpecificCore(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        if (!item.getType().equals(Material.ECHO_SHARD)) return false;
        return item.getItemMeta().getPersistentDataContainer().has(ESSENCE_KEY, PersistentDataType.STRING)
            && !item.getItemMeta().getPersistentDataContainer().has(BLANK_CORE_KEY, PersistentDataType.BOOLEAN);
    }

    public static boolean isEssenceItem(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        if (!item.getType().equals(Material.NETHER_STAR)) return false;
        return item.getItemMeta().getPersistentDataContainer().has(ESSENCE_KEY, PersistentDataType.STRING);
    }

    public static boolean isTrophy(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return false;
        return item.getItemMeta().getPersistentDataContainer().has(TROPHY_KEY, PersistentDataType.STRING);
    }
}
