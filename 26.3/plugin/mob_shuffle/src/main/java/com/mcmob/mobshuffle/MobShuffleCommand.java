package com.mcmob.mobshuffle;

import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.List;
import java.util.Locale;

/**
 * Admin command handler for /mobshuffle (/ms).
 */
public class MobShuffleCommand implements CommandExecutor, TabCompleter {

    private static final List<String> SUBCOMMANDS = List.of("start", "stop", "now", "time", "status", "reload");
    private final MobShufflePlugin plugin;

    public MobShuffleCommand(MobShufflePlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            sendStatus(sender);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "start" -> {
                plugin.setShuffleEnabled(true);
                sender.sendMessage("MobShuffle started (next in " + plugin.getRemainingSeconds() + "s).");
            }
            case "stop" -> {
                plugin.setShuffleEnabled(false);
                sender.sendMessage("MobShuffle paused.");
            }
            case "now" -> {
                int count = plugin.shuffleAllMobs();
                plugin.resetTimer();
                sender.sendMessage("Shuffled " + count + " mobs.");
            }
            case "time" -> {
                if (args.length < 2) {
                    sender.sendMessage("Usage: /" + label + " time <seconds>");
                    return true;
                }
                try {
                    int seconds = Integer.parseInt(args[1]);
                    if (seconds < 1) {
                        sender.sendMessage("Seconds must be >= 1.");
                        return true;
                    }
                    plugin.setIntervalSeconds(seconds);
                    sender.sendMessage("MobShuffle interval set to " + seconds + "s.");
                } catch (NumberFormatException ex) {
                    sender.sendMessage("Invalid number: " + args[1]);
                }
            }
            case "status" -> sendStatus(sender);
            case "reload" -> {
                plugin.reloadSettings();
                sender.sendMessage("MobShuffle config reloaded.");
            }
            default -> sender.sendMessage("Usage: /" + label + " <start|stop|now|time <seconds>|status|reload>");
        }
        return true;
    }

    private void sendStatus(CommandSender sender) {
        sender.sendMessage("MobShuffle: " + (plugin.isShuffleEnabled() ? "running" : "paused")
                + ", interval=" + plugin.getIntervalSeconds() + "s"
                + ", next=" + plugin.getRemainingSeconds() + "s");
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
