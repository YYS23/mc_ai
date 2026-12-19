package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockDamageAbortEvent;
import org.bukkit.event.block.BlockDamageEvent;
import org.bukkit.scheduler.BukkitRunnable;

public class BlockCrackListener implements Listener {
   private final CarvsBlockBreak plugin;
   private final Map<UUID, BlockCrackListener.AnimationData> activeAnimations = new ConcurrentHashMap<>();
   private static final AtomicInteger SOURCE_ID_COUNTER = new AtomicInteger(-1073741824);
   private static final int DEFAULT_SCAN_RADIUS = 10;
   private static final int DEFAULT_MAX_ANIMATED_BLOCKS = 200;
   private final Map<UUID, Integer> playerMaxBlocks = new ConcurrentHashMap<>();
   private final Map<UUID, Integer> playerScanRadius = new ConcurrentHashMap<>();

   public BlockCrackListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.MONITOR,
      ignoreCancelled = true
   )
   public void onBlockDamage(BlockDamageEvent event) {
      final Player player = event.getPlayer();
      Block damagedBlock = event.getBlock();
      final Material targetMaterial = damagedBlock.getType();
      final World world = damagedBlock.getWorld();
      if (!targetMaterial.isAir() && !event.getInstaBreak()) {
         final int bx = damagedBlock.getX();
         final int by = damagedBlock.getY();
         final int bz = damagedBlock.getZ();
         BlockCrackListener.AnimationData existing = this.activeAnimations.get(player.getUniqueId());
         if (existing == null || existing.blockX() != bx || existing.blockY() != by || existing.blockZ() != bz) {
            if (existing != null) {
               this.cancelAnimation(player, world);
            }

            int scanRadius = this.playerScanRadius.getOrDefault(player.getUniqueId(), 10);
            int minX = bx - scanRadius;
            int maxX = bx + scanRadius;
            int minZ = bz - scanRadius;
            int maxZ = bz + scanRadius;
            int minY = Math.max(world.getMinHeight(), by - scanRadius);
            int maxY = Math.min(world.getMaxHeight() - 1, by + scanRadius);
            List<Location> allMatches = new ArrayList<>();

            for (int x = minX; x <= maxX; x++) {
               for (int z = minZ; z <= maxZ; z++) {
                  for (int y = minY; y <= maxY; y++) {
                     if ((x != bx || y != by || z != bz) && world.getBlockAt(x, y, z).getType() == targetMaterial) {
                        allMatches.add(new Location(world, x, y, z));
                     }
                  }
               }
            }

            if (!allMatches.isEmpty()) {
               allMatches.sort(
                  (a, b) -> {
                     double distA = (a.getBlockX() - bx) * (a.getBlockX() - bx)
                        + (a.getBlockY() - by) * (a.getBlockY() - by)
                        + (a.getBlockZ() - bz) * (a.getBlockZ() - bz);
                     double distB = (b.getBlockX() - bx) * (b.getBlockX() - bx)
                        + (b.getBlockY() - by) * (b.getBlockY() - by)
                        + (b.getBlockZ() - bz) * (b.getBlockZ() - bz);
                     return Double.compare(distA, distB);
                  }
               );
               int maxBlocks = this.playerMaxBlocks.getOrDefault(player.getUniqueId(), 200);
               final List<Location> matchingLocations = allMatches.size() > maxBlocks ? allMatches.subList(0, maxBlocks) : allMatches;
               final int[] sourceIds = new int[matchingLocations.size()];

               for (int i = 0; i < sourceIds.length; i++) {
                  sourceIds[i] = SOURCE_ID_COUNTER.getAndIncrement();
               }

               BukkitRunnable task = new BukkitRunnable() {
                  float progress = 0.0F;

                  public void run() {
                     if (player.isOnline() && world.getBlockAt(bx, by, bz).getType() == targetMaterial) {
                        this.progress += 0.05F;
                        if (this.progress > 0.9F) {
                           this.progress = 0.9F;
                        }

                        Collection<Player> viewers = world.getPlayers();

                        for (int i = 0; i < matchingLocations.size(); i++) {
                           for (Player viewer : viewers) {
                              viewer.sendBlockDamage(matchingLocations.get(i), this.progress, sourceIds[i]);
                           }
                        }
                     } else {
                        BlockCrackListener.this.resetAll(world, matchingLocations, sourceIds);
                        BlockCrackListener.this.activeAnimations.remove(player.getUniqueId());
                        this.cancel();
                     }
                  }
               };
               this.activeAnimations.put(player.getUniqueId(), new BlockCrackListener.AnimationData(task, matchingLocations, sourceIds, bx, by, bz));
               task.runTaskTimer(this.plugin, 2L, 2L);
            }
         }
      }
   }

   @EventHandler(
      priority = EventPriority.MONITOR
   )
   public void onBlockDamageAbort(BlockDamageAbortEvent event) {
      this.cancelAnimation(event.getPlayer(), event.getBlock().getWorld());
   }

   private void cancelAnimation(Player player, World world) {
      BlockCrackListener.AnimationData data = this.activeAnimations.remove(player.getUniqueId());
      if (data != null) {
         try {
            data.task().cancel();
         } catch (IllegalStateException var5) {
         }

         this.resetAll(world, data.locations(), data.sourceIds());
      }
   }

   public int getMaxBlocks(Player player) {
      return this.playerMaxBlocks.getOrDefault(player.getUniqueId(), 200);
   }

   public void setMaxBlocks(Player player, int max) {
      this.playerMaxBlocks.put(player.getUniqueId(), max);
   }

   public int getScanRadius(Player player) {
      return this.playerScanRadius.getOrDefault(player.getUniqueId(), 10);
   }

   public void setScanRadius(Player player, int radius) {
      this.playerScanRadius.put(player.getUniqueId(), radius);
   }

   private void resetAll(World world, List<Location> locations, int[] sourceIds) {
      Collection<Player> viewers = world.getPlayers();

      for (int i = 0; i < locations.size(); i++) {
         for (Player viewer : viewers) {
            viewer.sendBlockDamage(locations.get(i), 0.0F, sourceIds[i]);
         }
      }
   }

   private record AnimationData(BukkitRunnable task, List<Location> locations, int[] sourceIds, int blockX, int blockY, int blockZ) {
   }
}
