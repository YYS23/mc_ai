package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.config.PluginConfig;
import com.carvs.blockbreak.extinction.BlockExtinctionManager;
import com.carvs.blockbreak.queue.DestructionManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerBucketFillEvent;

/**
 * Scooping a bucket counts as wiping out the fluid: water and lava go through
 * the same extinction manager as broken blocks (lazy per-chunk scrubbing) instead
 * of the old 3000-radius world sweep, which took hours and could be started
 * again on every scoop.
 */
public class BucketListener implements Listener {
   private final CarvsBlockBreak plugin;

   public BucketListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onBucketFill(PlayerBucketFillEvent event) {
      Player player = event.getPlayer();
      PluginConfig config = this.plugin.getPluginConfig();
      World world = player.getWorld();
      if (config.isWorldBlacklisted(world.getName())) {
         return;
      }

      Material resultBucket = event.getItemStack().getType();
      Material fluidMaterial;
      if (resultBucket == Material.WATER_BUCKET) {
         fluidMaterial = Material.WATER;
      } else if (resultBucket == Material.LAVA_BUCKET) {
         fluidMaterial = Material.LAVA;
      } else {
         return;
      }

      BlockExtinctionManager extinction = this.plugin.getBlockExtinctionManager();
      if (extinction.isExtinct(fluidMaterial)) {
         player.sendMessage(Component.text(fluidMaterial.name() + " is already extinct").color(NamedTextColor.GRAY));
         return;
      }

      DestructionManager destructionManager = this.plugin.getDestructionManager();
      int dropRadius = destructionManager.getDropRadius(player);
      int maxDrops = destructionManager.getMaxDrops(player);
      boolean added = extinction.markExtinct(
         fluidMaterial, event.getBlockClicked().getLocation(), dropRadius, maxDrops
      );
      if (!added) {
         return;
      }

      extinction.queueLoadedChunks();

      String startMessage = config.getMessageStart();
      if (!startMessage.isEmpty()) {
         player.sendMessage(Component.text(startMessage.replace("{block}", fluidMaterial.name())).color(NamedTextColor.DARK_RED));
      }

      this.plugin
         .getLogger()
         .info("Player " + player.getName() + " triggered extinction of " + fluidMaterial.name() + " in " + world.getName() + " via bucket collection");
   }
}
