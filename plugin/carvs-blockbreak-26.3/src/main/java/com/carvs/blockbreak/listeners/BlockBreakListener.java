package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.config.PluginConfig;
import com.carvs.blockbreak.extinction.BlockExtinctionManager;
import com.carvs.blockbreak.queue.DestructionManager;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;

public class BlockBreakListener implements Listener {
   private final CarvsBlockBreak plugin;
   private final Map<UUID, Long> pendingConfirmations;

   public BlockBreakListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
      this.pendingConfirmations = new HashMap<>();
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBlockBreak(BlockBreakEvent event) {
      Player player = event.getPlayer();
      PluginConfig config = this.plugin.getPluginConfig();
      World world = player.getWorld();
      if (config.isWorldBlacklisted(world.getName())) {
         String msg = config.getMessageWorldBlacklisted();
         if (!msg.isEmpty()) {
            player.sendMessage(Component.text(msg).color(NamedTextColor.RED));
         }
         return;
      }

      if (config.isRequireConfirmation()) {
         if (!this.hasPendingConfirmation(player)) {
            this.setPendingConfirmation(player);
            String warning = config.getMessageConfirmWarning();
            if (!warning.isEmpty()) {
               player.sendMessage(Component.text(warning).color(NamedTextColor.RED));
            }

            String prompt = config.getMessageConfirmPrompt();
            if (!prompt.isEmpty()) {
               player.sendMessage(Component.text(prompt).color(NamedTextColor.YELLOW));
            }

            return;
         }

         this.clearPendingConfirmation(player);
      }

      FileConfiguration raw = this.plugin.getConfig();
      Material brokenBlockType = event.getBlock().getType();

      if (!raw.getBoolean("block-extinction.enabled", true)) {
         this.runLegacySweep(event, player, config, world, brokenBlockType);
         return;
      }

      BlockExtinctionManager manager = this.plugin.getBlockExtinctionManager();
      Location blockLocation = event.getBlock().getLocation();
      DestructionManager destructionManager = this.plugin.getDestructionManager();
      int dropRadius = destructionManager.getDropRadius(player);
      int maxDrops = destructionManager.getMaxDrops(player);
      boolean firstTime = manager.markExtinct(brokenBlockType, blockLocation, dropRadius, maxDrops);

      // The block you actually break still drops normally; only the passive scrub
      // of remote chunks stays silent so the world doesn't explode into item entities.
      if (!raw.getBoolean("block-extinction.drop-broken-block", true)) {
         event.setDropItems(false);
      }

      String blockName = brokenBlockType.name();
      if (firstTime) {
         if (raw.getBoolean("block-extinction.clear-loaded-chunks", true)) {
            manager.queueLoadedChunks();
         }

         String startMessage = config.getMessageStart();
         if (!startMessage.isEmpty()) {
            player.sendMessage(Component.text(startMessage.replace("{block}", blockName)).color(NamedTextColor.DARK_RED));
         }

         this.plugin.getServer().broadcast(Component.text("☠ " + blockName + " 已绝迹，世界上不再存在").color(NamedTextColor.DARK_RED));
         this.plugin
            .getLogger()
            .info("Player " + player.getName() + " made " + blockName + " extinct, " + manager.getQueueSize() + " chunk(s) queued for scrubbing");
      } else {
         manager.queueChunk(event.getBlock().getChunk());
         player.sendMessage(Component.text("☠ " + blockName + " 已绝迹").color(NamedTextColor.DARK_RED));
      }
   }

   private void runLegacySweep(BlockBreakEvent event, Player player, PluginConfig config, World world, Material brokenBlockType) {
      DestructionManager destructionManager = this.plugin.getDestructionManager();
      if (destructionManager.isDestructionInProgress(world) && !config.isAllowDuringDestruction()) {
         String msg = config.getMessageAlreadyInProgress();
         if (!msg.isEmpty()) {
            double progress = destructionManager.getProgress(world) * 100.0;
            String message = msg.replace("{percent}", String.format("%.1f", progress));
            player.sendMessage(Component.text(message).color(NamedTextColor.YELLOW));
         }
         return;
      }

      Location blockLocation = event.getBlock().getLocation();
      Material targetMaterial = config.isMatchBlockType() ? brokenBlockType : null;
      String targetName = targetMaterial != null ? targetMaterial.name() : "ALL BLOCKS";
      String startMessage = config.getMessageStart();
      if (!startMessage.isEmpty()) {
         player.sendMessage(Component.text(startMessage.replace("{block}", targetName)).color(NamedTextColor.DARK_RED));
      }

      this.plugin
         .getLogger()
         .info("Player " + player.getName() + " triggered removal of " + targetName + " in " + world.getName() + " (radius: " + config.getRadius() + ")");
      destructionManager.startDestruction(world, player, targetMaterial, blockLocation);
   }

   private boolean hasPendingConfirmation(Player player) {
      Long confirmTime = this.pendingConfirmations.get(player.getUniqueId());
      if (confirmTime == null) {
         return false;
      } else {
         long elapsed = System.currentTimeMillis() - confirmTime;
         if (elapsed > 5000L) {
            this.pendingConfirmations.remove(player.getUniqueId());
            return false;
         } else {
            return true;
         }
      }
   }

   private void setPendingConfirmation(Player player) {
      this.pendingConfirmations.put(player.getUniqueId(), System.currentTimeMillis());
   }

   private void clearPendingConfirmation(Player player) {
      this.pendingConfirmations.remove(player.getUniqueId());
   }
}
