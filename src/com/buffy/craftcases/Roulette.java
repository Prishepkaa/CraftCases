package com.buffy.craftcases;

import java.util.List;
import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.scheduler.BukkitTask;

public class Roulette {

    private static final int ROW_START = 19;
    private static final int ROW_END = 25;
    private static final int ROW_LENGTH = 7;
    private static final int CENTER = 22;
    private static final int TOTAL_SHIFTS = 50;
    private static final int LAND_DELAY = 12;

    private final CraftCases plugin;
    private final Player player;
    private final Case caseObj;
    private final Reward target;
    private final Inventory inventory;
    private final Random random = new Random();
    private BukkitTask task;
    private int shifts = 0;
    private int wait = 12;
    private int landTimer = -1;
    private boolean cancelled = false;

    public Roulette(CraftCases plugin, Player player, Case caseObj, Reward target) {
        this.plugin = plugin;
        this.player = player;
        this.caseObj = caseObj;
        this.target = target;
        GuiHolder holder = new GuiHolder(GuiHolder.Kind.ROULETTE);
        String title = plugin.setting("roulette-title", "&8» &6Открытие: %case% &8«")
                .replace("%case%", CraftCases.color(caseObj.getDisplayName()));
        this.inventory = Bukkit.createInventory(holder, 45, title);
        holder.setInventory(inventory);
    }

    public void start() {
        fillFrame();
        for (int i = 0; i < ROW_LENGTH; i++) {
            inventory.setItem(ROW_START + i, icon(randomReward()));
        }
        player.openInventory(inventory);
        task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 0L, 1L);
    }

    public Case getCase() {
        return caseObj;
    }

    public void cancel() {
        cancelled = true;
        if (task != null) {
            task.cancel();
        }
    }

    private void fillFrame() {
        ItemStack border = pane(Material.GRAY_STAINED_GLASS_PANE);
        ItemStack fill = pane(Material.BLACK_STAINED_GLASS_PANE);
        for (int slot = 0; slot < 45; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            boolean edge = row == 0 || row == 4 || col == 0 || col == 8;
            inventory.setItem(slot, edge ? border : fill);
        }
        ItemStack pointer = new ItemStack(Material.SPECTRAL_ARROW);
        ItemMeta meta = pointer.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(CraftCases.color("&6&l▼"));
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES);
            pointer.setItemMeta(meta);
        }
        inventory.setItem(13, pointer);
        inventory.setItem(31, pointer);
    }

    private void tick() {
        if (cancelled) {
            return;
        }
        if (landTimer >= 0) {
            landTimer--;
            if (landTimer <= 0) {
                finish();
            }
            return;
        }
        if (wait > 0) {
            wait--;
            return;
        }
        for (int slot = ROW_START; slot < ROW_END; slot++) {
            inventory.setItem(slot, inventory.getItem(slot + 1));
        }
        shifts++;
        Reward next = shifts == TOTAL_SHIFTS - 3 ? target : randomReward();
        inventory.setItem(ROW_END, icon(next));
        player.playSound(player.getLocation(), Sound.UI_BUTTON_CLICK, 0.5f, 1.6f);
        if (shifts >= TOTAL_SHIFTS) {
            land();
        } else {
            wait = delayFor(shifts);
        }
    }

    private int delayFor(int shift) {
        if (shift < 25) {
            return 1;
        }
        if (shift < 37) {
            return 2;
        }
        if (shift < 46) {
            return 3;
        }
        return 4;
    }

    private void land() {
        ItemStack landed = icon(target);
        ItemMeta meta = landed.getItemMeta();
        if (meta != null) {
            meta.addEnchant(Enchantment.DURABILITY, 1, true);
            meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
            landed.setItemMeta(meta);
        }
        inventory.setItem(CENTER, landed);
        player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.2f);
        landTimer = LAND_DELAY;
    }

    private void finish() {
        if (task != null) {
            task.cancel();
        }
        plugin.getCaseManager().completeRoulette(player, caseObj, target);
        player.closeInventory();
    }

    private Reward randomReward() {
        List<Reward> rewards = caseObj.getRewards();
        return rewards.get(random.nextInt(rewards.size()));
    }

    private ItemStack icon(Reward reward) {
        ItemStack item = reward.hasItem() ? reward.getItem() : new ItemStack(reward.getDisplay());
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            if (!meta.hasDisplayName()) {
                meta.setDisplayName(CraftCases.color(reward.getName()));
            }
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack pane(Material material) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(" ");
            item.setItemMeta(meta);
        }
        return item;
    }
}
