package com.carvs.blockbreak;

import com.carvs.blockbreak.commands.BlockBreakCommand;
import com.carvs.blockbreak.config.PluginConfig;
import com.carvs.blockbreak.extinction.BlockExtinctionManager;
import com.carvs.blockbreak.extinction.MobExtinctionManager;
import com.carvs.blockbreak.listeners.BlockBreakListener;
import com.carvs.blockbreak.listeners.BlockCrackListener;
import com.carvs.blockbreak.listeners.BucketListener;
import com.carvs.blockbreak.listeners.ExplosionListener;
import com.carvs.blockbreak.listeners.ExtinctionChunkListener;
import com.carvs.blockbreak.listeners.ExtinctionSpawnListener;
import com.carvs.blockbreak.listeners.MobKillListener;
import com.carvs.blockbreak.queue.DestructionManager;
import org.bukkit.plugin.java.JavaPlugin;

public class CarvsBlockBreak extends JavaPlugin {
   private static CarvsBlockBreak instance;
   private PluginConfig pluginConfig;
   private DestructionManager destructionManager;
   private MobExtinctionManager mobExtinctionManager;
   private BlockExtinctionManager blockExtinctionManager;
   private BlockCrackListener crackListener;

   public void onEnable() {
      instance = this;
      this.saveDefaultConfig();
      this.pluginConfig = new PluginConfig(this);
      this.destructionManager = new DestructionManager(this);
      this.mobExtinctionManager = new MobExtinctionManager(this);
      this.blockExtinctionManager = new BlockExtinctionManager(this);
      this.getServer().getPluginManager().registerEvents(new BlockBreakListener(this), this);
      this.getServer().getPluginManager().registerEvents(new BucketListener(this), this);
      this.getServer().getPluginManager().registerEvents(new MobKillListener(this), this);
      this.getServer().getPluginManager().registerEvents(new ExplosionListener(this), this);
      this.getServer().getPluginManager().registerEvents(new ExtinctionSpawnListener(this), this);
      this.getServer().getPluginManager().registerEvents(new ExtinctionChunkListener(this), this);
      this.crackListener = new BlockCrackListener(this);
      this.getServer().getPluginManager().registerEvents(this.crackListener, this);
      int scrubBudget = this.getConfig().getInt("block-extinction.ms-per-tick", 25);
      this.getServer().getScheduler().runTaskTimer(this, () -> this.blockExtinctionManager.tick(scrubBudget), 1L, 1L);
      if (!this.blockExtinctionManager.getExtinct().isEmpty()) {
         this.blockExtinctionManager.queueLoadedChunks();
      }
      BlockBreakCommand commandExecutor = new BlockBreakCommand(this);
      this.getCommand("blockbreak").setExecutor(commandExecutor);
      this.getCommand("blockbreak").setTabCompleter(commandExecutor);
      this.getLogger().info("CarvsBlockBreak has been enabled!");
      this.getLogger().info("Ready to destroy worlds for Carvs' recordings!");
   }

   public void onDisable() {
      if (this.destructionManager != null) {
         this.destructionManager.cancelAll();
      }

      this.getLogger().info("CarvsBlockBreak has been disabled!");
   }

   public void reload() {
      this.reloadConfig();
      this.pluginConfig = new PluginConfig(this);
      this.getLogger().info("Configuration reloaded!");
   }

   public static CarvsBlockBreak getInstance() {
      return instance;
   }

   public PluginConfig getPluginConfig() {
      return this.pluginConfig;
   }

   public DestructionManager getDestructionManager() {
      return this.destructionManager;
   }

   public MobExtinctionManager getMobExtinctionManager() {
      return this.mobExtinctionManager;
   }

   public BlockExtinctionManager getBlockExtinctionManager() {
      return this.blockExtinctionManager;
   }

   public BlockCrackListener getCrackListener() {
      return this.crackListener;
   }
}
