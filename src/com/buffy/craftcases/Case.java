package com.buffy.craftcases;

import java.util.ArrayList;
import java.util.List;
import org.bukkit.Material;

public class Case {

    private final String id;
    private final String displayName;
    private final Material icon;
    private final List<Reward> rewards;
    private final int totalWeight;

    public Case(String id, String displayName, Material icon, List<Reward> rewards) {
        this.id = id;
        this.displayName = displayName;
        this.icon = icon;
        this.rewards = rewards;
        int sum = 0;
        for (Reward reward : rewards) {
            sum += reward.getWeight();
        }
        this.totalWeight = Math.max(1, sum);
    }

    public String getId() {
        return id;
    }

    public String getDisplayName() {
        return displayName;
    }

    public Material getIcon() {
        return icon;
    }

    public List<Reward> getRewards() {
        return new ArrayList<>(rewards);
    }

    public int getTotalWeight() {
        return totalWeight;
    }

    public double chance(Reward reward) {
        return reward.getWeight() * 100.0 / totalWeight;
    }
}
