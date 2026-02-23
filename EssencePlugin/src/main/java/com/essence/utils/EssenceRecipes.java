package com.essence.utils;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import com.essence.models.TrophyType;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.ShapelessRecipe;

public class EssenceRecipes {

    public static void register(EssencePlugin plugin) {
        // 1. REGISTER THE BLANK CORE (4 Scraps + 4 Ingots + 1 Paper)
        NamespacedKey blankKey = new NamespacedKey(plugin, "blank_essence_core");
        ShapedRecipe blankRecipe = new ShapedRecipe(blankKey, ItemFactory.createBlankCore());
        blankRecipe.shape("SIS", "IPI", "SIS");
        blankRecipe.setIngredient('S', Material.NETHERITE_SCRAP);
        blankRecipe.setIngredient('I', Material.NETHERITE_INGOT);
        blankRecipe.setIngredient('P', Material.PAPER);
        Bukkit.addRecipe(blankRecipe);

        // 2. REGISTER THE 15 CORES & 15 RITUALS
        for (EssenceType type : EssenceType.values()) {
            try {
                // A. THE SPECIFIC CORE (Blank Core + Trophy)
                TrophyType trophyType = TrophyType.valueOf(type.name());
                NamespacedKey coreKey = new NamespacedKey(plugin, "core_" + type.name().toLowerCase());
                ShapelessRecipe coreRecipe = new ShapelessRecipe(coreKey, ItemFactory.createSpecificCore(type));
                coreRecipe.addIngredient(new RecipeChoice.ExactChoice(ItemFactory.createBlankCore()));
                coreRecipe.addIngredient(new RecipeChoice.ExactChoice(ItemFactory.createTrophy(trophyType)));
                Bukkit.addRecipe(coreRecipe);

                // B. THE FINAL RITUAL (Specific Core + Expensive Items)
                // This recipe triggers the 15-minute Boss Bar in RitualListener
                NamespacedKey ritualKey = new NamespacedKey(plugin, "ritual_" + type.name().toLowerCase());
                ShapedRecipe ritualRecipe = new ShapedRecipe(ritualKey, ItemFactory.createSpecificCore(type)); 
                ritualRecipe.shape("DND", "NCN", "DND");
                ritualRecipe.setIngredient('C', new RecipeChoice.ExactChoice(ItemFactory.createSpecificCore(type)));
                ritualRecipe.setIngredient('D', Material.DIAMOND_BLOCK);
                ritualRecipe.setIngredient('N', Material.NETHERITE_INGOT);
                Bukkit.addRecipe(ritualRecipe);

            } catch (Exception e) {
                plugin.getLogger().warning("Could not register recipe for: " + type.name());
            }
        }
    }
}
