package com.yys.hurttp;

import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HurtTpCommand implements CommandExecutor, TabCompleter {
    private static final List<String> SUBCOMMANDS = List.of("status", "reload", "unlock", "lock");

    private final ConfigManager config;
    private final EndUnlockManager endUnlockManager;
    private final TeleportService teleportService;

    public HurtTpCommand(ConfigManager config, EndUnlockManager endUnlockManager, TeleportService teleportService) {
        this.config = config;
        this.endUnlockManager = endUnlockManager;
        this.teleportService = teleportService;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0 || args[0].equalsIgnoreCase("status")) {
            sendStatus(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "reload" -> {
                config.reload();
                endUnlockManager.load();
                sender.sendMessage("§a[HurtTP] 配置与数据已重载。");
                return true;
            }
            case "unlock" -> {
                boolean changed = endUnlockManager.unlock("command:" + sender.getName(), true);
                if (changed) {
                    sender.sendMessage("§a[HurtTP] 已手动解锁末地维度池。");
                } else {
                    sender.sendMessage("§e[HurtTP] 末地原本就处于已解锁状态。");
                }
                return true;
            }
            case "lock" -> {
                endUnlockManager.lock();
                sender.sendMessage("§a[HurtTP] 已重新锁定末地（随机池仅保留主世界与下界）。");
                return true;
            }
            default -> {
                sender.sendMessage("§c用法: /" + label + " <status|reload|unlock|lock>");
                return true;
            }
        }
    }

    private void sendStatus(CommandSender sender) {
        List<World> pool = teleportService.getActivePool();
        StringBuilder poolNames = new StringBuilder();
        for (int i = 0; i < pool.size(); i++) {
            if (i > 0) {
                poolNames.append(", ");
            }
            poolNames.append(config.getDimensionDisplayName(pool.get(i))).append("(").append(pool.get(i).getKey()).append(")");
        }

        sender.sendMessage("§6=== HurtTP 状态 ===");
        sender.sendMessage("§7末地解锁: " + (endUnlockManager.isUnlocked()
                ? "§a已解锁 §7(触发者: " + endUnlockManager.getUnlockedBy() + ", 时间: " + endUnlockManager.getUnlockedAt() + ")"
                : "§c未解锁"));
        sender.sendMessage("§7当前维度池: §f" + poolNames);
        sender.sendMessage(String.format("§7跨维度概率: §f%.1f%% §7| 高空概率: §f%.1f%% (+%d) §7| 冷却: §f%d ticks",
                config.getOtherDimensionChance() * 100.0,
                config.getHighSkyChance() * 100.0,
                config.getHighSkyOffset(),
                config.getCooldownTicks()));
        sender.sendMessage("§7最大半径: §f±" + config.getMaxRadius() + " §7(边界内缩 " + config.getBorderMargin() + " 格)");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            List<String> matches = new ArrayList<>();
            for (String sub : SUBCOMMANDS) {
                if (sub.startsWith(prefix)) {
                    matches.add(sub);
                }
            }
            return matches;
        }
        return List.of();
    }
}
