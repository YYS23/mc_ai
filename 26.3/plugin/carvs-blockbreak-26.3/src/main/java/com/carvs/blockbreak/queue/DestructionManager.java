package com.carvs.blockbreak.queue;

import com.carvs.blockbreak.CarvsBlockBreak;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;

public class DestructionManager {
   private final CarvsBlockBreak plugin;
   private final Map<String, List<ChunkDestructionTask>> activeTasks;
   private final Map<UUID, Integer> playerDropRadius;
   private final Map<UUID, Integer> playerMaxDrops;

   public DestructionManager(CarvsBlockBreak plugin) {
      this.plugin = plugin;
      this.activeTasks = new ConcurrentHashMap<>();
      this.playerDropRadius = new ConcurrentHashMap<>();
      this.playerMaxDrops = new ConcurrentHashMap<>();
   }

   public int getDropRadius(Player player) {
      return this.playerDropRadius.getOrDefault(player.getUniqueId(), this.plugin.getPluginConfig().getDefaultDropRadius());
   }

   public void setDropRadius(Player player, int radius) {
      this.playerDropRadius.put(player.getUniqueId(), radius);
   }

   public int getMaxDrops(Player player) {
      return this.playerMaxDrops.getOrDefault(player.getUniqueId(), this.plugin.getPluginConfig().getDefaultMaxDrops());
   }

   public void setMaxDrops(Player player, int maxDrops) {
      this.playerMaxDrops.put(player.getUniqueId(), maxDrops);
   }

   public boolean startDestruction(World world, Player initiator, Set<Material> targetMaterials, Location center) {
      String worldName = world.getName();
      int dropRadius = initiator != null ? this.getDropRadius(initiator) : this.plugin.getPluginConfig().getDefaultDropRadius();
      int maxDrops = initiator != null ? this.getMaxDrops(initiator) : this.plugin.getPluginConfig().getDefaultMaxDrops();
      ChunkDestructionTask[] taskRef = new ChunkDestructionTask[]{null};
      ChunkDestructionTask task = new ChunkDestructionTask(
         this.plugin, world, initiator, targetMaterials, center, dropRadius, maxDrops, () -> this.removeTask(worldName, taskRef[0])
      );
      taskRef[0] = task;
      this.activeTasks.computeIfAbsent(worldName, k -> new CopyOnWriteArrayList<>()).add(task);
      task.start();
      return true;
   }

   public boolean startDestruction(World world, Player initiator, Material targetMaterial, Location center) {
      Set<Material> materials = targetMaterial != null ? Set.of(targetMaterial) : null;
      return this.startDestruction(world, initiator, materials, center);
   }

   public boolean startDestruction(World world, Player initiator, Set<Material> targetMaterials, Location center, int radius) {
      String worldName = world.getName();
      int dropRadius = initiator != null ? this.getDropRadius(initiator) : this.plugin.getPluginConfig().getDefaultDropRadius();
      int maxDrops = initiator != null ? this.getMaxDrops(initiator) : this.plugin.getPluginConfig().getDefaultMaxDrops();
      ChunkDestructionTask[] taskRef = new ChunkDestructionTask[]{null};
      ChunkDestructionTask task = new ChunkDestructionTask(
         this.plugin, world, initiator, targetMaterials, center, radius, dropRadius, maxDrops, () -> this.removeTask(worldName, taskRef[0])
      );
      taskRef[0] = task;
      this.activeTasks.computeIfAbsent(worldName, k -> new CopyOnWriteArrayList<>()).add(task);
      task.start();
      return true;
   }

   public boolean startDestruction(World world, Player initiator) {
      return this.startDestruction(world, initiator, (Set<Material>)null, initiator.getLocation());
   }

   public int killAllEntitiesOfType(World world, EntityType entityType, Entity excluded, int maxDrops) {
      int count = 0;
      int drops = 0;

      for (Entity entity : world.getEntities()) {
         if (entity.getType() == entityType && !entity.equals(excluded) && !(entity instanceof Player)) {
            if ((maxDrops < 0 || drops < maxDrops) && entity instanceof LivingEntity living) {
               living.setHealth(0.0);
               drops++;
            } else {
               entity.remove();
            }

            count++;
         }
      }

      return count;
   }

   public boolean stopDestruction(World world) {
      List<ChunkDestructionTask> tasks = this.activeTasks.remove(world.getName());
      if (tasks != null && !tasks.isEmpty()) {
         for (ChunkDestructionTask task : tasks) {
            task.cancel();
         }

         return true;
      } else {
         return false;
      }
   }

   public void cancelAll() {
      for (List<ChunkDestructionTask> tasks : this.activeTasks.values()) {
         for (ChunkDestructionTask task : tasks) {
            task.cancel();
         }
      }

      this.activeTasks.clear();
   }

   public boolean isDestructionInProgress(World world) {
      List<ChunkDestructionTask> tasks = this.activeTasks.get(world.getName());
      return tasks != null && !tasks.isEmpty();
   }

   public double getProgress(World world) {
      List<ChunkDestructionTask> tasks = this.activeTasks.get(world.getName());
      return tasks != null && !tasks.isEmpty() ? tasks.stream().mapToDouble(ChunkDestructionTask::getProgress).average().orElse(0.0) : 0.0;
   }

   public List<ChunkDestructionTask> getTasksForWorld(String worldName) {
      return this.activeTasks.getOrDefault(worldName, List.of());
   }

   public Set<String> getActiveWorlds() {
      return this.activeTasks.keySet();
   }

   public boolean hasActiveTasks() {
      return !this.activeTasks.isEmpty();
   }

   private void removeTask(String worldName, ChunkDestructionTask task) {
      List<ChunkDestructionTask> tasks = this.activeTasks.get(worldName);
      if (tasks != null) {
         tasks.remove(task);
         if (tasks.isEmpty()) {
            this.activeTasks.remove(worldName);
         }
      }
   }

   public record DestructionStats(int totalChunks, int processedChunks, long blocksDestroyed, long startTime, double progress) {
      public long getElapsedMillis() {
         return System.currentTimeMillis() - this.startTime;
      }

      public double getChunksPerSecond() {
         long elapsed = this.getElapsedMillis();
         return elapsed == 0L ? 0.0 : this.processedChunks * 1000.0 / elapsed;
      }
   }
}
