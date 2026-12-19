package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.extinction.MobExtinctionManager;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntitySpawnEvent;
import org.bukkit.event.world.EntitiesLoadEvent;

/**
 * Blocks every spawn path for mob types that are marked extinct:
 * natural spawning, spawners, spawn eggs, commands, chunk generation and
 * structures all end up as an EntitySpawnEvent (CreatureSpawnEvent extends it).
 * Already existing mobs are removed when their chunk loads.
 */
public class ExtinctionSpawnListener implements Listener {
   private final CarvsBlockBreak plugin;

   public ExtinctionSpawnListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onEntitySpawn(EntitySpawnEvent event) {
      MobExtinctionManager manager = this.plugin.getMobExtinctionManager();
      if (manager.isExtinct(event.getEntityType())) {
         event.setCancelled(true);
      }
   }

   @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
   public void onEntitiesLoad(EntitiesLoadEvent event) {
      MobExtinctionManager manager = this.plugin.getMobExtinctionManager();

      for (Entity entity : event.getEntities()) {
         if (manager.isExtinct(entity.getType())) {
            entity.remove();
         }
      }
   }
}
