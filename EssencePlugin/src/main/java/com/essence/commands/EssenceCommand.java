package com.essence.commands;

import com.essence.EssencePlugin;
import com.essence.models.EssenceType;
import com.essence.models.TrophyType;
import com.essence.utils.ItemFactory;
import org.bukkit.Bukkit;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.util.StringUtil;

import java.util.*;

public class EssenceCommand implements CommandExecutor, TabCompleter {

    private final EssencePlugin plugin;

    public EssenceCommand(EssencePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (args.length == 0) {
            sendHelp(sender);
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "ability", "ea" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§cPlayers only."); return true; }
                plugin.getServer().getPluginManager().callEvent(
                    new com.essence.events.UseAbilityEvent(player)
                );
            }
            case "trust" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§cPlayers only."); return true; }
                if (args.length < 2) { player.sendMessage("§cUsage: /essence trust <player>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { player.sendMessage("§cPlayer not found."); return true; }
                plugin.getTrustManager().trust(player, target);
                player.sendMessage("§aYou now trust §e" + target.getName() + "§a.");
                target.sendMessage("§e" + player.getName() + " §ahas added you to their trust list.");
            }
            case "untrust" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§cPlayers only."); return true; }
                if (args.length < 2) { player.sendMessage("§cUsage: /essence untrust <player>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { player.sendMessage("§cPlayer not found."); return true; }
                plugin.getTrustManager().untrust(player, target);
                player.sendMessage("§eYou have untrusted §c" + target.getName() + "§e.");
            }
            case "rituals" -> {
                if (!sender.hasPermission("essence.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length < 2) { sender.sendMessage("§cUsage: /essence rituals <true/false>"); return true; }
                boolean val = Boolean.parseBoolean(args[1]);
                plugin.getRitualManager().setRitualsEnabled(val);
                sender.sendMessage("§aRituals are now §e" + (val ? "OPEN" : "CLOSED") + "§a.");
                plugin.getServer().broadcastMessage("§6§lRITUALS §r" + (val ? "§aThe ritual crafting window is now OPEN!" : "§cThe ritual crafting window is now CLOSED."));
            }
            case "creature" -> {
                if (!sender.hasPermission("essence.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length < 3) { sender.sendMessage("§cUsage: /essence creature <player> <type>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { sender.sendMessage("§cPlayer not found."); return true; }
                try {
                    EssenceType type = EssenceType.valueOf(args[2].toUpperCase());
                    plugin.getEssenceManager().setEssence(target, type);
                    sender.sendMessage("§aGranted " + type.getDisplayName() + " §ato " + target.getName());
                } catch (IllegalArgumentException e) {
                    sender.sendMessage("§cInvalid essence type.");
                }
            }
            case "trophy" -> {
                if (!sender.hasPermission("essence.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length < 3) { sender.sendMessage("§cUsage: /essence trophy <player> <type>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { sender.sendMessage("§cPlayer not found."); return true; }
                try {
                    TrophyType type = TrophyType.valueOf(args[2].toUpperCase());
                    target.getInventory().addItem(ItemFactory.createTrophy(type));
                    sender.sendMessage("§aGave " + type.getDisplayName() + " §ato " + target.getName());
                } catch (IllegalArgumentException e) {
                    sender.sendMessage("§cInvalid trophy type.");
                }
            }
            case "reset" -> {
                if (!sender.hasPermission("essence.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length < 2) { sender.sendMessage("§cUsage: /essence reset <player>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { sender.sendMessage("§cPlayer not found."); return true; }
                plugin.getEssenceManager().removeEssence(target);
                sender.sendMessage("§aReset essence for " + target.getName());
                target.sendMessage("§cYour essence has been removed by an admin.");
            }
            case "info" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§cPlayers only."); return true; }
                EssenceType type = plugin.getEssenceManager().getEssence(player);
                if (type == null) { player.sendMessage("§cYou have no essence."); return true; }
                long cd = plugin.getEssenceManager().getRemainingCooldown(player);
                player.sendMessage("§6Your Essence: §e" + type.getDisplayName());
                player.sendMessage("§6Ability: §e" + type.getAbilityName());
                player.sendMessage("§6Cooldown: §e" + (cd > 0 ? (cd / 1000) + "s remaining" : "Ready!"));
            }
            case "withdraw" -> {
                if (!(sender instanceof Player player)) { sender.sendMessage("§cPlayers only."); return true; }
                EssenceType type = plugin.getEssenceManager().getEssence(player);
                if (type == null) { player.sendMessage("§cYou have no essence to withdraw."); return true; }
                plugin.getEssenceManager().removeEssence(player);
                player.getInventory().addItem(ItemFactory.createEssence(type));
                player.sendMessage("§aYou have withdrawn your §e" + type.getDisplayName() + "§a.");
            }
            case "blankcore" -> {
                if (!sender.hasPermission("essence.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length < 2) { sender.sendMessage("§cUsage: /essence blankcore <player>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { sender.sendMessage("§cPlayer not found."); return true; }
                target.getInventory().addItem(ItemFactory.createBlankCore());
                sender.sendMessage("§aGave Blank Core to " + target.getName());
            }
            case "creaturecore" -> {
                if (!sender.hasPermission("essence.admin")) { sender.sendMessage("§cNo permission."); return true; }
                if (args.length < 3) { sender.sendMessage("§cUsage: /essence creaturecore <player> <creature>"); return true; }
                Player target = Bukkit.getPlayer(args[1]);
                if (target == null) { sender.sendMessage("§cPlayer not found."); return true; }
                try {
                    EssenceType type = EssenceType.valueOf(args[2].toUpperCase());
                    target.getInventory().addItem(ItemFactory.createSpecificCore(type));
                    sender.sendMessage("§aGave " + type.getDisplayName() + " §aCore to " + target.getName());
                } catch (IllegalArgumentException e) {
                    sender.sendMessage("§cInvalid creature type.");
                }
            }
            default -> sendHelp(sender);
        }
        return true;
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage("§6§l=== ESSENCE COMMANDS ===");
        sender.sendMessage("§e/essence ability §7- Use your main ability (alias: /ea)");
        sender.sendMessage("§e/essence trust <player> §7- Trust an ally");
        sender.sendMessage("§e/essence info §7- View your current essence");
        sender.sendMessage("§e/essence withdraw §7- Withdraw your essence as an item");
        if (sender.hasPermission("essence.admin")) {
            sender.sendMessage("§c/essence rituals <true/false> §7- Toggle rituals");
            sender.sendMessage("§c/essence creature <player> <type> §7- Grant essence");
            sender.sendMessage("§c/essence creaturecore <player> <type> §7- Give creature core");
            sender.sendMessage("§c/essence trophy <player> <type> §7- Give trophy");
            sender.sendMessage("§c/essence reset <player> §7- Remove essence");
            sender.sendMessage("§c/essence blankcore <player> §7- Give blank core");
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command cmd, String alias, String[] args) {
        List<String> completions = new ArrayList<>();
        if (args.length == 1) {
            List<String> subs = new ArrayList<>(Arrays.asList("ability", "ea", "trust", "untrust", "info", "withdraw"));
            if (sender.hasPermission("essence.admin")) subs.addAll(Arrays.asList("rituals", "creature", "creaturecore", "trophy", "reset", "blankcore"));
            StringUtil.copyPartialMatches(args[0], subs, completions);
        } else if (args.length == 2) {
            switch (args[0].toLowerCase()) {
                case "trust", "untrust", "creature", "creaturecore", "trophy", "reset", "blankcore" ->
                    Bukkit.getOnlinePlayers().forEach(p -> completions.add(p.getName()));
                case "rituals" -> completions.addAll(Arrays.asList("true", "false"));
            }
        } else if (args.length == 3) {
            if (args[0].equalsIgnoreCase("creature") || args[0].equalsIgnoreCase("creaturecore")) {
                for (EssenceType t : EssenceType.values()) completions.add(t.name().toLowerCase());
            } else if (args[0].equalsIgnoreCase("trophy")) {
                for (TrophyType t : TrophyType.values()) completions.add(t.name().toLowerCase());
            }
        }
        return completions;
    }
}
