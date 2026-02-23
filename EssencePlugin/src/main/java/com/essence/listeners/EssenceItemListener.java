package com.essence.listeners;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import com.essence.utils.ItemFactory;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class EssenceItemListener implements Listener {

    private final EssencePlugin plugin;

    public EssenceItemListener(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onEssenceClick(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        if (event.getAction().toString().contains("LEFT")) return; // Only allow right-click

        Player player = event.getPlayer();
        ItemStack item = player.getInventory().getItemInMainHand();

        // Check if item is an essence item
        if (ItemFactory.isEssenceItem(item)) {
            event.setCancelled(true);
            
            EssenceType essenceType = ItemFactory.getEssenceType(item);
            if (essenceType != null) {
                // Prevent swapping if player already has an essence
                if (plugin.getEssenceManager().hasEssence(player)) {
                    player.sendMessage("§cYou already have an essence equipped! Use /essence withdraw to remove it before equipping another.");
                    return;
                }

                // Set the essence on the player
                plugin.getEssenceManager().setEssence(player, essenceType);

                // Remove one from inventory
                if (item.getAmount() > 1) {
                    item.setAmount(item.getAmount() - 1);
                } else {
                    player.getInventory().setItemInMainHand(null);
                }

                player.sendMessage("§aEquipped §e" + essenceType.getDisplayName() + "§a!");
                player.sendMessage("§7Use §e/ea §7or §e/essence ability §7to activate your ability");
            }
        }
    }
}
