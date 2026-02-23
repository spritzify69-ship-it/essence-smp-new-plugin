package com.essence;

import com.essence.commands.EssenceCommand;
import com.essence.listeners.*;
import com.essence.managers.EssenceManager;
import com.essence.managers.RitualManager;
import com.essence.managers.TrustManager;
import com.essence.models.EssenceType;
import com.essence.models.TrophyType;
import com.essence.utils.ItemFactory;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.RecipeChoice;
import org.bukkit.inventory.ShapelessRecipe;
import org.bukkit.plugin.java.JavaPlugin;

public class EssencePlugin extends JavaPlugin {

    private static EssencePlugin instance;
    private boolean ritualsEnabled = true;
    private EssenceManager essenceManager;
    private RitualManager ritualManager;
    private TrustManager trustManager;
    private com.essence.managers.DisguiseManager disguiseManager;

    @Override
    public void onEnable() {
        instance = this;
        saveDefaultConfig();

        essenceManager = new EssenceManager(this);
        ritualManager = new RitualManager(this);
        trustManager = new TrustManager(this);
        disguiseManager = new com.essence.managers.DisguiseManager(this);

        ItemFactory.init(this);
        registerCraftingRecipes();

        getCommand("essence").setExecutor(new EssenceCommand(this));
        getCommand("essence").setTabCompleter(new EssenceCommand(this));

        AbilityListener abilityListener = new AbilityListener(this);
        SkinwalkerListener skinwalkerListener = new SkinwalkerListener(this);
        abilityListener.setSkinwalkerListener(skinwalkerListener);
        getServer().getPluginManager().registerEvents(abilityListener, this);
        getServer().getPluginManager().registerEvents(new CombatListener(this), this);
        getServer().getPluginManager().registerEvents(new DropListener(this), this);
        getServer().getPluginManager().registerEvents(new RitualListener(this), this);
        getServer().getPluginManager().registerEvents(skinwalkerListener, this);
        getServer().getPluginManager().registerEvents(new PassiveListener(this), this);
        getServer().getPluginManager().registerEvents(new EnderChestListener(this), this);
        getServer().getPluginManager().registerEvents(new EssenceItemListener(this), this);

        // HUD system - actionbar icon + cooldown display
        new com.essence.listeners.HudListener(this);

        getLogger().info("EssencePlugin enabled! 15 Divine Essences loaded.");
    }

    private void registerCraftingRecipes() {
        // 1. ADD THE BLANK CORE RECIPE (Netherite + Paper)
        NamespacedKey blankKey = new NamespacedKey(this, "blank_core");
        org.bukkit.inventory.ShapedRecipe blankRecipe = new org.bukkit.inventory.ShapedRecipe(blankKey, ItemFactory.createBlankCore());
        blankRecipe.shape("SIS", "IPI", "SIS");
        blankRecipe.setIngredient('S', org.bukkit.Material.NETHERITE_SCRAP);
        blankRecipe.setIngredient('I', org.bukkit.Material.NETHERITE_INGOT);
        blankRecipe.setIngredient('P', org.bukkit.Material.PAPER);
        Bukkit.addRecipe(blankRecipe);

        for (EssenceType type : EssenceType.values()) {
            try {
                TrophyType trophyType = TrophyType.valueOf(type.name());
                
                // 2. SPECIFIC CORE (Existing Code)
                NamespacedKey coreKey = new NamespacedKey(this, "core_" + type.name().toLowerCase());
                ShapelessRecipe coreRecipe = new ShapelessRecipe(coreKey, ItemFactory.createSpecificCore(type));
                coreRecipe.addIngredient(new RecipeChoice.ExactChoice(ItemFactory.createBlankCore()));
                coreRecipe.addIngredient(new RecipeChoice.ExactChoice(ItemFactory.createTrophy(trophyType)));
                Bukkit.addRecipe(coreRecipe);

                // 3. ADD THE FINAL RITUAL RECIPE (Specific Core + Diamonds/Netherite)
                NamespacedKey ritualKey = new NamespacedKey(this, "ritual_" + type.name().toLowerCase());
                org.bukkit.inventory.ShapedRecipe ritualRecipe = new org.bukkit.inventory.ShapedRecipe(ritualKey, ItemFactory.createSpecificCore(type)); 
                ritualRecipe.shape("DND", "NCN", "DND");
                ritualRecipe.setIngredient('C', new RecipeChoice.ExactChoice(ItemFactory.createSpecificCore(type)));
                ritualRecipe.setIngredient('D', org.bukkit.Material.DIAMOND_BLOCK);
                ritualRecipe.setIngredient('N', org.bukkit.Material.NETHERITE_INGOT);
                Bukkit.addRecipe(ritualRecipe);

            } catch (IllegalArgumentException e) {
                getLogger().warning("Failed to register recipe for " + type.name());
            }
        }
        getLogger().info("Successfully registered Blank Core, Specific Cores, and Rituals.");
    }

    @Override
    public void onDisable() {
        if (ritualManager != null) ritualManager.cancelAll();
        getLogger().info("EssencePlugin disabled.");
    }

    public static EssencePlugin getInstance() { return instance; }
    public EssenceManager getEssenceManager() { return essenceManager; }
    public RitualManager getRitualManager() { return ritualManager; }
    public TrustManager getTrustManager() { return trustManager; }
    public com.essence.managers.DisguiseManager getDisguiseManager() { return disguiseManager; }


    public boolean areRitualsEnabled() { return ritualsEnabled; }
    public void setRitualsEnabled(boolean enabled) { this.ritualsEnabled = enabled; }

}
