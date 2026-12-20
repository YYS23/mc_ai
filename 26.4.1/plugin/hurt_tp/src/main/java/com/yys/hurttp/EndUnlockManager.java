package com.yys.hurttp;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.serializer.legacy.LegacyComponentSerializer;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.File;
import java.io.IOException;
import java.time.Instant;
import java.util.logging.Level;

public class EndUnlockManager {
    private final JavaPlugin plugin;
    private final ConfigManager config;
    private final File dataFile;

    private volatile boolean unlocked;
    private String unlockedBy = "";
    private String unlockedAt = "";

    public EndUnlockManager(JavaPlugin plugin, ConfigManager config) {
        this.plugin = plugin;
        this.config = config;
        this.dataFile = new File(plugin.getDataFolder(), "data.yml");
        load();
    }

    public void load() {
        if (!dataFile.exists()) {
            this.unlocked = false;
            this.unlockedBy = "";
            this.unlockedAt = "";
            return;
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(dataFile);
        this.unlocked = yaml.getBoolean("end-unlocked", false);
        this.unlockedBy = yaml.getString("unlocked-by", "");
        this.unlockedAt = yaml.getString("unlocked-at", "");
    }

    public void save() {
        File parent = dataFile.getParentFile();
        if (parent != null && !parent.exists() && !parent.mkdirs()) {
            plugin.getLogger().warning("Failed to create data directory: " + parent.getAbsolutePath());
        }
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("end-unlocked", unlocked);
        yaml.set("unlocked-by", unlockedBy);
        yaml.set("unlocked-at", unlockedAt);
        try {
            yaml.save(dataFile);
        } catch (IOException ex) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save data.yml", ex);
        }
    }

    public boolean isUnlocked() {
        return unlocked;
    }

    public String getUnlockedBy() {
        return unlockedBy;
    }

    public String getUnlockedAt() {
        return unlockedAt;
    }

    public boolean unlock(String actor, boolean allowBroadcast) {
        if (this.unlocked) {
            return false;
        }
        this.unlocked = true;
        this.unlockedBy = (actor == null || actor.isBlank()) ? "unknown" : actor;
        this.unlockedAt = Instant.now().toString();
        save();

        plugin.getLogger().info("The End has been unlocked for HurtTP random pool by: " + this.unlockedBy);
        if (allowBroadcast && config.isBroadcastEndUnlock()) {
            String raw = config.getEndUnlockMessage().replace("{player}", this.unlockedBy);
            Component msg = LegacyComponentSerializer.legacySection().deserialize(raw);
            Bukkit.broadcast(msg);
        }
        return true;
    }

    public void lock() {
        this.unlocked = false;
        this.unlockedBy = "";
        this.unlockedAt = "";
        save();
        plugin.getLogger().info("The End has been locked again in HurtTP random pool.");
    }
}
