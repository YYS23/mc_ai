package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.config.PluginConfig;
import com.carvs.blockbreak.queue.DestructionManager;
import java.util.HashSet;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Creeper;
import org.bukkit.entity.EnderDragon;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityExplodeEvent;

public class ExplosionListener implements Listener {
   private final CarvsBlockBreak plugin;

   public ExplosionListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityExplode(EntityExplodeEvent event) {
      if (event.getEntity() != null) {
         boolean isCreeper = event.getEntity() instanceof Creeper;
         boolean isDragon = event.getEntity() instanceof EnderDragon;
         if (isCreeper || isDragon) {
            PluginConfig config = this.plugin.getPluginConfig();
            World world = event.getLocation().getWorld();
            if (world != null) {
               if (!config.isWorldBlacklisted(world.getName())) {
                  Set<Material> explodedTypes = new HashSet<>();

                  for (Block block : event.blockList()) {
                     Material type = block.getType();
                     if (type != Material.AIR && type != Material.CAVE_AIR && type != Material.VOID_AIR) {
                        explodedTypes.add(type);
                     }
                  }

                  if (!explodedTypes.isEmpty()) {
                     DestructionManager destructionManager = this.plugin.getDestructionManager();
                     Location center = event.getLocation();
                     String entityName = event.getEntity().getType().name();
                     String targetNames = explodedTypes.stream().map(Enum::name).reduce((a, b) -> a + ", " + b).orElse("UNKNOWN");
                     this.plugin
                        .getLogger()
                        .info(
                           "Explosion by "
                              + entityName
                              + " triggered removal of ["
                              + targetNames
                              + "] in "
                              + world.getName()
                              + " (radius: "
                              + config.getRadius()
                              + ")"
                        );
                     if (isDragon) {
                        destructionManager.startDestruction(world, null, explodedTypes, center);
                     } else {
                        for (Material material : explodedTypes) {
                           destructionManager.startDestruction(world, null, material, center);
                        }
                     }

                     for (Player player : world.getPlayers()) {
                        if (player.getLocation().distance(center) < 200.0) {
                           player.sendMessage(Component.text("☠ Explosion triggered removal of [" + targetNames + "]!").color(NamedTextColor.DARK_RED));
                        }
                     }
                  }
               }
            }
         }
      }
   }
}
