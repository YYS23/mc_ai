package com.yys.hurttp;

import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class ConfigManager {
    private final JavaPlugin plugin;

    private double otherDimensionChance;
    private double highSkyChance;
    private int highSkyOffset;
    private boolean highSkyClampMaxHeight;
    private int maxRadius;
    private int borderMargin;
    private int maxAttempts;
    private int samplesPerChunk;
    private int cooldownTicks;
    private boolean resetFallDistance;
    private boolean ignoreZeroDamage;
    private boolean allowWater;
    private int netherMinY;
    private int netherMaxY;
    private boolean endFallbackPlatformEnabled;
    private int endFallbackPlatformY;
    private Material endFallbackPlatformMaterial;
    private boolean broadcastEndUnlock;
    private String endUnlockMessage;
    private boolean actionBarEnabled;
    private int actionBarDurationTicks;
    private String actionBarFormat;
    private String overworldName;
    private String netherName;
    private String endName;
    private boolean debug;

    public ConfigManager(JavaPlugin plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        plugin.reloadConfig();
        FileConfiguration cfg = plugin.getConfig();

        this.otherDimensionChance = clampDouble(cfg.getDouble("other-dimension-chance", 0.10), 0.0, 1.0);
        this.highSkyChance = clampDouble(cfg.getDouble("high-sky-chance", 0.05), 0.0, 1.0);
        this.highSkyOffset = Math.max(0, cfg.getInt("high-sky-offset", 100));
        this.highSkyClampMaxHeight = cfg.getBoolean("high-sky-clamp-max-height", false);
        this.maxRadius = clampInt(cfg.getInt("max-radius", 29999984), 16, 29999984);
        this.borderMargin = Math.max(0, cfg.getInt("border-margin", 16));
        this.maxAttempts = Math.max(1, cfg.getInt("max-attempts", 24));
        this.samplesPerChunk = Math.max(1, cfg.getInt("samples-per-chunk", 4));
        this.cooldownTicks = Math.max(0, cfg.getInt("cooldown-ticks", 0));
        this.resetFallDistance = cfg.getBoolean("reset-fall-distance", true);
        this.ignoreZeroDamage = cfg.getBoolean("ignore-zero-damage", true);
        this.allowWater = cfg.getBoolean("allow-water", true);

        int minY = cfg.getInt("nether-min-y", 31);
        int maxY = cfg.getInt("nether-max-y", 120);
        this.netherMinY = Math.min(minY, maxY);
        this.netherMaxY = Math.max(minY, maxY);

        this.endFallbackPlatformEnabled = cfg.getBoolean("end-fallback-platform-enabled", true);
        this.endFallbackPlatformY = cfg.getInt("end-fallback-platform-y", 64);

        String matName = cfg.getString("end-fallback-platform-material", "OBSIDIAN");
        Material mat = Material.matchMaterial(matName == null ? "OBSIDIAN" : matName.trim());
        if (mat == null || !mat.isBlock() || !mat.isSolid()) {
            plugin.getLogger().warning("Invalid end-fallback-platform-material '" + matName + "', falling back to OBSIDIAN.");
            mat = Material.OBSIDIAN;
        }
        this.endFallbackPlatformMaterial = mat;

        this.broadcastEndUnlock = cfg.getBoolean("broadcast-end-unlock", true);
        this.endUnlockMessage = cfg.getString(
                "end-unlock-message",
                "§6[HurtTP] §e玩家 {player} 首次进入了末地！随机传送维度池现已解锁末地。"
        );

        this.actionBarEnabled = cfg.getBoolean("actionbar-enabled", true);
        this.actionBarDurationTicks = Math.max(1, cfg.getInt("actionbar-duration-ticks", 40));
        this.actionBarFormat = cfg.getString("actionbar-format", "§a{dimension} §fX: {x}  Y: {y}  Z: {z}");

        this.overworldName = cfg.getString("dimension-names.overworld", "主世界");
        this.netherName = cfg.getString("dimension-names.nether", "下界");
        this.endName = cfg.getString("dimension-names.end", "末地");
        this.debug = cfg.getBoolean("debug", false);
    }

    public String getDimensionDisplayName(World world) {
        return switch (world.getEnvironment()) {
            case NORMAL -> overworldName;
            case NETHER -> netherName;
            case THE_END -> endName;
            default -> world.getName();
        };
    }

    private static double clampDouble(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clampInt(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public double getOtherDimensionChance() {
        return otherDimensionChance;
    }

    public double getHighSkyChance() {
        return highSkyChance;
    }

    public int getHighSkyOffset() {
        return highSkyOffset;
    }

    public boolean isHighSkyClampMaxHeight() {
        return highSkyClampMaxHeight;
    }

    public int getMaxRadius() {
        return maxRadius;
    }

    public int getBorderMargin() {
        return borderMargin;
    }

    public int getMaxAttempts() {
        return maxAttempts;
    }

    public int getSamplesPerChunk() {
        return samplesPerChunk;
    }

    public int getCooldownTicks() {
        return cooldownTicks;
    }

    public boolean isResetFallDistance() {
        return resetFallDistance;
    }

    public boolean isIgnoreZeroDamage() {
        return ignoreZeroDamage;
    }

    public boolean isAllowWater() {
        return allowWater;
    }

    public int getNetherMinY() {
        return netherMinY;
    }

    public int getNetherMaxY() {
        return netherMaxY;
    }

    public boolean isEndFallbackPlatformEnabled() {
        return endFallbackPlatformEnabled;
    }

    public int getEndFallbackPlatformY() {
        return endFallbackPlatformY;
    }

    public Material getEndFallbackPlatformMaterial() {
        return endFallbackPlatformMaterial;
    }

    public boolean isBroadcastEndUnlock() {
        return broadcastEndUnlock;
    }

    public String getEndUnlockMessage() {
        return endUnlockMessage;
    }

    public boolean isActionBarEnabled() {
        return actionBarEnabled;
    }

    public int getActionBarDurationTicks() {
        return actionBarDurationTicks;
    }

    public String getActionBarFormat() {
        return actionBarFormat;
    }

    public boolean isDebug() {
        return debug;
    }
}
