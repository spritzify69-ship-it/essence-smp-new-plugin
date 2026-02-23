package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.utils.ItemFactory;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.inventory.*;
import org.bukkit.inventory.ItemStack;

public class EnderChestListener implements Listener {

    private final EssencePlugin plugin;

    public EnderChestListener(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onInventoryClick(InventoryClickEvent event) {
        if (event.getInventory().getType() != InventoryType.ENDER_CHEST) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        ItemStack cursor = event.getCursor();
        ItemStack current = event.getCurrentItem();

        // Block specific cores, final essence items (but NOT trophies - they can be stored)
        if (isBlocked(cursor) || isBlocked(current)) {
            event.setCancelled(true);
            player.sendMessage("§c§lCANNOT §r§cplace this item in an Ender Chest!");
        }
    }

    @EventHandler
    public void onInventoryDrag(InventoryDragEvent event) {
        if (event.getInventory().getType() != InventoryType.ENDER_CHEST) return;
        if (!(event.getWhoClicked() instanceof Player player)) return;

        for (ItemStack item : event.getNewItems().values()) {
            if (isBlocked(item)) {
                event.setCancelled(true);
                player.sendMessage("§c§lCANNOT §r§cplace this item in an Ender Chest!");
                return;
            }
        }
    }

    private boolean isBlocked(ItemStack item) {
        if (item == null) return false;
        return ItemFactory.isSpecificCore(item) || ItemFactory.isEssenceItem(item);
    }
}
