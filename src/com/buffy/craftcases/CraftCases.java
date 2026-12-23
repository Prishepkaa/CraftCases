package com.buffy.craftcases;

import org.bukkit.ChatColor;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

public final class CraftCases extends JavaPlugin {

    private CaseManager caseManager;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        this.caseManager = new CaseManager(this);
        this.caseManager.load();

        getServer().getPluginManager().registerEvents(new CaseListener(this), this);

        PluginCommand command = getCommand("cases");
        if (command != null) {
            CaseCommand executor = new CaseCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

        getLogger().info("CraftCases enabled. Loaded cases: " + caseManager.getCaseIds());
    }

    @Override
    public void onDisable() {
        if (caseManager != null) {
            caseManager.cancelAll();
        }
    }

    public void reloadPlugin() {
        reloadConfig();
        caseManager.load();
    }

    public CaseManager getCaseManager() {
        return caseManager;
    }

    public String msg(String key) {
        String raw = getConfig().getString("messages." + key, "&cНеизвестное сообщение: " + key);
        return color(raw);
    }

    public String setting(String key, String def) {
        return color(getConfig().getString("settings." + key, def));
    }

    public static String color(String text) {
        if (text == null) {
            return "";
        }
        return ChatColor.translateAlternateColorCodes('&', text);
    }
}
