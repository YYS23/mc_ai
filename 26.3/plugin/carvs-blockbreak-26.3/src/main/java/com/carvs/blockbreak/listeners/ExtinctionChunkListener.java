package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkPopulateEvent;

/**
 * Queues every chunk the server loads (player movement, chunk generation,
 * forced loads) so the scrubber can erase extinct block types from it.
 * The queue insert is delayed one tick because ChunkLoadEvent fires while the
 * chunk is still being populated and reports isLoaded() == false.
 */
public class ExtinctionChunkListener implements Listener {
   private final CarvsBlockBreak plugin;

   public ExtinctionChunkListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onChunkLoad(ChunkLoadEvent event) {
      FileConfiguration config = this.plugin.getConfig();
      if (!config.getBoolean("block-extinction.enabled", true)) {
         return;
      }

      if (!config.getBoolean("block-extinction.clear-on-chunk-load", true)) {
         return;
      }

      Chunk chunk = event.getChunk();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.plugin.getBlockExtinctionManager().queueChunk(chunk), 1L);
   }

   /**
    * Terrain generation finishes after ChunkLoadEvent, so new far-away chunks get
    * queued here as well; otherwise their trees/grass would stay untouched.
    */
   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onChunkPopulate(ChunkPopulateEvent event) {
      FileConfiguration config = this.plugin.getConfig();
      if (!config.getBoolean("block-extinction.enabled", true)) {
         return;
      }

      if (!config.getBoolean("block-extinction.clear-on-chunk-load", true)) {
         return;
      }

      Chunk chunk = event.getChunk();
      Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.plugin.getBlockExtinctionManager().queueChunk(chunk), 1L);
   }
}
