package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import com.essence.models.TrophyType;
import com.essence.utils.ItemFactory;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.ItemStack;

import java.util.*;

public class RitualListener implements Listener {

    private final EssencePlugin plugin;
    // Track which crafting view is a "ritual" table for a player
    private final Map<UUID, Location> openRitualTables = new HashMap<>();

    public RitualListener(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    // ==================== CRAFTING TABLE INTERACTION ====================

    @EventHandler
    public void onCraftingClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getInventory().getType() != InventoryType.WORKBENCH) return;

        // Listen for Blank Core + Trophy combo = Specific Core
        // Check result slot click
        if (event.getSlotType() == InventoryType.SlotType.RESULT) {
            handleSpecificCoreCraft(event, player);
            return;
        }
    }

    private void handleSpecificCoreCraft(InventoryClickEvent event, Player player) {
        // Check for Blank Core + Trophy in crafting grid
        var inv = event.getInventory();
        boolean hasBlankCore = false;
        TrophyType foundTrophy = null;
        int itemCount = 0;

        for (int i = 1; i <= 9; i++) {
            ItemStack item = inv.getItem(i);
            if (item == null || item.getType() == org.bukkit.Material.AIR) continue;
            itemCount++;
            if (ItemFactory.isBlankCore(item)) hasBlankCore = true;
            TrophyType t = ItemFactory.getTrophyType(item);
            if (t != null) foundTrophy = t;
        }

        if (hasBlankCore && foundTrophy != null && itemCount == 2) {
            event.setCancelled(true);
            EssenceType essenceType = foundTrophy.getEssenceType();
            ItemStack specificCore = ItemFactory.createSpecificCore(essenceType);

            // Remove ingredients
            for (int i = 1; i <= 9; i++) {
                ItemStack item = inv.getItem(i);
                if (item == null) continue;
                if (ItemFactory.isBlankCore(item) || ItemFactory.getTrophyType(item) != null) {
                    inv.setItem(i, null);
                }
            }
            player.getInventory().addItem(specificCore);
            player.sendMessage("§6Specific Core crafted! §e" + essenceType.getDisplayName());
        }
    }

    // ==================== RITUAL RESULT CLICK (STARTS RITUAL) ====================

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        if (event.getInventory().getType() != InventoryType.WORKBENCH) return;
        if (event.getSlotType() != InventoryType.SlotType.RESULT) return;
        if (!plugin.getRitualManager().isRitualsEnabled()) return;
        if (plugin.getRitualManager().hasActiveRitual(player)) return;

        ItemStack clicked = event.getCurrentItem();
        if (clicked == null) return;

        // Check if it's an Essence Item (started by crafting recipe)
        EssenceType essenceType = ItemFactory.getEssenceType(clicked);
        if (essenceType != null && ItemFactory.isEssenceItem(clicked)) {
            // This is the essence from the crafting recipe - start ritual instead
            event.setCancelled(true);

            // Find crafting table location
            Location tableLoc = player.getTargetBlock(null, 5).getLocation();

            // Consume ingredients from crafting grid
            org.bukkit.inventory.CraftingInventory craftInv = (org.bukkit.inventory.CraftingInventory) event.getInventory();
            ItemStack[] matrix = craftInv.getMatrix();
            for (int i = 0; i < 9; i++) {
                ItemStack item = matrix[i];
                if (item != null && (item.getType() == Material.DIAMOND_BLOCK || 
                    item.getType() == Material.NETHERITE_INGOT || 
                    ItemFactory.isSpecificCore(item))) {
                    craftInv.setItem(i, null);
                }
            }

            player.sendMessage("§6§lRITUAL STARTED! §r§eThe essence crafting has begun. Check your ritual status with §e/essence ritual status");

            // Start ritual
            plugin.getRitualManager().startRitual(player, essenceType, tableLoc);
            return;
        }

        // Old behavior: Check result contains a Specific Core (for backwards compatibility)
        if (ItemFactory.isSpecificCore(clicked)) {
            EssenceType type = ItemFactory.getEssenceType(clicked);
            if (type == null) return;

            event.setCancelled(true);

            // Find crafting table location
            Location tableLoc = player.getTargetBlock(null, 5).getLocation();

            // Consume ingredients (specific core from result)
            event.getInventory().setItem(0, null);

            // Start ritual
            plugin.getRitualManager().startRitual(player, type, tableLoc);
        }
    }

    // ==================== BLANK CORE RECIPE (CRAFTING) ====================
    // Blank Core = 4 Netherite Scraps + 1 Nether Star
    @EventHandler
    public void onPrepare(PrepareItemCraftEvent event) {
        if (!(event.getView().getPlayer() instanceof Player player)) return;
        var inv = event.getInventory();

        // BLANK CORE: Paper + 4 Netherite Scraps + 4 Netherite Ingots
        int scraps = 0;
        int ingots = 0;
        boolean hasPaper = false;
        int totalItems = 0;

        for (ItemStack item : inv.getMatrix()) {
            if (item == null || item.getType() == Material.AIR) continue;
            totalItems++;
            if (item.getType() == Material.NETHERITE_SCRAP) scraps++;
            else if (item.getType() == Material.NETHERITE_INGOT) ingots++;
            else if (item.getType() == Material.PAPER) hasPaper = true;
        }

        if (hasPaper && scraps == 4 && ingots == 4 && totalItems == 9) {
            inv.setResult(ItemFactory.createBlankCore());
            return;
        }

        // ESSENCE ITEM: Diamond Block/Netherite Ingot pattern with Specific Core
        // Pattern: D N D
        //          N C N
        //          D N D
        ItemStack[] matrix = inv.getMatrix();
        if (matrix.length == 9) {
            int diamondBlocks = 0;
            int netheriteIngots = 0;
            ItemStack specificCore = null;
            int totalCraftItems = 0;

            for (int i = 0; i < 9; i++) {
                ItemStack item = matrix[i];
                if (item == null || item.getType() == Material.AIR) continue;
                totalCraftItems++;

                if (item.getType() == Material.DIAMOND_BLOCK) {
                    diamondBlocks++;
                } else if (item.getType() == Material.NETHERITE_INGOT) {
                    netheriteIngots++;
                } else if (ItemFactory.isSpecificCore(item)) {
                    specificCore = item;
                }
            }

            // Recipe requires: 4 diamond blocks, 4 netherite ingots, 1 specific core
            if (diamondBlocks == 4 && netheriteIngots == 4 && specificCore != null && totalCraftItems == 9) {
                // Verify the pattern (corners = diamond, sides = netherite, center = core)
                boolean validPattern = isEssenceCraftPattern(matrix);
                if (validPattern) {
                    EssenceType essenceType = ItemFactory.getEssenceType(specificCore);
                    if (essenceType != null) {
                        inv.setResult(ItemFactory.createEssence(essenceType));
                    }
                }
            }
        }
    }

    private boolean isEssenceCraftPattern(ItemStack[] matrix) {
        // Pattern validation for 3x3 grid:
        // 0 1 2     D N D
        // 3 4 5  -> N C N
        // 6 7 8     D N D
        int[] corners = {0, 2, 6, 8};
        int[] sides = {1, 3, 5, 7};
        int center = 4;

        // Check corners are all diamond blocks
        for (int i : corners) {
            if (matrix[i] == null || matrix[i].getType() != Material.DIAMOND_BLOCK) return false;
        }

        // Check sides are all netherite ingots
        for (int i : sides) {
            if (matrix[i] == null || matrix[i].getType() != Material.NETHERITE_INGOT) return false;
        }

        // Check center is specific core
        return matrix[center] != null && ItemFactory.isSpecificCore(matrix[center]);
    }
}
