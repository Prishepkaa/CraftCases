package com.buffy.craftcases;

import java.util.Locale;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class CaseListener implements Listener {

    private final CraftCases plugin;

    public CaseListener(CraftCases plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getInventory().getHolder() instanceof GuiHolder holder)) {
            return;
        }
        if (holder.getKind() == GuiHolder.Kind.EDITOR) {
            handleEditor(event, holder);
            return;
        }
        event.setCancelled(true);
        if (holder.getKind() != GuiHolder.Kind.MENU) {
            return;
        }
        if (!(event.getWhoClicked() instanceof Player player)) {
            return;
        }
        String caseId = holder.getSlotToCase().get(event.getRawSlot());
        if (caseId == null) {
            return;
        }
        Case c = plugin.getCaseManager().getCase(caseId);
        if (c == null) {
            return;
        }
        if (event.isRightClick()) {
            player.openInventory(plugin.getCaseManager().buildPreview(player, c));
        } else if (event.isLeftClick()) {
            if (!player.hasPermission("craftcases.use")) {
                player.sendMessage(plugin.msg("no-permission"));
                player.closeInventory();
                return;
            }
            plugin.getCaseManager().startRoulette(player, c);
        }
    }

    private void handleEditor(InventoryClickEvent event, GuiHolder holder) {
        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }
        Inventory top = event.getInventory();
        int raw = event.getRawSlot();
        if (raw >= top.getSize()) {
            if (event.isShiftClick()) {
                event.setCancelled(true);
            }
            return;
        }
        event.setCancelled(true);
        String caseId = holder.getCaseId();
        Case c = plugin.getCaseManager().getCase(caseId);
        if (c == null) {
            player.closeInventory();
            return;
        }

        String rewardId = holder.getSlotToReward().get(raw);
        if (rewardId != null) {
            Reward reward = findReward(c, rewardId);
            if (reward == null) {
                return;
            }
            if (event.isRightClick() && event.isShiftClick()) {
                if (plugin.getCaseManager().removeReward(c, rewardId)) {
                    player.sendMessage(plugin.msg("editor-removed")
                            .replace("%reward%", CraftCases.color(reward.getName()))
                            .replace("%case%", CraftCases.color(c.getDisplayName())));
                    reopen(player, caseId);
                }
            } else if (event.isRightClick()) {
                changeWeight(player, c, reward, reward.getWeight() - 5);
            } else if (event.isLeftClick()) {
                changeWeight(player, c, reward, reward.getWeight() + 5);
            }
            return;
        }

        ItemStack clicked = top.getItem(raw);
        ItemStack cursor = event.getCursor();
        if (isPlaceable(clicked) && cursor != null && !cursor.getType().isAir()) {
            String id = plugin.getCaseManager().addItemReward(c, cursor.clone(), 10);
            if (id == null) {
                player.sendMessage(plugin.msg("add-failed"));
                return;
            }
            Case updated = plugin.getCaseManager().getCase(caseId);
            double chance = 0;
            if (updated != null) {
                Reward added = findReward(updated, id);
                if (added != null) {
                    chance = updated.chance(added);
                }
            }
            player.sendMessage(plugin.msg("reward-added")
                    .replace("%reward%", id)
                    .replace("%case%", CraftCases.color(c.getDisplayName()))
                    .replace("%weight%", "10")
                    .replace("%chance%", String.format(Locale.ROOT, "%.2f", chance)));
            reopen(player, caseId);
        }
    }

    private void changeWeight(Player player, Case c, Reward reward, int weight) {
        int clamped = Math.max(1, weight);
        if (!plugin.getCaseManager().setRewardWeight(c, reward.getId(), clamped)) {
            return;
        }
        Case updated = plugin.getCaseManager().getCase(c.getId());
        double chance = 0;
        Reward fresh = updated == null ? null : findReward(updated, reward.getId());
        if (updated != null && fresh != null) {
            chance = updated.chance(fresh);
        }
        player.sendMessage(plugin.msg("editor-weight")
                .replace("%reward%", CraftCases.color(reward.getName()))
                .replace("%weight%", String.valueOf(clamped))
                .replace("%chance%", String.format(Locale.ROOT, "%.2f", chance)));
        reopen(player, c.getId());
    }

    private void reopen(Player player, String caseId) {
        Bukkit.getScheduler().runTask(plugin, () -> {
            Case updated = plugin.getCaseManager().getCase(caseId);
            if (updated != null && player.isOnline()) {
                player.openInventory(plugin.getCaseManager().buildEditor(player, updated));
            }
        });
    }

    private Reward findReward(Case c, String rewardId) {
        for (Reward reward : c.getRewards()) {
            if (reward.getId().equals(rewardId)) {
                return reward;
            }
        }
        return null;
    }

    private boolean isPlaceable(ItemStack clicked) {
        if (clicked == null || clicked.getType().isAir()) {
            return true;
        }
        Material type = clicked.getType();
        return type == Material.BLACK_STAINED_GLASS_PANE || type == Material.GRAY_STAINED_GLASS_PANE;
    }

    @EventHandler
    public void onInventoryClose(InventoryCloseEvent event) {
        if (event.getInventory().getHolder() instanceof GuiHolder holder
                && holder.getKind() == GuiHolder.Kind.ROULETTE
                && event.getPlayer() instanceof Player player) {
            plugin.getCaseManager().cancelRoulette(player);
        }
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        plugin.getCaseManager().cancelRoulette(event.getPlayer());
    }
}
