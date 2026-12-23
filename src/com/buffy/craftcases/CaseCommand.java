package com.buffy.craftcases;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;

public class CaseCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = Arrays.asList("list", "reload", "add", "edit", "give", "giveall");
    private static final int MAX_AMOUNT = 10000;

    private final CraftCases plugin;

    public CaseCommand(CraftCases plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage(plugin.msg("player-only"));
                return true;
            }
            if (!player.hasPermission("craftcases.use")) {
                player.sendMessage(plugin.msg("no-permission"));
                return true;
            }
            player.openInventory(plugin.getCaseManager().buildMenu(player));
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list":
                sender.sendMessage(plugin.msg("cases-list").replace("%cases%",
                        plugin.getCaseManager().getCaseListString()));
                return true;
            case "reload":
                if (!sender.hasPermission("craftcases.admin")) {
                    sender.sendMessage(plugin.msg("no-permission"));
                    return true;
                }
                plugin.reloadPlugin();
                sender.sendMessage(plugin.msg("reloaded").replace("%cases%",
                        plugin.getCaseManager().getCaseListString()));
                return true;
            case "add":
                return addReward(sender, args);
            case "edit":
                return editCase(sender, args);
            case "give":
                return giveKeys(sender, args, false);
            case "giveall":
                return giveKeys(sender, args, true);
            default:
                sender.sendMessage(plugin.msg("usage"));
                return true;
        }
    }

    private boolean addReward(CommandSender sender, String[] args) {
        if (!sender.hasPermission("craftcases.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.msg("add-usage"));
            return true;
        }
        Case c = plugin.getCaseManager().getCase(args[1]);
        if (c == null) {
            sender.sendMessage(plugin.msg("unknown-case")
                    .replace("%case%", args[1])
                    .replace("%cases%", plugin.getCaseManager().getCaseListString()));
            return true;
        }
        ItemStack hand = player.getInventory().getItemInMainHand();
        if (hand == null || hand.getType().isAir()) {
            sender.sendMessage(plugin.msg("no-item"));
            return true;
        }
        int weight = 10;
        if (args.length >= 3) {
            try {
                weight = Integer.parseInt(args[2]);
            } catch (NumberFormatException e) {
                weight = 0;
            }
            if (weight < 1) {
                sender.sendMessage(plugin.msg("bad-weight"));
                return true;
            }
        }
        String rewardId = plugin.getCaseManager().addItemReward(c, hand.clone(), weight);
        if (rewardId == null) {
            sender.sendMessage(plugin.msg("add-failed"));
            return true;
        }
        double chance = 0;
        Case updated = plugin.getCaseManager().getCase(c.getId());
        if (updated != null) {
            for (Reward reward : updated.getRewards()) {
                if (reward.getId().equals(rewardId)) {
                    chance = updated.chance(reward);
                    break;
                }
            }
        }
        sender.sendMessage(plugin.msg("reward-added")
                .replace("%reward%", rewardId)
                .replace("%case%", CraftCases.color(c.getDisplayName()))
                .replace("%weight%", String.valueOf(weight))
                .replace("%chance%", String.format(Locale.ROOT, "%.2f", chance)));
        return true;
    }

    private boolean editCase(CommandSender sender, String[] args) {
        if (!sender.hasPermission("craftcases.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return true;
        }
        if (!(sender instanceof Player player)) {
            sender.sendMessage(plugin.msg("player-only"));
            return true;
        }
        if (args.length < 2) {
            sender.sendMessage(plugin.msg("edit-usage"));
            return true;
        }
        Case c = plugin.getCaseManager().getCase(args[1]);
        if (c == null) {
            sender.sendMessage(plugin.msg("unknown-case")
                    .replace("%case%", args[1])
                    .replace("%cases%", plugin.getCaseManager().getCaseListString()));
            return true;
        }
        player.openInventory(plugin.getCaseManager().buildEditor(player, c));
        return true;
    }

    private boolean giveKeys(CommandSender sender, String[] args, boolean all) {
        if (!sender.hasPermission("craftcases.admin")) {
            sender.sendMessage(plugin.msg("no-permission"));
            return true;
        }
        if (all) {
            if (args.length < 2) {
                sender.sendMessage(plugin.msg("giveall-usage"));
                return true;
            }
            Case c = plugin.getCaseManager().getCase(args[1]);
            if (c == null) {
                sender.sendMessage(plugin.msg("unknown-case")
                        .replace("%case%", args[1])
                        .replace("%cases%", plugin.getCaseManager().getCaseListString()));
                return true;
            }
            int amount = 1;
            if (args.length >= 3) {
                amount = parseAmount(args[2]);
                if (amount < 1) {
                    sender.sendMessage(plugin.msg("bad-amount"));
                    return true;
                }
            }
            int count = 0;
            for (Player online : Bukkit.getOnlinePlayers()) {
                giveKey(online, c, amount);
                count++;
            }
            sender.sendMessage(plugin.msg("keyall")
                    .replace("%amount%", String.valueOf(amount))
                    .replace("%case%", CraftCases.color(c.getDisplayName()))
                    .replace("%players%", String.valueOf(count)));
            return true;
        }

        if (args.length < 3) {
            sender.sendMessage(plugin.msg("give-usage"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            sender.sendMessage(plugin.msg("player-not-found").replace("%player%", args[1]));
            return true;
        }
        Case c = plugin.getCaseManager().getCase(args[2]);
        if (c == null) {
            sender.sendMessage(plugin.msg("unknown-case")
                    .replace("%case%", args[2])
                    .replace("%cases%", plugin.getCaseManager().getCaseListString()));
            return true;
        }
        int amount = 1;
        if (args.length >= 4) {
            amount = parseAmount(args[3]);
            if (amount < 1) {
                sender.sendMessage(plugin.msg("bad-amount"));
                return true;
            }
        }
        giveKey(target, c, amount);
        sender.sendMessage(plugin.msg("key-given")
                .replace("%case%", CraftCases.color(c.getDisplayName()))
                .replace("%player%", target.getName())
                .replace("%amount%", String.valueOf(amount)));
        return true;
    }

    private void giveKey(Player target, Case c, int amount) {
        plugin.getCaseManager().giveKey(target, c, amount);
        target.sendMessage(plugin.msg("key-received")
                .replace("%case%", CraftCases.color(c.getDisplayName()))
                .replace("%amount%", String.valueOf(amount)));
    }

    private int parseAmount(String raw) {
        try {
            int value = Integer.parseInt(raw.trim());
            if (value < 1 || value > MAX_AMOUNT) {
                return -1;
            }
            return value;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        List<String> result = new ArrayList<>();
        if (args.length == 1) {
            String lower = args[0] == null ? "" : args[0].toLowerCase(Locale.ROOT);
            for (String option : SUBCOMMANDS) {
                if (option.startsWith(lower)) {
                    result.add(option);
                }
            }
        } else if (args.length == 2) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if ("give".equals(sub)) {
                String lower = args[1] == null ? "" : args[1].toLowerCase(Locale.ROOT);
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (online.getName().toLowerCase(Locale.ROOT).startsWith(lower)) {
                        result.add(online.getName());
                    }
                }
            } else if ("add".equals(sub) || "edit".equals(sub) || "giveall".equals(sub)) {
                String lower = args[1] == null ? "" : args[1].toLowerCase(Locale.ROOT);
                for (String id : plugin.getCaseManager().getCaseIds()) {
                    if (id.startsWith(lower)) {
                        result.add(id);
                    }
                }
            }
        } else if (args.length == 3) {
            String sub = args[0].toLowerCase(Locale.ROOT);
            if ("give".equals(sub)) {
                String lower = args[2] == null ? "" : args[2].toLowerCase(Locale.ROOT);
                for (String id : plugin.getCaseManager().getCaseIds()) {
                    if (id.startsWith(lower)) {
                        result.add(id);
                    }
                }
            } else if ("giveall".equals(sub)) {
                for (String option : Arrays.asList("1", "5", "10")) {
                    if (option.startsWith(args[2] == null ? "" : args[2])) {
                        result.add(option);
                    }
                }
            }
        } else if (args.length == 4 && "give".equalsIgnoreCase(args[0])) {
            for (String option : Arrays.asList("1", "5", "10")) {
                if (option.startsWith(args[3] == null ? "" : args[3])) {
                    result.add(option);
                }
            }
        }
        return result;
    }
}
