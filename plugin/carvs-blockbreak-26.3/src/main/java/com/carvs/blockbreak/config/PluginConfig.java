package com.carvs.blockbreak.config;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.bukkit.boss.BarColor;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class PluginConfig {
   private final JavaPlugin plugin;
   private final boolean usePermission;
   private final Set<String> allowedPlayers;
   private final int radius;
   private final boolean matchBlockType;
   private final int defaultDropRadius;
   private final int defaultMaxDrops;
   private final int chunksPerTick;
   private final int blocksPerChunkTick;
   private final int tickDelay;
   private final boolean loadedChunksOnly;
   private final int maxMsPerTick;
   private final int cooldownSeconds;
   private final boolean allowDuringDestruction;
   private final boolean actionBarEnabled;
   private final String actionBarFormat;
   private final boolean bossBarEnabled;
   private final BarColor bossBarColor;
   private final String bossBarFormat;
   private final String bossBarInitFormat;
   private final boolean consoleLogEnabled;
   private final int consoleLogInterval;
   private final boolean startSoundEnabled;
   private final boolean endSoundEnabled;
   private final Set<String> blacklistedWorlds;
   private final boolean requireConfirmation;
   private final String messageStart;
   private final String messageComplete;
   private final String messageCompleteDetails;
   private final String messageWorldBlacklisted;
   private final String messageAlreadyInProgress;
   private final String messageCooldownActive;
   private final String messageConfirmWarning;
   private final String messageConfirmPrompt;

   public PluginConfig(JavaPlugin plugin) {
      this.plugin = plugin;
      FileConfiguration config = plugin.getConfig();
      this.usePermission = config.getBoolean("player.use-permission", true);
      List<String> playerList = config.getStringList("player.allowed-players");
      this.allowedPlayers = new HashSet<>();

      for (String player : playerList) {
         this.allowedPlayers.add(player.toLowerCase());
      }

      this.radius = config.getInt("destruction.radius", 3000);
      this.matchBlockType = config.getBoolean("destruction.match-block-type", true);
      this.defaultDropRadius = config.getInt("destruction.default-drop-radius", 50);
      this.defaultMaxDrops = config.getInt("destruction.default-max-drops", -1);
      this.chunksPerTick = config.getInt("performance.chunks-per-tick", 200);
      this.blocksPerChunkTick = config.getInt("performance.blocks-per-chunk-tick", 3000);
      this.tickDelay = config.getInt("performance.tick-delay", 1);
      this.loadedChunksOnly = config.getBoolean("performance.loaded-chunks-only", false);
      this.maxMsPerTick = config.getInt("performance.max-ms-per-tick", 15);
      this.cooldownSeconds = config.getInt("cooldown.seconds", 30);
      this.allowDuringDestruction = config.getBoolean("cooldown.allow-during-destruction", false);
      this.actionBarEnabled = config.getBoolean("feedback.action-bar.enabled", true);
      this.actionBarFormat = config.getString("feedback.action-bar.format", "☠ Removing {block}: {percent}% | {count} removed");
      this.bossBarEnabled = config.getBoolean("feedback.boss-bar.enabled", true);
      this.bossBarColor = this.parseBarColor(config.getString("feedback.boss-bar.color", "RED"));
      this.bossBarFormat = config.getString("feedback.boss-bar.format", "Removing {block}: {percent}% ({processed}/{total} chunks)");
      this.bossBarInitFormat = config.getString("feedback.boss-bar.init-format", "Initializing removal of {block}...");
      this.consoleLogEnabled = config.getBoolean("feedback.console-log", true);
      this.consoleLogInterval = config.getInt("feedback.console-log-interval", 50);
      this.startSoundEnabled = config.getBoolean("sounds.start-sound", true);
      this.endSoundEnabled = config.getBoolean("sounds.end-sound", true);
      List<String> worldList = config.getStringList("safety.blacklisted-worlds");
      this.blacklistedWorlds = new HashSet<>(worldList);
      this.requireConfirmation = config.getBoolean("safety.require-confirmation", false);
      this.messageStart = config.getString("messages.start", "☠ REMOVING ALL {block} ☠");
      this.messageComplete = config.getString("messages.complete", "✓ Removal complete!");
      this.messageCompleteDetails = config.getString("messages.complete-details", "Removed {count} {block} in {seconds} seconds");
      this.messageWorldBlacklisted = config.getString("messages.world-blacklisted", "World destruction is disabled in this world!");
      this.messageAlreadyInProgress = config.getString("messages.already-in-progress", "Destruction already in progress! {percent}% complete");
      this.messageCooldownActive = config.getString("messages.cooldown-active", "Cooldown active! Wait {seconds} seconds.");
      this.messageConfirmWarning = config.getString("messages.confirm-warning", "⚠ WARNING: This will destroy ALL blocks in this world!");
      this.messageConfirmPrompt = config.getString("messages.confirm-prompt", "Break another block within 5 seconds to confirm.");
   }

   private BarColor parseBarColor(String colorName) {
      try {
         return BarColor.valueOf(colorName.toUpperCase());
      } catch (IllegalArgumentException var3) {
         this.plugin.getLogger().warning("Invalid boss bar color: " + colorName + ", defaulting to RED");
         return BarColor.RED;
      }
   }

   public boolean isUsePermission() {
      return this.usePermission;
   }

   public Set<String> getAllowedPlayers() {
      return this.allowedPlayers;
   }

   public boolean isPlayerAllowed(String playerName) {
      return this.allowedPlayers.contains(playerName.toLowerCase());
   }

   public int getRadius() {
      return this.radius;
   }

   public boolean isMatchBlockType() {
      return this.matchBlockType;
   }

   public int getDefaultDropRadius() {
      return this.defaultDropRadius;
   }

   public int getDefaultMaxDrops() {
      return this.defaultMaxDrops;
   }

   public int getChunksPerTick() {
      return this.chunksPerTick;
   }

   public int getBlocksPerChunkTick() {
      return this.blocksPerChunkTick;
   }

   public int getTickDelay() {
      return this.tickDelay;
   }

   public boolean isLoadedChunksOnly() {
      return this.loadedChunksOnly;
   }

   public int getMaxMsPerTick() {
      return this.maxMsPerTick;
   }

   public int getCooldownSeconds() {
      return this.cooldownSeconds;
   }

   public long getCooldownMillis() {
      return this.cooldownSeconds * 1000L;
   }

   public boolean isAllowDuringDestruction() {
      return this.allowDuringDestruction;
   }

   public boolean isActionBarEnabled() {
      return this.actionBarEnabled;
   }

   public boolean isBossBarEnabled() {
      return this.bossBarEnabled;
   }

   public BarColor getBossBarColor() {
      return this.bossBarColor;
   }

   public String getBossBarFormat() {
      return this.bossBarFormat;
   }

   public String getBossBarInitFormat() {
      return this.bossBarInitFormat;
   }

   public String getActionBarFormat() {
      return this.actionBarFormat;
   }

   public boolean isConsoleLogEnabled() {
      return this.consoleLogEnabled;
   }

   public int getConsoleLogInterval() {
      return this.consoleLogInterval;
   }

   public boolean isStartSoundEnabled() {
      return this.startSoundEnabled;
   }

   public boolean isEndSoundEnabled() {
      return this.endSoundEnabled;
   }

   public Set<String> getBlacklistedWorlds() {
      return this.blacklistedWorlds;
   }

   public boolean isWorldBlacklisted(String worldName) {
      return this.blacklistedWorlds.contains(worldName);
   }

   public boolean isRequireConfirmation() {
      return this.requireConfirmation;
   }

   public String getMessageStart() {
      return this.messageStart;
   }

   public String getMessageComplete() {
      return this.messageComplete;
   }

   public String getMessageCompleteDetails() {
      return this.messageCompleteDetails;
   }

   public String getMessageWorldBlacklisted() {
      return this.messageWorldBlacklisted;
   }

   public String getMessageAlreadyInProgress() {
      return this.messageAlreadyInProgress;
   }

   public String getMessageCooldownActive() {
      return this.messageCooldownActive;
   }

   public String getMessageConfirmWarning() {
      return this.messageConfirmWarning;
   }

   public String getMessageConfirmPrompt() {
      return this.messageConfirmPrompt;
   }

   public String formatMessage(String message, String block, long count, double percent, double seconds) {
      return message.replace("{block}", block)
         .replace("{count}", String.format("%,d", count))
         .replace("{percent}", String.format("%.1f", percent))
         .replace("{seconds}", String.format("%.2f", seconds));
   }

   public String formatProgress(String format, String block, long count, double percent, int processed, int total) {
      return format.replace("{block}", block)
         .replace("{count}", String.format("%,d", count))
         .replace("{percent}", String.format("%.1f", percent))
         .replace("{processed}", String.valueOf(processed))
         .replace("{total}", String.valueOf(total));
   }
}
