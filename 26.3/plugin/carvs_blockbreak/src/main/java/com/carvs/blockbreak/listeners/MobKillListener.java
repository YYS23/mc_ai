package com.carvs.blockbreak.listeners;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.config.PluginConfig;
import com.carvs.blockbreak.extinction.MobExtinctionManager;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.inventory.ItemStack;

public class MobKillListener implements Listener {
   private final CarvsBlockBreak plugin;

   public MobKillListener(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   @EventHandler(
      priority = EventPriority.HIGH,
      ignoreCancelled = true
   )
   public void onEntityDeath(EntityDeathEvent event) {
      LivingEntity killed = event.getEntity();
      this.applyDropMultiplier(event);

      Player killer = killed.getKiller();
      if (killer == null) {
         return;
      }

      PluginConfig config = this.plugin.getPluginConfig();
      World world = killed.getWorld();
      if (config.isWorldBlacklisted(world.getName())) {
         return;
      }

      EntityType entityType = killed.getType();
      if (entityType == EntityType.PLAYER) {
         return;
      }

      FileConfiguration raw = this.plugin.getConfig();
      if (!raw.getBoolean("mob-extinction.enabled", true)) {
         return;
      }

      MobExtinctionManager manager = this.plugin.getMobExtinctionManager();
      boolean firstTime = manager.markExtinct(entityType);
      int count = 0;
      if (raw.getBoolean("mob-extinction.clear-existing", true)) {
         count = manager.purgeAllWorlds(entityType);
      }

      this.plugin
         .getLogger()
         .info(
            "Player "
               + killer.getName()
               + " killed a "
               + entityType.name()
               + " - "
               + (firstTime ? "marked extinct" : "already extinct")
               + ", removed "
               + count
               + " more"
         );

      if (firstTime) {
         String msg = "☠ " + entityType.name() + " 已绝迹，不再刷新";
         if (raw.getBoolean("mob-extinction.broadcast", true)) {
            Bukkit.getServer().broadcast(Component.text(msg).color(NamedTextColor.DARK_RED));
         } else {
            killer.sendMessage(Component.text(msg).color(NamedTextColor.DARK_RED));
         }
      } else {
         killer.sendMessage(Component.text("☠ Removed all " + entityType.name() + " (" + count + ")").color(NamedTextColor.DARK_RED));
      }
   }

   private void applyDropMultiplier(EntityDeathEvent event) {
      if (event.getEntityType() == EntityType.PLAYER) {
         return;
      }

      int multiplier = this.plugin.getConfig().getInt("mob-extinction.drop-multiplier", 2);
      if (multiplier <= 1) {
         return;
      }

      for (ItemStack drop : event.getDrops()) {
         drop.setAmount(drop.getAmount() * multiplier);
      }
   }
}
