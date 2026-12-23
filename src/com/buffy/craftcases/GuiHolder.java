package com.buffy.craftcases;

import java.util.HashMap;
import java.util.Map;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;

public class GuiHolder implements InventoryHolder {

    public enum Kind {
        MENU, PREVIEW, ROULETTE, EDITOR
    }

    private final Kind kind;
    private final Map<Integer, String> slotToCase = new HashMap<>();
    private final Map<Integer, String> slotToReward = new HashMap<>();
    private String caseId;
    private Inventory inventory;

    public GuiHolder(Kind kind) {
        this.kind = kind;
    }

    public Kind getKind() {
        return kind;
    }

    public Map<Integer, String> getSlotToCase() {
        return slotToCase;
    }

    public Map<Integer, String> getSlotToReward() {
        return slotToReward;
    }

    public String getCaseId() {
        return caseId;
    }

    public void setCaseId(String caseId) {
        this.caseId = caseId;
    }

    public void setInventory(Inventory inventory) {
        this.inventory = inventory;
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }
}
