package com.mceat.eatrandomenchant;

import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.List;
import java.util.Locale;

public final class EatEnchantCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("toggle", "reload", "test", "status");
    private final EatRandomEnchantPlugin plugin;

    public EatEnchantCommand(EatRandomEnchantPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendUsage(sender, label);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "toggle" -> {
                boolean next = !plugin.isPluginEnabled();
                plugin.setPluginEnabled(next);
                sender.sendMessage(Component.text("[EatRandomEnchant] 状态已切换为: ", NamedTextColor.GOLD)
                        .append(Component.text(next ? "已开启" : "已关闭",
                                next ? NamedTextColor.GREEN : NamedTextColor.RED)));
            }
            case "reload" -> {
                plugin.reloadPluginSettings();
                sender.sendMessage(Component.text("[EatRandomEnchant] 配置已重载，共加载 "
                        + plugin.getTotalEnchantmentsCount() + " 种附魔（含 "
                        + plugin.getCurseCount() + " 种诅咒）。", NamedTextColor.GREEN));
            }
            case "test" -> {
                if (!(sender instanceof Player player)) {
                    sender.sendMessage(Component.text("该子命令仅限玩家在游戏内执行。", NamedTextColor.RED));
                    return true;
                }
                boolean ok = plugin.applyRandomEnchantment(player);
                if (!ok) {
                    player.sendMessage(Component.text("当前背包没有可附魔物品。", NamedTextColor.YELLOW));
                }
            }
            case "status" -> {
                sender.sendMessage(Component.text("=== EatRandomEnchant 状态 ===", NamedTextColor.GOLD));
                sender.sendMessage(Component.text("运行状态: " + (plugin.isPluginEnabled() ? "开启" : "关闭"),
                        NamedTextColor.WHITE));
                sender.sendMessage(Component.text("附魔池总数: " + plugin.getTotalEnchantmentsCount()
                        + "（负面诅咒: " + plugin.getCurseCount() + "）", NamedTextColor.AQUA));
                sender.sendMessage(Component.text("目标模式: " + plugin.getTargetMode(), NamedTextColor.GRAY));
            }
            default -> sendUsage(sender, label);
        }
        return true;
    }

    private void sendUsage(CommandSender sender, String label) {
        sender.sendMessage(Component.text("用法: /" + label + " <toggle|reload|test|status>", NamedTextColor.YELLOW));
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String prefix = args[0].toLowerCase(Locale.ROOT);
            return SUBCOMMANDS.stream()
                    .filter(s -> s.startsWith(prefix))
                    .toList();
        }
        return List.of();
    }
}
