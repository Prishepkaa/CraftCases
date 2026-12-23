package com.buffy.craftcases;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.Player;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.util.io.BukkitObjectInputStream;
import org.bukkit.util.io.BukkitObjectOutputStream;

public class CaseManager {

    private static final Material BORDER = Material.GRAY_STAINED_GLASS_PANE;
    private static final Material FILL = Material.BLACK_STAINED_GLASS_PANE;

    private final CraftCases plugin;
    private final Random random = new Random();
    private final Map<String, Case> cases = new LinkedHashMap<>();
    private final Map<String, String> configKeys = new HashMap<>();
    private final Map<UUID, Roulette> roulettes = new HashMap<>();
    private final File keysFile;
    private YamlConfiguration keysConfig;

    public CaseManager(CraftCases plugin) {
        this.plugin = plugin;
        this.keysFile = new File(plugin.getDataFolder(), "keys.yml");
        loadKeys();
    }

    public void load() {
        cases.clear();
        configKeys.clear();
        ConfigurationSection root = plugin.getConfig().getConfigurationSection("cases");
        if (root == null) {
            plugin.getLogger().warning("Section 'cases' not found in config.yml");
            return;
        }
        for (String rawId : root.getKeys(false)) {
            ConfigurationSection section = root.getConfigurationSection(rawId);
            if (section == null) {
                continue;
            }
            String id = rawId.toLowerCase(Locale.ROOT);
            Material icon = matchItem(section.getString("icon", "CHEST"), Material.CHEST);
            List<Reward> rewards = new ArrayList<>();
            for (Map<?, ?> map : section.getMapList("rewards")) {
                Reward reward = parseReward(map, rewards.size() + 1);
                if (reward != null) {
                    rewards.add(reward);
                }
            }
            cases.put(id, new Case(id, section.getString("display-name", id), icon, rewards));
            configKeys.put(id, rawId);
        }
    }

    private Reward parseReward(Map<?, ?> map, int index) {
        if (map == null) {
            return null;
        }
        String id = map.get("id") == null ? "reward-" + index : String.valueOf(map.get("id"));

        ItemStack item = null;
        Object rawItem = map.get("item-data");
        if (rawItem != null) {
            item = decodeItem(String.valueOf(rawItem));
        }

        Material display = item != null ? item.getType()
                : matchItem(map.get("display") == null ? "PAPER" : String.valueOf(map.get("display")),
                        Material.PAPER);
        String name = map.get("name") == null
                ? (item != null ? displayNameOf(item) : id)
                : String.valueOf(map.get("name"));

        int weight = 1;
        Object rawWeight = map.get("weight");
        if (rawWeight instanceof Number number) {
            weight = number.intValue();
        } else if (rawWeight != null) {
            try {
                weight = Integer.parseInt(String.valueOf(rawWeight).trim());
            } catch (NumberFormatException ignored) {
                weight = 1;
            }
        }

        List<String> lore = new ArrayList<>();
        Object rawLore = map.get("lore");
        if (rawLore instanceof List<?> list) {
            for (Object line : list) {
                lore.add(String.valueOf(line));
            }
        }

        List<String> commands = new ArrayList<>();
        Object rawCommands = map.get("commands");
        if (rawCommands instanceof List<?> list) {
            for (Object cmd : list) {
                commands.add(String.valueOf(cmd));
            }
        } else if (rawCommands != null) {
            commands.add(String.valueOf(rawCommands));
        }

        Object rawBroadcast = map.get("broadcast");
        boolean broadcast = Boolean.TRUE.equals(rawBroadcast)
                || "true".equalsIgnoreCase(String.valueOf(rawBroadcast));
        return new Reward(id, display, name, lore, weight, commands, broadcast, item);
    }

    private Material matchItem(String raw, Material fallback) {
        if (raw == null) {
            return fallback;
        }
        Material material = Material.matchMaterial(raw.trim().toUpperCase(Locale.ROOT));
        if (material == null || !material.isItem()) {
            return fallback;
        }
        return material;
    }

    public static String encodeItem(ItemStack item) {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            BukkitObjectOutputStream data = new BukkitObjectOutputStream(out);
            data.writeObject(item);
            data.close();
            return Base64.getEncoder().encodeToString(out.toByteArray());
        } catch (Exception e) {
            return null;
        }
    }

    public static ItemStack decodeItem(String raw) {
        if (raw == null || raw.isEmpty()) {
            return null;
        }
        try {
            byte[] bytes = Base64.getDecoder().decode(raw);
            BukkitObjectInputStream in = new BukkitObjectInputStream(new ByteArrayInputStream(bytes));
            Object obj = in.readObject();
            in.close();
            return obj instanceof ItemStack stack ? stack : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String displayNameOf(ItemStack item) {
        ItemMeta meta = item.getItemMeta();
        if (meta != null && meta.hasDisplayName()) {
            return meta.getDisplayName();
        }
        String[] parts = item.getType().name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder sb = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) {
                continue;
            }
            if (sb.length() > 0) {
                sb.append(' ');
            }
            sb.append(Character.toUpperCase(part.charAt(0))).append(part.substring(1));
        }
        return sb.toString();
    }

    public String addItemReward(Case c, ItemStack item, int weight) {
        String data = encodeItem(item);
        if (data == null) {
            return null;
        }
        String configKey = configKeys.getOrDefault(c.getId(), c.getId());
        List<Map<String, Object>> list = readRewardMaps(configKey);

        Set<String> used = new HashSet<>();
        for (Reward reward : c.getRewards()) {
            used.add(reward.getId());
        }
        String base = c.getId() + "-" + item.getType().name().toLowerCase(Locale.ROOT);
        String id = base;
        int suffix = 2;
        while (used.contains(id)) {
            id = base + "-" + suffix++;
        }

        Map<String, Object> entry = new LinkedHashMap<>();
        entry.put("id", id);
        entry.put("display", item.getType().name());
        entry.put("name", displayNameOf(item));
        entry.put("weight", Math.max(1, weight));
        entry.put("item-data", data);
        list.add(entry);

        writeRewardMaps(configKey, list);
        return id;
    }

    public boolean setRewardWeight(Case c, String rewardId, int weight) {
        String configKey = configKeys.getOrDefault(c.getId(), c.getId());
        List<Map<String, Object>> list = readRewardMaps(configKey);
        for (Map<String, Object> map : list) {
            if (rewardId.equals(String.valueOf(map.get("id")))) {
                map.put("weight", Math.max(1, weight));
                writeRewardMaps(configKey, list);
                return true;
            }
        }
        return false;
    }

    public boolean removeReward(Case c, String rewardId) {
        String configKey = configKeys.getOrDefault(c.getId(), c.getId());
        List<Map<String, Object>> list = readRewardMaps(configKey);
        for (int i = 0; i < list.size(); i++) {
            if (rewardId.equals(String.valueOf(list.get(i).get("id")))) {
                list.remove(i);
                writeRewardMaps(configKey, list);
                return true;
            }
        }
        return false;
    }

    private List<Map<String, Object>> readRewardMaps(String configKey) {
        String path = "cases." + configKey + ".rewards";
        List<Map<String, Object>> list = new ArrayList<>();
        for (Map<?, ?> existing : plugin.getConfig().getMapList(path)) {
            Map<String, Object> copy = new LinkedHashMap<>();
            for (Map.Entry<?, ?> entry : existing.entrySet()) {
                copy.put(String.valueOf(entry.getKey()), entry.getValue());
            }
            list.add(copy);
        }
        return list;
    }

    private void writeRewardMaps(String configKey, List<Map<String, Object>> list) {
        plugin.getConfig().set("cases." + configKey + ".rewards", list);
        plugin.saveConfig();
        load();
    }

    public Map<String, Case> getCases() {
        return cases;
    }

    public Case getCase(String id) {
        if (id == null) {
            return null;
        }
        return cases.get(id.toLowerCase(Locale.ROOT));
    }

    public List<String> getCaseIds() {
        return new ArrayList<>(cases.keySet());
    }

    public String getCaseListString() {
        if (cases.isEmpty()) {
            return "-";
        }
        return String.join(", ", cases.keySet());
    }

    private void loadKeys() {
        if (!plugin.getDataFolder().exists()) {
            plugin.getDataFolder().mkdirs();
        }
        keysConfig = YamlConfiguration.loadConfiguration(keysFile);
    }

    private void saveKeys() {
        try {
            keysConfig.save(keysFile);
        } catch (IOException e) {
            plugin.getLogger().warning("Could not save keys.yml: " + e.getMessage());
        }
    }

    private String keyPath(Player player, Case c) {
        return "players." + player.getUniqueId() + "." + c.getId();
    }

    public int countKeys(Player player, Case c) {
        return Math.max(0, keysConfig.getInt(keyPath(player, c), 0));
    }

    public void giveKey(Player player, Case c, int amount) {
        int total = countKeys(player, c) + Math.max(1, amount);
        keysConfig.set(keyPath(player, c), total);
        saveKeys();
    }

    public boolean removeOneKey(Player player, Case c) {
        int keys = countKeys(player, c);
        if (keys < 1) {
            return false;
        }
        keysConfig.set(keyPath(player, c), keys - 1);
        saveKeys();
        return true;
    }

    private void refundKey(Player player, Case c) {
        if (player != null && player.isOnline()) {
            giveKey(player, c, 1);
        }
    }

    public Reward roll(Case c) {
        List<Reward> rewards = c.getRewards();
        if (rewards.isEmpty()) {
            return null;
        }
        int roll = random.nextInt(c.getTotalWeight());
        for (Reward reward : rewards) {
            roll -= reward.getWeight();
            if (roll < 0) {
                return reward;
            }
        }
        return rewards.get(rewards.size() - 1);
    }

    public boolean startRoulette(Player player, Case c) {
        if (c.getRewards().isEmpty()) {
            player.sendMessage(plugin.msg("no-rewards").replace("%case%", CraftCases.color(c.getDisplayName())));
            return false;
        }
        if (roulettes.containsKey(player.getUniqueId())) {
            player.sendMessage(plugin.msg("roulette-busy"));
            return false;
        }
        if (!removeOneKey(player, c)) {
            player.sendMessage(plugin.msg("no-key").replace("%case%", CraftCases.color(c.getDisplayName())));
            return false;
        }
        Reward target = roll(c);
        if (target == null) {
            refundKey(player, c);
            return false;
        }
        Roulette roulette = new Roulette(plugin, player, c, target);
        roulettes.put(player.getUniqueId(), roulette);
        roulette.start();
        return true;
    }

    public void cancelRoulette(Player player) {
        Roulette roulette = roulettes.remove(player.getUniqueId());
        if (roulette != null) {
            roulette.cancel();
            refundKey(player, roulette.getCase());
        }
    }

    public void completeRoulette(Player player, Case c, Reward reward) {
        roulettes.remove(player.getUniqueId());
        deliver(player, c, reward);
    }

    public void cancelAll() {
        for (Map.Entry<UUID, Roulette> entry : roulettes.entrySet()) {
            Roulette roulette = entry.getValue();
            roulette.cancel();
            refundKey(Bukkit.getPlayer(entry.getKey()), roulette.getCase());
        }
        roulettes.clear();
    }

    private void deliver(Player player, Case c, Reward reward) {
        String rewardName = CraftCases.color(reward.getName());
        String caseName = CraftCases.color(c.getDisplayName());

        if (reward.hasItem()) {
            Map<Integer, ItemStack> leftover = player.getInventory().addItem(reward.getItem());
            for (ItemStack extra : leftover.values()) {
                player.getWorld().dropItemNaturally(player.getLocation(), extra);
            }
        }

        for (String cmd : reward.getCommands()) {
            String prepared = cmd.replace("%player%", player.getName());
            boolean ok = Bukkit.dispatchCommand(Bukkit.getConsoleSender(), prepared);
            if (!ok) {
                plugin.getLogger().warning("Reward command failed: " + prepared);
            }
        }

        player.sendTitle(rewardName, caseName, 10, 50, 10);
        if (reward.isBroadcast()) {
            player.playSound(player.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1.0f, 1.2f);
            player.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, player.getLocation().add(0, 1.0, 0),
                    80, 0.8, 1.0, 0.8);
            String broadcast = plugin.setting("broadcast-format",
                    "&6[CraftCases] &e%player% &fвыбил &b%reward% &fиз кейса &e%case%&f!");
            broadcast = broadcast.replace("%player%", player.getName())
                    .replace("%reward%", rewardName)
                    .replace("%case%", caseName);
            Bukkit.broadcastMessage(broadcast);
        } else {
            player.playSound(player.getLocation(), Sound.ENTITY_PLAYER_LEVELUP, 1.0f, 1.0f);
            player.getWorld().spawnParticle(Particle.VILLAGER_HAPPY, player.getLocation().add(0, 1.0, 0),
                    30, 0.5, 0.6, 0.5);
        }

        String opened = plugin.msg("opened")
                .replace("%case%", caseName)
                .replace("%reward%", rewardName);
        player.sendMessage(opened);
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

    private void fillBackground(Inventory inventory, int rows) {
        ItemStack border = pane(BORDER);
        ItemStack fill = pane(FILL);
        for (int slot = 0; slot < rows * 9; slot++) {
            int row = slot / 9;
            int col = slot % 9;
            boolean edge = row == 0 || row == rows - 1 || col == 0 || col == 8;
            inventory.setItem(slot, edge ? border : fill);
        }
    }

    public Inventory buildMenu(Player player) {
        List<Case> list = new ArrayList<>(cases.values());
        int rows = Math.max(3, Math.min(6, (int) Math.ceil(list.size() / 7.0) + 2));
        GuiHolder holder = new GuiHolder(GuiHolder.Kind.MENU);
        Inventory inventory = Bukkit.createInventory(holder, rows * 9,
                plugin.setting("menu-title", "&8» &6&lКЕЙСЫ &8«"));
        holder.setInventory(inventory);
        fillBackground(inventory, rows);

        int index = 0;
        for (int row = 1; row <= rows - 2 && index < list.size(); row++) {
            int count = Math.min(7, list.size() - index);
            int startCol = (9 - count) / 2;
            for (int i = 0; i < count; i++, index++) {
                Case c = list.get(index);
                ItemStack icon = new ItemStack(c.getIcon());
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    meta.setDisplayName(CraftCases.color(c.getDisplayName()));
                    List<String> lore = new ArrayList<>();
                    lore.add(CraftCases.color("&8▪ &7Кейс"));
                    lore.add("");
                    lore.add(CraftCases.color("&e▸ &fЛКМ — открыть кейс"));
                    lore.add(CraftCases.color("&e▸ &fПКМ — посмотреть награды"));
                    lore.add("");
                    lore.add(CraftCases.color("&7Наград: &f" + c.getRewards().size()));
                    lore.add(CraftCases.color("&7Ключей у тебя: &e" + countKeys(player, c)));
                    meta.setLore(lore);
                    meta.addEnchant(Enchantment.DURABILITY, 1, true);
                    meta.addItemFlags(ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ATTRIBUTES);
                    icon.setItemMeta(meta);
                }
                int slot = row * 9 + startCol + i;
                inventory.setItem(slot, icon);
                holder.getSlotToCase().put(slot, c.getId());
            }
        }
        return inventory;
    }

    public Inventory buildPreview(Player player, Case c) {
        List<Reward> rewards = c.getRewards();
        int rows = Math.max(3, Math.min(6, (int) Math.ceil(rewards.size() / 7.0) + 2));
        GuiHolder holder = new GuiHolder(GuiHolder.Kind.PREVIEW);
        String title = plugin.setting("preview-title", "&8» &eНаграды: %case% &8«")
                .replace("%case%", CraftCases.color(c.getDisplayName()));
        Inventory inventory = Bukkit.createInventory(holder, rows * 9, title);
        holder.setInventory(inventory);
        fillBackground(inventory, rows);

        int index = 0;
        for (int row = 1; row <= rows - 2 && index < rewards.size(); row++) {
            int count = Math.min(7, rewards.size() - index);
            int startCol = (9 - count) / 2;
            for (int i = 0; i < count; i++, index++) {
                Reward reward = rewards.get(index);
                ItemStack icon = reward.hasItem() ? reward.getItem() : new ItemStack(reward.getDisplay());
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    if (!meta.hasDisplayName()) {
                        meta.setDisplayName(CraftCases.color(reward.getName()));
                    }
                    List<String> lore = meta.hasLore() && meta.getLore() != null
                            ? new ArrayList<>(meta.getLore()) : new ArrayList<>();
                    for (String line : reward.getLore()) {
                        lore.add(CraftCases.color(line));
                    }
                    lore.add(CraftCases.color("&7Шанс: &e"
                            + String.format(Locale.ROOT, "%.2f", c.chance(reward)) + "%"));
                    meta.setLore(lore);
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
                    icon.setItemMeta(meta);
                }
                inventory.setItem(row * 9 + startCol + i, icon);
            }
        }
        return inventory;
    }

    public Inventory buildEditor(Player player, Case c) {
        List<Reward> rewards = c.getRewards();
        int rows = Math.max(3, Math.min(6, (int) Math.ceil(rewards.size() / 7.0) + 2));
        GuiHolder holder = new GuiHolder(GuiHolder.Kind.EDITOR);
        holder.setCaseId(c.getId());
        String title = plugin.setting("editor-title", "&8» &eРедактор: %case% &8«")
                .replace("%case%", CraftCases.color(c.getDisplayName()));
        Inventory inventory = Bukkit.createInventory(holder, rows * 9, title);
        holder.setInventory(inventory);
        fillBackground(inventory, rows);

        int index = 0;
        for (int row = 1; row <= rows - 2 && index < rewards.size(); row++) {
            int count = Math.min(7, rewards.size() - index);
            int startCol = (9 - count) / 2;
            for (int i = 0; i < count; i++, index++) {
                Reward reward = rewards.get(index);
                ItemStack icon = reward.hasItem() ? reward.getItem() : new ItemStack(reward.getDisplay());
                ItemMeta meta = icon.getItemMeta();
                if (meta != null) {
                    if (!meta.hasDisplayName()) {
                        meta.setDisplayName(CraftCases.color(reward.getName()));
                    }
                    List<String> lore = new ArrayList<>();
                    lore.add(CraftCases.color("&8ID: &7" + reward.getId()));
                    lore.add(CraftCases.color("&7Вес: &e" + reward.getWeight() + " &8(&e"
                            + String.format(Locale.ROOT, "%.2f", c.chance(reward)) + "%&8)"));
                    lore.add("");
                    lore.add(CraftCases.color("&eЛКМ &7— вес +5"));
                    lore.add(CraftCases.color("&eПКМ &7— вес -5"));
                    lore.add(CraftCases.color("&cShift+ПКМ &7— удалить"));
                    meta.setLore(lore);
                    meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS);
                    icon.setItemMeta(meta);
                }
                int slot = row * 9 + startCol + i;
                inventory.setItem(slot, icon);
                holder.getSlotToReward().put(slot, reward.getId());
            }
        }

        ItemStack hint = new ItemStack(Material.BOOK);
        ItemMeta hintMeta = hint.getItemMeta();
        if (hintMeta != null) {
            hintMeta.setDisplayName(CraftCases.color("&6&lКак добавить предмет"));
            List<String> lore = new ArrayList<>();
            lore.add(CraftCases.color("&7Возьми предмет в инвентаре"));
            lore.add(CraftCases.color("&7и положи его в пустой слот &eкейса&7."));
            lore.add(CraftCases.color("&7Предмет добавится с весом &e10&7."));
            lore.add("");
            lore.add(CraftCases.color("&7Награды: &f" + rewards.size()));
            hintMeta.setLore(lore);
            hint.setItemMeta(hintMeta);
        }
        inventory.setItem((rows - 1) * 9 + 4, hint);
        return inventory;
    }
}
