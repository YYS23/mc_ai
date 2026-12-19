package com.carvs.blockbreak.commands;

import com.carvs.blockbreak.CarvsBlockBreak;
import com.carvs.blockbreak.extinction.BlockExtinctionManager;
import com.carvs.blockbreak.extinction.MobExtinctionManager;
import com.carvs.blockbreak.listeners.BlockCrackListener;
import com.carvs.blockbreak.queue.ChunkDestructionTask;
import com.carvs.blockbreak.queue.DestructionManager;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class BlockBreakCommand implements CommandExecutor, TabCompleter {
   private final CarvsBlockBreak plugin;
   private static final List<String> SUBCOMMANDS = Arrays.asList("start", "stop", "status", "reload", "drops", "maxdrops", "crackanim", "mobs", "restore", "blocks", "restoreblock", "scan", "extinct");

   public BlockBreakCommand(CarvsBlockBreak plugin) {
      this.plugin = plugin;
   }

   public boolean onCommand(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      if (!sender.hasPermission("carvs.blockbreak")) {
         sender.sendMessage(Component.text("You don't have permission to use this command!").color(NamedTextColor.RED));
         return true;
      } else if (args.length == 0) {
         this.showHelp(sender);
         return true;
      } else {
         String subCommand = args[0].toLowerCase();
         switch (subCommand) {
            case "start":
               this.handleStart(sender);
               break;
            case "stop":
               this.handleStop(sender);
               break;
            case "status":
               this.handleStatus(sender);
               break;
            case "reload":
               this.handleReload(sender);
               break;
            case "drops":
               this.handleDrops(sender, args);
               break;
            case "maxdrops":
               this.handleMaxDrops(sender, args);
               break;
            case "crackanim":
               this.handleCrackAnim(sender, args);
               break;
            case "mobs":
               this.handleMobs(sender);
               break;
            case "restore":
               this.handleRestore(sender, args);
               break;
            case "blocks":
               this.handleBlocks(sender);
               break;
            case "restoreblock":
               this.handleRestoreBlock(sender, args);
               break;
            case "scan":
               this.handleScan(sender);
               break;
            case "extinct":
               this.handleExtinct(sender, args);
               break;
            default:
               this.showHelp(sender);
         }

         return true;
      }
   }

   private void handleStart(CommandSender sender) {
      if (sender instanceof Player player) {
         World world = player.getWorld();
         DestructionManager manager = this.plugin.getDestructionManager();
         if (manager.isDestructionInProgress(world)) {
            sender.sendMessage(Component.text("Destruction is already in progress in this world!").color(NamedTextColor.YELLOW));
         } else if (this.plugin.getPluginConfig().isWorldBlacklisted(world.getName())) {
            sender.sendMessage(Component.text("This world is blacklisted!").color(NamedTextColor.RED));
         } else {
            manager.startDestruction(world, player);
            sender.sendMessage(Component.text("☠ World destruction started!").color(NamedTextColor.DARK_RED));
         }
      } else {
         sender.sendMessage(Component.text("This command can only be used by players!").color(NamedTextColor.RED));
      }
   }

   private void handleStop(CommandSender sender) {
      DestructionManager manager = this.plugin.getDestructionManager();
      if (sender instanceof Player player) {
         World world = player.getWorld();
         if (manager.stopDestruction(world)) {
            sender.sendMessage(Component.text("Destruction stopped in " + world.getName()).color(NamedTextColor.GREEN));
         } else {
            sender.sendMessage(Component.text("No destruction in progress in this world").color(NamedTextColor.YELLOW));
         }
      } else {
         manager.cancelAll();
         sender.sendMessage(Component.text("All destruction tasks cancelled").color(NamedTextColor.GREEN));
      }
   }

   private void handleStatus(CommandSender sender) {
      DestructionManager manager = this.plugin.getDestructionManager();
      if (!manager.hasActiveTasks()) {
         sender.sendMessage(Component.text("No destruction tasks currently running").color(NamedTextColor.GRAY));
      } else {
         sender.sendMessage(Component.text("=== Active Destruction Tasks ===").color(NamedTextColor.GOLD));

         for (String worldName : manager.getActiveWorlds()) {
            for (ChunkDestructionTask task : manager.getTasksForWorld(worldName)) {
               DestructionManager.DestructionStats stats = task.getStats();
               Set<Material> mats = task.getTargetMaterials();
               String matName = mats != null && !mats.isEmpty() ? mats.stream().map(Enum::name).reduce((a, b) -> a + ", " + b).orElse("ALL") : "ALL BLOCKS";
               sender.sendMessage(
                  Component.text(
                        String.format(
                           "%s [%s]: %.1f%% (%d/%d chunks, %,d blocks, %.1f chunks/sec)",
                           worldName,
                           matName,
                           stats.progress() * 100.0,
                           stats.processedChunks(),
                           stats.totalChunks(),
                           stats.blocksDestroyed(),
                           stats.getChunksPerSecond()
                        )
                     )
                     .color(NamedTextColor.YELLOW)
               );
            }
         }
      }
   }

   private void handleReload(CommandSender sender) {
      this.plugin.reload();
      sender.sendMessage(Component.text("Configuration reloaded!").color(NamedTextColor.GREEN));
   }

   private void handleDrops(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         DestructionManager manager = this.plugin.getDestructionManager();
         if (args.length < 2) {
            int current = manager.getDropRadius(player);
            sender.sendMessage(Component.text("Current drop radius: " + current + " blocks").color(NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Usage: /blockbreak drops <radius>").color(NamedTextColor.GRAY));
         } else {
            try {
               int radius = Integer.parseInt(args[1]);
               if (radius < 0) {
                  sender.sendMessage(Component.text("Radius must be 0 or greater!").color(NamedTextColor.RED));
                  return;
               }

               manager.setDropRadius(player, radius);
               sender.sendMessage(Component.text("Drop radius set to " + radius + " blocks").color(NamedTextColor.GREEN));
            } catch (NumberFormatException var6) {
               sender.sendMessage(Component.text("Invalid number: " + args[1]).color(NamedTextColor.RED));
            }
         }
      } else {
         sender.sendMessage(Component.text("This command can only be used by players!").color(NamedTextColor.RED));
      }
   }

   private void handleMaxDrops(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         DestructionManager manager = this.plugin.getDestructionManager();
         if (args.length < 2) {
            int current = manager.getMaxDrops(player);
            String display = current < 0 ? "unlimited" : String.valueOf(current);
            sender.sendMessage(Component.text("Current max drops: " + display).color(NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Usage: /blockbreak maxdrops <amount|-1 for unlimited>").color(NamedTextColor.GRAY));
         } else {
            try {
               int maxDrops = Integer.parseInt(args[1]);
               if (maxDrops < -1) {
                  sender.sendMessage(Component.text("Max drops must be -1 (unlimited) or greater!").color(NamedTextColor.RED));
                  return;
               }

               manager.setMaxDrops(player, maxDrops);
               String display = maxDrops < 0 ? "unlimited" : String.valueOf(maxDrops);
               sender.sendMessage(Component.text("Max drops set to " + display).color(NamedTextColor.GREEN));
            } catch (NumberFormatException var7) {
               sender.sendMessage(Component.text("Invalid number: " + args[1]).color(NamedTextColor.RED));
            }
         }
      } else {
         sender.sendMessage(Component.text("This command can only be used by players!").color(NamedTextColor.RED));
      }
   }

   private void handleCrackAnim(CommandSender sender, String[] args) {
      if (sender instanceof Player player) {
         BlockCrackListener crackListener = this.plugin.getCrackListener();
         if (args.length < 2) {
            int current = crackListener.getMaxBlocks(player);
            int radius = crackListener.getScanRadius(player);
            sender.sendMessage(Component.text("Current crack animation blocks: " + current).color(NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Current crack animation radius: " + radius + " blocks").color(NamedTextColor.YELLOW));
            sender.sendMessage(Component.text("Usage: /blockbreak crackanim <amount>").color(NamedTextColor.GRAY));
            sender.sendMessage(Component.text("Usage: /blockbreak crackanim radius <blocks>").color(NamedTextColor.GRAY));
         } else if (args[1].equalsIgnoreCase("radius")) {
            if (args.length < 3) {
               int currentRadius = crackListener.getScanRadius(player);
               sender.sendMessage(Component.text("Current crack animation radius: " + currentRadius + " blocks").color(NamedTextColor.YELLOW));
               sender.sendMessage(Component.text("Usage: /blockbreak crackanim radius <blocks>").color(NamedTextColor.GRAY));
            } else {
               try {
                  int radius = Integer.parseInt(args[2]);
                  if (radius < 1) {
                     sender.sendMessage(Component.text("Radius must be at least 1!").color(NamedTextColor.RED));
                     return;
                  }

                  crackListener.setScanRadius(player, radius);
                  sender.sendMessage(Component.text("Crack animation radius set to " + radius + " blocks").color(NamedTextColor.GREEN));
               } catch (NumberFormatException var7) {
                  sender.sendMessage(Component.text("Invalid number: " + args[2]).color(NamedTextColor.RED));
               }
            }
         } else {
            try {
               int amount = Integer.parseInt(args[1]);
               if (amount < 1) {
                  sender.sendMessage(Component.text("Amount must be at least 1!").color(NamedTextColor.RED));
                  return;
               }

               crackListener.setMaxBlocks(player, amount);
               sender.sendMessage(Component.text("Crack animation blocks set to " + amount).color(NamedTextColor.GREEN));
            } catch (NumberFormatException var8) {
               sender.sendMessage(Component.text("Invalid number: " + args[1]).color(NamedTextColor.RED));
            }
         }
      } else {
         sender.sendMessage(Component.text("This command can only be used by players!").color(NamedTextColor.RED));
      }
   }

   private void handleMobs(CommandSender sender) {
      MobExtinctionManager manager = this.plugin.getMobExtinctionManager();
      Set<EntityType> extinct = manager.getExtinct();
      if (extinct.isEmpty()) {
         sender.sendMessage(Component.text("No extinct mob types").color(NamedTextColor.GRAY));
         return;
      }

      sender.sendMessage(Component.text("=== Extinct Mob Types (" + extinct.size() + ") ===").color(NamedTextColor.GOLD));

      for (EntityType type : extinct) {
         sender.sendMessage(Component.text("- " + type.name()).color(NamedTextColor.RED));
      }
   }

   private void handleRestore(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(Component.text("Usage: /blockbreak restore <entity_type>").color(NamedTextColor.GRAY));
         return;
      }

      EntityType type;
      try {
         type = EntityType.valueOf(args[1].toUpperCase());
      } catch (IllegalArgumentException var7) {
         sender.sendMessage(Component.text("Unknown entity type: " + args[1]).color(NamedTextColor.RED));
         return;
      }

      if (this.plugin.getMobExtinctionManager().restore(type)) {
         sender.sendMessage(Component.text("Restored " + type.name() + " to the spawn pool").color(NamedTextColor.GREEN));
      } else {
         sender.sendMessage(Component.text(type.name() + " was not extinct").color(NamedTextColor.YELLOW));
      }
   }

   private void handleBlocks(CommandSender sender) {
      BlockExtinctionManager manager = this.plugin.getBlockExtinctionManager();
      Set<Material> extinct = manager.getExtinct();
      if (extinct.isEmpty()) {
         sender.sendMessage(Component.text("No extinct block types").color(NamedTextColor.GRAY));
         return;
      }

      sender.sendMessage(Component.text("=== Extinct Block Types (" + extinct.size() + ") ===").color(NamedTextColor.GOLD));

      for (Material material : extinct) {
         sender.sendMessage(Component.text("- " + material.name()).color(NamedTextColor.RED));
      }

      sender.sendMessage(Component.text("Queued chunks: " + manager.getQueueSize()).color(NamedTextColor.GRAY));
      sender.sendMessage(
         Component.text("Scrubbed chunks: " + manager.getScrubbedChunks() + ", removed blocks: " + manager.getRemovedBlocks())
            .color(NamedTextColor.GRAY)
      );
   }

   private void handleRestoreBlock(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(Component.text("Usage: /blockbreak restoreblock <material>").color(NamedTextColor.GRAY));
         return;
      }

      Material material = Material.matchMaterial(args[1]);
      if (material == null) {
         sender.sendMessage(Component.text("Unknown material: " + args[1]).color(NamedTextColor.RED));
         return;
      }

      if (this.plugin.getBlockExtinctionManager().restore(material)) {
         sender.sendMessage(Component.text("Restored " + material.name() + ", it can exist again").color(NamedTextColor.GREEN));
      } else {
         sender.sendMessage(Component.text(material.name() + " was not extinct").color(NamedTextColor.YELLOW));
      }
   }

   private void handleScan(CommandSender sender) {
      int queued = this.plugin.getBlockExtinctionManager().queueLoadedChunks();
      sender.sendMessage(Component.text("Queued " + queued + " loaded chunk(s) for scrubbing").color(NamedTextColor.GREEN));
   }

   private void handleExtinct(CommandSender sender, String[] args) {
      if (args.length < 2) {
         sender.sendMessage(Component.text("Usage: /blockbreak extinct <material>").color(NamedTextColor.GRAY));
         return;
      }

      Material material = Material.matchMaterial(args[1]);
      if (material == null || !material.isBlock()) {
         sender.sendMessage(Component.text("Unknown block: " + args[1]).color(NamedTextColor.RED));
         return;
      }

      BlockExtinctionManager manager = this.plugin.getBlockExtinctionManager();
      if (manager.isExtinct(material)) {
         sender.sendMessage(Component.text(material.name() + " is already extinct").color(NamedTextColor.YELLOW));
         return;
      }

      Location center;
      int dropRadius = 50;
      int maxDrops = -1;
      if (sender instanceof Player player) {
         center = player.getLocation();
         dropRadius = this.plugin.getDestructionManager().getDropRadius(player);
         maxDrops = this.plugin.getDestructionManager().getMaxDrops(player);
      } else {
         center = Bukkit.getWorlds().get(0).getSpawnLocation();
      }

      if (manager.markExtinct(material, center, dropRadius, maxDrops)) {
         int queued = manager.queueLoadedChunks();
         sender.sendMessage(Component.text("Extincted " + material.name() + ", queued " + queued + " chunk(s)").color(NamedTextColor.GREEN));
      }
   }

   private void showHelp(CommandSender sender) {
      sender.sendMessage(Component.text("=== CarvsBlockBreak Commands ===").color(NamedTextColor.GOLD));
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak start").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Start destruction in current world").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak stop").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Stop destruction in current world").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak status").color(NamedTextColor.YELLOW))
            .append(Component.text(" - View active destruction tasks").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak reload").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Reload configuration").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak drops <radius>").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Set item drop radius (blocks)").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak maxdrops <amount>").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Set max item drops (-1 = unlimited)").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak crackanim <amount>").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Set max crack animation blocks").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak crackanim radius <blocks>").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Set crack animation effect radius").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak mobs").color(NamedTextColor.YELLOW))
            .append(Component.text(" - List extinct mob types").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak restore <entity>").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Allow an extinct mob type to spawn again").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak blocks").color(NamedTextColor.YELLOW))
            .append(Component.text(" - List extinct block types").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak restoreblock <material>").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Allow an extinct block to exist again").color(NamedTextColor.GRAY))
      );
      sender.sendMessage(
         ((TextComponent)Component.text("/blockbreak scan").color(NamedTextColor.YELLOW))
            .append(Component.text(" - Scrub every currently loaded chunk right now").color(NamedTextColor.GRAY))
      );
   }

   @Nullable
   public List<String> onTabComplete(@NotNull CommandSender sender, @NotNull Command command, @NotNull String label, @NotNull String[] args) {
      if (args.length == 1) {
         List<String> completions = new ArrayList<>();
         String input = args[0].toLowerCase();

         for (String sub : SUBCOMMANDS) {
            if (sub.startsWith(input)) {
               completions.add(sub);
            }
         }

         return completions;
      } else if (args.length == 2 && args[0].equalsIgnoreCase("crackanim")) {
         List<String> completions = new ArrayList<>();
         String input = args[1].toLowerCase();

         for (String option : List.of("radius")) {
            if (option.startsWith(input)) {
               completions.add(option);
            }
         }

         return completions;
      } else {
         return List.of();
      }
   }
}
