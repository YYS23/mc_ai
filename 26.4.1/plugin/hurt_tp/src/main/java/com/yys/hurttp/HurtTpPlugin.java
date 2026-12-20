package com.yys.hurttp;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.command.PluginCommand;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class HurtTpPlugin extends JavaPlugin {
    private ConfigManager configManager;
    private EndUnlockManager endUnlockManager;
    private TeleportService teleportService;

    @Override
    public void onEnable() {
        saveDefaultConfig();

        this.configManager = new ConfigManager(this);
        this.endUnlockManager = new EndUnlockManager(this, configManager);
        this.teleportService = new TeleportService(this, configManager, endUnlockManager);

        Bukkit.getPluginManager().registerEvents(new DamageListener(this, configManager, teleportService), this);
        Bukkit.getPluginManager().registerEvents(new EndUnlockListener(endUnlockManager), this);

        PluginCommand cmd = getCommand("hurttp");
        if (cmd != null) {
            HurtTpCommand executor = new HurtTpCommand(configManager, endUnlockManager, teleportService);
            cmd.setExecutor(executor);
            cmd.setTabCompleter(executor);
        }

        // Check online players in case the plugin is loaded while someone is already in The End.
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.getWorld().getEnvironment() == World.Environment.THE_END) {
                endUnlockManager.unlock(player.getName(), true);
            }
        }

        getLogger().info("HurtTP enabled! Active pool size=" + teleportService.getActivePool().size()
                + ", endUnlocked=" + endUnlockManager.isUnlocked()
                + ", otherDimChance=" + configManager.getOtherDimensionChance()
                + ", highSkyChance=" + configManager.getHighSkyChance());
    }

    @Override
    public void onDisable() {
        if (teleportService != null) {
            teleportService.shutdown();
        }
    }
}
