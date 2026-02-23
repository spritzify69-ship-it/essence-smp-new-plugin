package com.essence.listeners;

import org.bukkit.Material;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

class EssenceCraftListener implements Listener {

    @EventHandler
    public void onPrepareCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result == null || result.getType() != Material.PAPER || !result.hasItemMeta()) return;

        ItemMeta resultMeta = result.getItemMeta();
        if (!resultMeta.hasCustomModelData()) return;

        int resultCMD = resultMeta.getCustomModelData();
        ItemStack[] matrix = event.getInventory().getMatrix();

        // 1. Safety for Specific Cores (CMD 1001-1015)
        // These MUST use a Blank Core (CMD 1000) in the middle slot
        if (resultCMD >= 1001 && resultCMD <= 1015) {
            ItemStack center = matrix[4]; // Middle slot of 3x3
            if (!isCorrectPaper(center, 1000)) {
                event.getInventory().setResult(null);
            }
        }

        // 2. Safety for Rituals (CMD 6001-6015)
        // These MUST use the Specific Core (CMD 1001-1015) in the middle
        if (resultCMD >= 6001 && resultCMD <= 6015) {
            ItemStack center = matrix[4];
            int requiredCoreCMD = resultCMD - 5000;
            if (!isCorrectPaper(center, requiredCoreCMD)) {
                event.getInventory().setResult(null);
            }
        }
    }

    private boolean isCorrectPaper(ItemStack item, int requiredCMD) {
        if (item == null || item.getType() != Material.PAPER || !item.hasItemMeta()) return false;
        ItemMeta meta = item.getItemMeta();
        return meta.hasCustomModelData() && meta.getCustomModelData() == requiredCMD;
    }
}
