package com.carvs.blockbreak.queue;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.config.PluginConfig;
import java.io.File;
import java.io.RandomAccessFile;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import net.kyori.adventure.bossbar.BossBar;
import net.kyori.adventure.bossbar.BossBar.Color;
import net.kyori.adventure.bossbar.BossBar.Overlay;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.HeightMap;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.Waterlogged;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

public class ChunkDestructionTask {
   private final CarvsBlockBreak plugin;
   private final World world;
   private final Player initiator;
   private final Runnable onComplete;
   private final PluginConfig config;
   private final Set<Material> targetMaterials;
   private final Location center;
   private final int radius;
   private final int dropRadius;
   private final int maxDrops;
   private final AtomicLong totalDrops;
   private final List<ChunkDestructionTask.ChunkPosition> chunkList;
   private final AtomicInteger chunkIndex;
   private final AtomicInteger processedChunks;
   private final AtomicLong blocksDestroyed;
   private final AtomicInteger skippedChunks;
   private final AtomicInteger emptyChunks;
   private int totalChunks;
   private long startTime;
   private BukkitTask task;
   private BossBar bossBar;
   private boolean cancelled;
   private int lastLoggedChunk;

   public ChunkDestructionTask(CarvsBlockBreak plugin, World world, Player initiator, Set<Material> targetMaterials, Location center, Runnable onComplete) {
      this(
         plugin,
         world,
         initiator,
         targetMaterials,
         center,
         plugin.getPluginConfig().getRadius(),
         plugin.getPluginConfig().getDefaultDropRadius(),
         plugin.getPluginConfig().getDefaultMaxDrops(),
         onComplete
      );
   }

   public ChunkDestructionTask(
      CarvsBlockBreak plugin, World world, Player initiator, Set<Material> targetMaterials, Location center, int radius, Runnable onComplete
   ) {
      this(
         plugin,
         world,
         initiator,
         targetMaterials,
         center,
         radius,
         plugin.getPluginConfig().getDefaultDropRadius(),
         plugin.getPluginConfig().getDefaultMaxDrops(),
         onComplete
      );
   }

   public ChunkDestructionTask(
      CarvsBlockBreak plugin, World world, Player initiator, Set<Material> targetMaterials, Location center, int dropRadius, int maxDrops, Runnable onComplete
   ) {
      this(plugin, world, initiator, targetMaterials, center, plugin.getPluginConfig().getRadius(), dropRadius, maxDrops, onComplete);
   }

   public ChunkDestructionTask(
      CarvsBlockBreak plugin,
      World world,
      Player initiator,
      Set<Material> targetMaterials,
      Location center,
      int radius,
      int dropRadius,
      int maxDrops,
      Runnable onComplete
   ) {
      this.plugin = plugin;
      this.world = world;
      this.initiator = initiator;
      this.targetMaterials = targetMaterials;
      this.center = center;
      this.onComplete = onComplete;
      this.config = plugin.getPluginConfig();
      this.radius = radius;
      this.dropRadius = dropRadius;
      this.maxDrops = maxDrops;
      this.totalDrops = new AtomicLong(0L);
      this.chunkList = new ArrayList<>();
      this.chunkIndex = new AtomicInteger(0);
      this.processedChunks = new AtomicInteger(0);
      this.blocksDestroyed = new AtomicLong(0L);
      this.skippedChunks = new AtomicInteger(0);
      this.emptyChunks = new AtomicInteger(0);
      this.cancelled = false;
      this.lastLoggedChunk = 0;
   }

   public void start() {
      this.startTime = System.currentTimeMillis();
      this.queueAllWorldChunks();
      if (this.chunkList.isEmpty()) {
         this.plugin.getLogger().warning("No chunks to process in world: " + this.world.getName());
         this.onComplete.run();
      } else {
         if (this.config.isStartSoundEnabled() && this.initiator != null && this.initiator.isOnline()) {
            this.initiator.playSound(this.initiator.getLocation(), Sound.ENTITY_WITHER_SPAWN, 1.0F, 0.5F);
         }

         if (this.config.isBossBarEnabled()) {
            this.createBossBar();
         }

         String targetName = this.targetMaterials != null && !this.targetMaterials.isEmpty()
            ? this.targetMaterials.stream().map(Enum::name).reduce((a, b) -> a + ", " + b).orElse("ALL BLOCKS")
            : "ALL BLOCKS";
         this.plugin
            .getLogger()
            .info(
               "Starting removal of " + targetName + " in " + this.totalChunks + " chunks within " + this.radius + " block radius in " + this.world.getName()
            );
         this.task = (new BukkitRunnable() {
            public void run() {
               if (ChunkDestructionTask.this.cancelled) {
                  ChunkDestructionTask.this.cleanup();
                  this.cancel();
               } else {
                  ChunkDestructionTask.this.processChunks();
                  ChunkDestructionTask.this.preloadChunks();
                  if (ChunkDestructionTask.this.chunkIndex.get() >= ChunkDestructionTask.this.chunkList.size()) {
                     ChunkDestructionTask.this.complete();
                     this.cancel();
                  }
               }
            }
         }).runTaskTimer(this.plugin, 0L, this.config.getTickDelay());
      }
   }

   private void queueAllWorldChunks() {
      int centerX = this.center.getBlockX();
      int centerZ = this.center.getBlockZ();
      int centerChunkX = centerX >> 4;
      int centerChunkZ = centerZ >> 4;
      int minChunkX = centerX - this.radius >> 4;
      int maxChunkX = centerX + this.radius >> 4;
      int minChunkZ = centerZ - this.radius >> 4;
      int maxChunkZ = centerZ + this.radius >> 4;
      Set<Long> existingChunks = new HashSet<>();
      File regionDir = new File(this.world.getWorldFolder(), "region");
      if (regionDir.isDirectory()) {
         File[] regionFiles = regionDir.listFiles((dir, namex) -> namex.endsWith(".mca"));
         if (regionFiles != null) {
            for (File regionFile : regionFiles) {
               String name = regionFile.getName();
               String[] parts = name.split("\\.");
               if (parts.length >= 4) {
                  int regionX;
                  int regionZ;
                  try {
                     regionX = Integer.parseInt(parts[1]);
                     regionZ = Integer.parseInt(parts[2]);
                  } catch (NumberFormatException var30) {
                     continue;
                  }

                  try (RandomAccessFile raf = new RandomAccessFile(regionFile, "r")) {
                     if (raf.length() >= 4096L) {
                        byte[] header = new byte[4096];
                        raf.readFully(header);

                        for (int localX = 0; localX < 32; localX++) {
                           for (int localZ = 0; localZ < 32; localZ++) {
                              int headerIndex = 4 * (localX + localZ * 32);
                              int offset = (header[headerIndex] & 255) << 16 | (header[headerIndex + 1] & 255) << 8 | header[headerIndex + 2] & 255;
                              int sectorCount = header[headerIndex + 3] & 255;
                              if (offset != 0 && sectorCount != 0) {
                                 int cx = regionX * 32 + localX;
                                 int cz = regionZ * 32 + localZ;
                                 existingChunks.add(chunkKey(cx, cz));
                              }
                           }
                        }
                     }
                  } catch (Exception var32) {
                     for (int localX = 0; localX < 32; localX++) {
                        for (int localZx = 0; localZx < 32; localZx++) {
                           existingChunks.add(chunkKey(regionX * 32 + localX, regionZ * 32 + localZx));
                        }
                     }
                  }
               }
            }
         }
      }

      List<ChunkDestructionTask.ChunkPosition> existingList = new ArrayList<>();
      List<ChunkDestructionTask.ChunkPosition> generateList = new ArrayList<>();

      for (int cx = minChunkX; cx <= maxChunkX; cx++) {
         for (int cz = minChunkZ; cz <= maxChunkZ; cz++) {
            if (existingChunks.contains(chunkKey(cx, cz))) {
               existingList.add(new ChunkDestructionTask.ChunkPosition(cx, cz));
            } else {
               generateList.add(new ChunkDestructionTask.ChunkPosition(cx, cz));
            }
         }
      }

      Comparator<ChunkDestructionTask.ChunkPosition> distComparator = (a, b) -> {
         int distA = (a.x() - centerChunkX) * (a.x() - centerChunkX) + (a.z() - centerChunkZ) * (a.z() - centerChunkZ);
         int distB = (b.x() - centerChunkX) * (b.x() - centerChunkX) + (b.z() - centerChunkZ) * (b.z() - centerChunkZ);
         return Integer.compare(distA, distB);
      };
      existingList.sort(distComparator);
      generateList.sort(distComparator);
      this.chunkList.addAll(existingList);
      this.chunkList.addAll(generateList);
      this.totalChunks = this.chunkList.size();
      this.plugin
         .getLogger()
         .info(
            "Queued "
               + this.totalChunks
               + " chunks ("
               + existingList.size()
               + " existing + "
               + generateList.size()
               + " to generate) in world "
               + this.world.getName()
         );
   }

   private static long chunkKey(int x, int z) {
      return (long)x << 32 | z & 4294967295L;
   }

   private void preloadChunks() {
      int start = this.chunkIndex.get();
      int end = Math.min(start + 50, this.chunkList.size());

      for (int i = start; i < end; i++) {
         ChunkDestructionTask.ChunkPosition pos = this.chunkList.get(i);
         if (!this.world.isChunkLoaded(pos.x(), pos.z())) {
            this.world.getChunkAtAsync(pos.x(), pos.z());
         }
      }
   }

   private void processChunks() {
      long startNanos = System.nanoTime();
      long budgetNanos = this.config.getMaxMsPerTick() * 1000000L;
      int maxChunks = this.config.getChunksPerTick();
      int chunksProcessed = 0;

      while (chunksProcessed < maxChunks) {
         int idx = this.chunkIndex.getAndIncrement();
         if (idx >= this.chunkList.size()) {
            break;
         }

         ChunkDestructionTask.ChunkPosition pos = this.chunkList.get(idx);
         if (!this.world.isChunkLoaded(pos.x(), pos.z())) {
            if (this.config.isLoadedChunksOnly()) {
               this.skippedChunks.incrementAndGet();
               this.processedChunks.incrementAndGet();
               chunksProcessed++;
               continue;
            }

            this.world.loadChunk(pos.x(), pos.z(), true);
         }

         Chunk chunk = this.world.getChunkAt(pos.x(), pos.z());
         long destroyed = this.destroyChunkBlocks(chunk);
         if (destroyed == 0L) {
            this.emptyChunks.incrementAndGet();
         }

         this.blocksDestroyed.addAndGet(destroyed);
         this.processedChunks.incrementAndGet();
         chunksProcessed++;
         if (System.nanoTime() - startNanos > budgetNanos) {
            break;
         }
      }

      this.updateFeedback();
   }

   private long destroyChunkBlocks(Chunk chunk) {
      long destroyed = 0L;
      int minY = this.world.getMinHeight();
      int centerX = this.center.getBlockX();
      int centerZ = this.center.getBlockZ();
      ChunkSnapshot snapshot = chunk.getChunkSnapshot();
      boolean targetSpecific = this.targetMaterials != null && !this.targetMaterials.isEmpty();
      boolean removeWaterlogged = !targetSpecific || this.targetMaterials.contains(Material.WATER);

      for (int x = 0; x < 16; x++) {
         for (int z = 0; z < 16; z++) {
            int worldX = (chunk.getX() << 4) + x;
            int worldZ = (chunk.getZ() << 4) + z;
            int dx = Math.abs(worldX - centerX);
            int dz = Math.abs(worldZ - centerZ);
            boolean withinDropRadius = dx <= this.dropRadius && dz <= this.dropRadius;
            int highestY = this.world.getHighestBlockYAt(worldX, worldZ, HeightMap.WORLD_SURFACE);

            for (int y = highestY; y >= minY; y--) {
               Material blockType = snapshot.getBlockType(x, y, z);
               if (blockType != Material.AIR && blockType != Material.CAVE_AIR && blockType != Material.VOID_AIR) {
                  if (!targetSpecific || this.targetMaterials.contains(blockType)) {
                     Block block = chunk.getBlock(x, y, z);
                     boolean isFluid = blockType == Material.WATER || blockType == Material.LAVA || blockType == Material.BUBBLE_COLUMN;
                     if (isFluid || !withinDropRadius || this.maxDrops >= 0 && this.totalDrops.get() >= this.maxDrops) {
                        block.setType(Material.AIR, false);
                     } else {
                        block.breakNaturally();
                        this.totalDrops.incrementAndGet();
                     }

                     destroyed++;
                  } else if (removeWaterlogged) {
                     Block check = chunk.getBlock(x, y, z);
                     if (check.getBlockData() instanceof Waterlogged wl && wl.isWaterlogged()) {
                        wl.setWaterlogged(false);
                        check.setBlockData(wl, false);
                     }
                  }
               }
            }
         }
      }

      return destroyed;
   }

   private void updateFeedback() {
      double progress = this.getProgress();
      int processed = this.processedChunks.get();
      String targetName = this.getTargetName();
      if (this.bossBar != null) {
         this.bossBar.progress((float)Math.min(1.0, progress));
         String bossBarText = this.config
            .formatProgress(this.config.getBossBarFormat(), targetName, this.blocksDestroyed.get(), progress * 100.0, processed, this.totalChunks);
         this.bossBar.name(Component.text(bossBarText).color(NamedTextColor.RED));
      }

      if (this.config.isActionBarEnabled() && this.initiator != null && this.initiator.isOnline()) {
         String actionBarText = this.config
            .formatProgress(this.config.getActionBarFormat(), targetName, this.blocksDestroyed.get(), progress * 100.0, processed, this.totalChunks);
         this.initiator.sendActionBar(Component.text(actionBarText).color(NamedTextColor.RED));
      }

      if (this.config.isConsoleLogEnabled()) {
         int interval = this.config.getConsoleLogInterval();
         if (processed - this.lastLoggedChunk >= interval) {
            int skipped = this.skippedChunks.get();
            int empty = this.emptyChunks.get();
            String extra = "";
            if (skipped > 0) {
               extra = extra + ", " + skipped + " skipped";
            }

            if (empty > 0) {
               extra = extra + ", " + empty + " empty";
            }

            this.plugin
               .getLogger()
               .info(
                  String.format(
                     "[%s] Progress: %.1f%% (%d/%d chunks, %,d %s removed%s)",
                     this.world.getName(),
                     progress * 100.0,
                     processed,
                     this.totalChunks,
                     this.blocksDestroyed.get(),
                     targetName,
                     extra
                  )
               );
            this.lastLoggedChunk = processed;
         }
      }
   }

   private void createBossBar() {
      Color barColor = switch (this.config.getBossBarColor()) {
         case PINK -> Color.PINK;
         case BLUE -> Color.BLUE;
         case GREEN -> Color.GREEN;
         case YELLOW -> Color.YELLOW;
         case PURPLE -> Color.PURPLE;
         case WHITE -> Color.WHITE;
         default -> Color.RED;
      };
      String targetName = this.getTargetName();
      String initText = this.config.getBossBarInitFormat().replace("{block}", targetName);
      this.bossBar = BossBar.bossBar(Component.text(initText).color(NamedTextColor.RED), 0.0F, barColor, Overlay.PROGRESS);

      for (Player player : this.world.getPlayers()) {
         player.showBossBar(this.bossBar);
      }
   }

   private void complete() {
      long elapsed = System.currentTimeMillis() - this.startTime;
      double seconds = elapsed / 1000.0;
      String targetName = this.getTargetName();
      int scanned = this.totalChunks - this.skippedChunks.get();
      this.plugin
         .getLogger()
         .info(
            String.format(
               "Removal complete for %s! Removed %,d %s in %d/%d chunks (%.2f seconds, %d skipped, %d empty)",
               this.world.getName(),
               this.blocksDestroyed.get(),
               targetName,
               scanned,
               this.totalChunks,
               seconds,
               this.skippedChunks.get(),
               this.emptyChunks.get()
            )
         );
      if (this.config.isEndSoundEnabled() && this.initiator != null && this.initiator.isOnline()) {
         this.initiator.playSound(this.initiator.getLocation(), Sound.ENTITY_ENDER_DRAGON_DEATH, 1.0F, 1.0F);
      }

      if (this.initiator != null && this.initiator.isOnline()) {
         String completeMsg = this.config.getMessageComplete();
         if (!completeMsg.isEmpty()) {
            this.initiator.sendMessage(Component.text(completeMsg).color(NamedTextColor.GREEN));
         }

         String detailsFormat = this.config.getMessageCompleteDetails();
         if (!detailsFormat.isEmpty()) {
            String detailsMessage = this.config.formatMessage(detailsFormat, targetName, this.blocksDestroyed.get(), 100.0, seconds);
            this.initiator.sendMessage(Component.text(detailsMessage).color(NamedTextColor.GRAY));
         }
      }

      this.cleanup();
      this.onComplete.run();
   }

   public void cancel() {
      this.cancelled = true;
      if (this.task != null && !this.task.isCancelled()) {
         this.task.cancel();
      }

      this.cleanup();
   }

   private void cleanup() {
      if (this.bossBar != null) {
         for (Player player : this.world.getPlayers()) {
            player.hideBossBar(this.bossBar);
         }

         this.bossBar = null;
      }
   }

   public double getProgress() {
      return this.totalChunks == 0 ? 1.0 : (double)this.processedChunks.get() / this.totalChunks;
   }

   public DestructionManager.DestructionStats getStats() {
      return new DestructionManager.DestructionStats(
         this.totalChunks, this.processedChunks.get(), this.blocksDestroyed.get(), this.startTime, this.getProgress()
      );
   }

   public Set<Material> getTargetMaterials() {
      return this.targetMaterials;
   }

   private String getTargetName() {
      return this.targetMaterials != null && !this.targetMaterials.isEmpty()
         ? this.targetMaterials.stream().map(Enum::name).reduce((a, b) -> a + ", " + b).orElse("blocks")
         : "blocks";
   }

   private record ChunkPosition(int x, int z) {
   }
}
