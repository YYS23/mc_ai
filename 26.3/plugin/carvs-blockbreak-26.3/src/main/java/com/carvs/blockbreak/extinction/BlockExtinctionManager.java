package com.carvs.blockbreak.extinction;

import com.carvs.blockbreak.CarvsBlockBreak;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.ChunkSnapshot;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.persistence.PersistentDataType;

/**
 * Remembers block types that were wiped out and scrubs them from chunks as they
 * load. Unlike the old radius sweep this has no distance limit: every chunk the
 * player visits (including freshly generated terrain) gets cleaned, so the
 * block is gone from the whole save, not just a 6000x6000 square.
 */
public class BlockExtinctionManager {
   private final CarvsBlockBreak plugin;
   private final NamespacedKey key;
   private final Set<Material> extinct = ConcurrentHashMap.newKeySet();
   private final Queue<QueueEntry> queue = new ConcurrentLinkedQueue<>();
   private final Map<Material, ExtinctionOrigin> origins = new ConcurrentHashMap<>();
   private final AtomicInteger scrubbedChunks = new AtomicInteger();
   private final AtomicInteger removedBlocks = new AtomicInteger();

   private static final class QueueEntry {
      private final Chunk chunk;
      private int attempts;

      private QueueEntry(Chunk chunk) {
         this.chunk = chunk;
      }
   }

   public static final class ExtinctionOrigin {
      private final Location center;
      private final int dropRadius;
      private final int maxDrops;
      private final AtomicInteger dropped = new AtomicInteger();

      public ExtinctionOrigin(Location center, int dropRadius, int maxDrops) {
         this.center = center.clone();
         this.dropRadius = dropRadius;
         this.maxDrops = maxDrops;
      }
   }

   public BlockExtinctionManager(CarvsBlockBreak plugin) {
      this.plugin = plugin;
      this.key = new NamespacedKey(plugin, "extinct_blocks");
      this.load();
   }

   private void load() {
      World world = this.storageWorld();
      if (world == null) {
         return;
      }

      List<String> stored = world.getPersistentDataContainer().get(this.key, PersistentDataType.LIST.strings());
      if (stored == null) {
         return;
      }

      for (String name : stored) {
         Material material = Material.matchMaterial(name);
         if (material != null && material.isBlock()) {
            this.extinct.add(material);
         }
      }

      this.plugin.getLogger().info("Loaded " + this.extinct.size() + " extinct block type(s): " + this.extinct);
   }

   public void save() {
      World world = this.storageWorld();
      if (world == null) {
         return;
      }

      List<String> names = new ArrayList<>();
      for (Material material : this.extinct) {
         names.add(material.name());
      }

      Collections.sort(names);
      world.getPersistentDataContainer().set(this.key, PersistentDataType.LIST.strings(), names);
   }

   private World storageWorld() {
      List<World> worlds = Bukkit.getWorlds();
      return worlds.isEmpty() ? null : worlds.get(0);
   }

   public boolean isExtinct(Material material) {
      return this.extinct.contains(material);
   }

   public Set<Material> getExtinct() {
      return Collections.unmodifiableSet(this.extinct);
   }

   public boolean markExtinct(Material material, Location center, int dropRadius, int maxDrops) {
      if (!material.isBlock() || !this.extinct.add(material)) {
         return false;
      }

      this.origins.put(material, new ExtinctionOrigin(center, dropRadius, maxDrops));
      this.save();
      return true;
   }

   /**
    * Fluids behave differently when erased: breaking them naturally triggers
    * flowing-water physics for every block, which is far slower than a plain
    * set-to-air, so they are always cleared silently.
    */
   public static boolean isFluid(Material material) {
      return material == Material.WATER || material == Material.LAVA || material == Material.BUBBLE_COLUMN;
   }

   public boolean restore(Material material) {
      if (!this.extinct.remove(material)) {
         return false;
      }

      this.origins.remove(material);
      this.save();
      return true;
   }

   public int queueLoadedChunks() {
      int added = 0;

      for (World world : Bukkit.getWorlds()) {
         for (Chunk chunk : world.getLoadedChunks()) {
            if (chunk.isLoaded()) {
               this.queue.add(new QueueEntry(chunk));
               added++;
            }
         }
      }

      return added;
   }

   public void queueChunk(Chunk chunk) {
      if (!this.extinct.isEmpty()) {
         this.queue.add(new QueueEntry(chunk));
      }
   }

   public int getQueueSize() {
      return this.queue.size();
   }

   public int getScrubbedChunks() {
      return this.scrubbedChunks.get();
   }

   public int getRemovedBlocks() {
      return this.removedBlocks.get();
   }

   /**
    * Scrub the queue for at most {@code budgetMs} milliseconds. Called every tick.
    */
   public void tick(int budgetMs) {
      if (this.queue.isEmpty() || this.extinct.isEmpty()) {
         return;
      }

      long deadline = System.nanoTime() + (long)budgetMs * 1_000_000L;

      while (!this.queue.isEmpty() && System.nanoTime() < deadline) {
         QueueEntry entry = this.queue.poll();
         if (entry == null) {
            continue;
         }

         // Freshly generated chunks report isLoaded() == false for a while even
         // after ChunkLoadEvent fires. Dropping them left far-away terrain
         // untouched, so retry instead of discarding (give up after ~30s).
         if (!entry.chunk.isLoaded()) {
            if (++entry.attempts < 600) {
               this.queue.add(entry);
            }

            continue;
         }

         this.cleanChunk(entry.chunk);
      }
   }

   private void cleanChunk(Chunk chunk) {
      World world = chunk.getWorld();
      int minY = world.getMinHeight();
      int maxY = world.getMaxHeight();
      int baseX = chunk.getX() << 4;
      int baseZ = chunk.getZ() << 4;

      // Snapshot reads are far cheaper than allocating a Block per position, and
      // a single pass checks every extinct type at once instead of rescanning the
      // whole column once per material.
      ChunkSnapshot snapshot = chunk.getChunkSnapshot(true, false, false);
      int removed = 0;

      for (int x = 0; x < 16; x++) {
         for (int z = 0; z < 16; z++) {
            for (int y = minY; y < maxY; y++) {
               Material type = snapshot.getBlockType(x, y, z);
               // A bubble column is its own block type holding a water column,
               // so wiping WATER has to take the columns down with it.
               boolean extinctType = this.extinct.contains(type)
                  || (type == Material.BUBBLE_COLUMN && this.extinct.contains(Material.WATER));
               if (!extinctType) {
                  continue;
               }

               Block block = world.getBlockAt(baseX + x, y, baseZ + z);
               ExtinctionOrigin origin = this.origins.get(type);
               boolean nearby = origin != null
                  && origin.center.getWorld() == world
                  && Math.abs(block.getX() - origin.center.getBlockX()) <= origin.dropRadius
                  && Math.abs(block.getZ() - origin.center.getBlockZ()) <= origin.dropRadius;

               if (!isFluid(type) && nearby && this.shouldDrop(block, origin)) {
                  block.breakNaturally();
               } else {
                  block.setType(Material.AIR, false);
               }

               removed++;
            }
         }
      }

      if (removed > 0) {
         this.removedBlocks.addAndGet(removed);
         int chunks = this.scrubbedChunks.incrementAndGet();
         if (chunks % 200 == 0) {
            this.plugin
               .getLogger()
               .info("Scrubbed " + chunks + " chunk(s), removed " + this.removedBlocks.get() + " block(s) so far");
         }
      }
   }

   private boolean shouldDrop(Block block, ExtinctionOrigin origin) {
      double dx = block.getX() - origin.center.getX();
      double dy = block.getY() - origin.center.getY();
      double dz = block.getZ() - origin.center.getZ();
      if (dx * dx + dy * dy + dz * dz > (double)origin.dropRadius * origin.dropRadius) {
         return false;
      }

      if (origin.maxDrops >= 0 && origin.dropped.incrementAndGet() > origin.maxDrops) {
         return false;
      }

      return true;
   }
}
