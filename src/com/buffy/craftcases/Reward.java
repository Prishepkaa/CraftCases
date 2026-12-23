package com.buffy.craftcases;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;
import org.bukkit.inventory.ItemStack;

public class Reward {

    private final String id;
    private final Material display;
    private final String name;
    private final List<String> lore;
    private final int weight;
    private final List<String> commands;
    private final boolean broadcast;
    private final ItemStack item;

    public Reward(String id, Material display, String name, List<String> lore, int weight,
            List<String> commands, boolean broadcast, ItemStack item) {
        this.id = id;
        this.display = display;
        this.name = name;
        this.lore = lore;
        this.commands = commands;
        this.broadcast = broadcast;
        this.weight = Math.max(1, weight);
        this.item = item;
    }

    public String getId() {
        return id;
    }

    public Material getDisplay() {
        return display;
    }

    public String getName() {
        return name;
    }

    public List<String> getLore() {
        return new ArrayList<>(lore);
    }

    public int getWeight() {
        return weight;
    }

    public List<String> getCommands() {
        return new ArrayList<>(commands);
    }

    public boolean isBroadcast() {
        return broadcast;
    }

    public boolean hasItem() {
        return item != null;
    }

    public ItemStack getItem() {
        return item == null ? null : item.clone();
    }
}
