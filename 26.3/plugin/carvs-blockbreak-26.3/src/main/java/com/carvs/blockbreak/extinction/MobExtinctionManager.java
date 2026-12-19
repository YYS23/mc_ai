package com.carvs.blockbreak.extinction;

import com.carvs.blockbreak.CarvsBlockBreak;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.scheduler.BukkitTask;

/**
 * Mob types killed by a player stay extinct for a limited time (default 5
 * minutes) and then return to the spawn pool automatically. The expiry
 * timestamp is persisted, so a restart keeps the remaining time instead of
 * turning the extinction into a permanent one.
 */
public class MobExtinctionManager {
   private final CarvsBlockBreak plugin;
   private final NamespacedKey key;
   private final NamespacedKey expiryKey;
   private final Set<EntityType> extinct = ConcurrentHashMap.newKeySet();
   private final Map<EntityType, Long> expiry = new ConcurrentHashMap<>();
   private final Map<EntityType, BukkitTask> restoreTasks = new ConcurrentHashMap<>();

   public MobExtinctionManager(CarvsBlockBreak plugin) {
      this.plugin = plugin;
      this.key = new NamespacedKey(plugin, "extinct_mobs");
      this.expiryKey = new NamespacedKey(plugin, "extinct_mobs_until");
      this.load();
   }

   private int durationSeconds() {
      return Math.max(1, this.plugin.getConfig().getInt("mob-extinction.duration-seconds", 300));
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
         try {
            this.extinct.add(EntityType.valueOf(name));
         } catch (IllegalArgumentException ignored) {
         }
      }

      Map<EntityType, Long> parsed = new HashMap<>();
      List<String> storedUntil = world.getPersistentDataContainer().get(this.expiryKey, PersistentDataType.LIST.strings());
      if (storedUntil != null) {
         for (String entry : storedUntil) {
            int eq = entry.indexOf('=');
            if (eq <= 0) {
               continue;
            }

            try {
               parsed.put(EntityType.valueOf(entry.substring(0, eq)), Long.parseLong(entry.substring(eq + 1)));
            } catch (IllegalArgumentException ignored) {
            }
         }
      }

      long now = System.currentTimeMillis();
      long defaultMs = (long)this.durationSeconds() * 1000L;

      for (EntityType type : new ArrayList<>(this.extinct)) {
         long until = parsed.getOrDefault(type, now + defaultMs);
         if (until <= now) {
            this.extinct.remove(type);
            continue;
         }

         this.expiry.put(type, until);
         this.scheduleRestore(type, Math.max(1L, (until - now) / 50L));
      }

      this.save();
      this.saveExpiry();
      if (!this.extinct.isEmpty()) {
         this.plugin.getLogger().info("Loaded " + this.extinct.size() + " extinct mob type(s): " + this.extinct);
      }
   }

   public void save() {
      World world = this.storageWorld();
      if (world == null) {
         return;
      }

      List<String> names = new ArrayList<>();
      for (EntityType type : this.extinct) {
         names.add(type.name());
      }

      Collections.sort(names);
      world.getPersistentDataContainer().set(this.key, PersistentDataType.LIST.strings(), names);
   }

   private void saveExpiry() {
      World world = this.storageWorld();
      if (world == null) {
         return;
      }

      List<String> entries = new ArrayList<>();
      for (Map.Entry<EntityType, Long> entry : this.expiry.entrySet()) {
         entries.add(entry.getKey().name() + "=" + entry.getValue());
      }

      Collections.sort(entries);
      world.getPersistentDataContainer().set(this.expiryKey, PersistentDataType.LIST.strings(), entries);
   }

   private void scheduleRestore(EntityType type, long ticks) {
      BukkitTask old = this.restoreTasks.remove(type);
      if (old != null) {
         old.cancel();
      }

      BukkitTask task = Bukkit.getScheduler().runTaskLater(this.plugin, () -> this.expire(type), ticks);
      this.restoreTasks.put(type, task);
   }

   private void expire(EntityType type) {
      this.restoreTasks.remove(type);
      this.expiry.remove(type);
      if (this.extinct.remove(type)) {
         this.save();
         this.saveExpiry();
         this.plugin.getLogger().info(type.name() + " is no longer extinct, it can spawn again");
      }
   }

   private World storageWorld() {
      List<World> worlds = Bukkit.getWorlds();
      return worlds.isEmpty() ? null : worlds.get(0);
   }

   public boolean isExtinct(EntityType type) {
      return this.extinct.contains(type);
   }

   public Set<EntityType> getExtinct() {
      return Collections.unmodifiableSet(this.extinct);
   }

   /**
    * @return true when this call is what marked the type extinct
    */
   public boolean markExtinct(EntityType type) {
      if (!this.extinct.add(type)) {
         return false;
      }

      int seconds = this.durationSeconds();
      this.expiry.put(type, System.currentTimeMillis() + (long)seconds * 1000L);
      this.scheduleRestore(type, (long)seconds * 20L);
      this.save();
      this.saveExpiry();
      return true;
   }

   public boolean restore(EntityType type) {
      if (!this.extinct.remove(type)) {
         return false;
      }

      this.expiry.remove(type);
      BukkitTask task = this.restoreTasks.remove(type);
      if (task != null) {
         task.cancel();
      }

      this.save();
      this.saveExpiry();
      return true;
   }

   public int purgeWorld(World world, EntityType type) {
      int count = 0;

      for (Entity entity : world.getEntities()) {
         if (entity.getType() == type && entity instanceof LivingEntity living && !(entity instanceof Player)) {
            if (!living.isDead()) {
               living.setHealth(0);
               count++;
            }
         }
      }

      return count;
   }

   public int purgeAllWorlds(EntityType type) {
      int count = 0;

      for (World world : Bukkit.getWorlds()) {
         count += this.purgeWorld(world, type);
      }

      return count;
   }
}
