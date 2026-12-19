package craftbomb.paper;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * /craftbomb：参数调节 + 指定生效玩家。默认只有 op 能用。
 */
public final class CraftBombCommand implements CommandExecutor, TabCompleter {

    private static final String ONE_DECIMAL = "\\d{1,2}(\\.\\d)?";

    private final CraftBombPaper plugin;
    private final CraftBombSettings settings;
    private final CraftBombListener listener;

    public CraftBombCommand(CraftBombPaper plugin, CraftBombSettings settings, CraftBombListener listener) {
        this.plugin = plugin;
        this.settings = settings;
        this.listener = listener;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("craftbomb.admin")) {
            sender.sendMessage("§c你没有权限使用这个指令。");
            return true;
        }

        if (args.length == 0) {
            status(sender);
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "status":
                status(sender);
                return true;
            case "delay":
                setDelay(sender, args);
                return true;
            case "power":
                setPower(sender, args);
                return true;
            case "cooldown":
                setCooldown(sender, args);
                return true;
            case "toggle":
                toggle(sender);
                return true;
            case "player":
                playerCommand(sender, args);
                return true;
            case "reload":
                plugin.reloadSettings();
                sender.sendMessage("§a配置已重读，计时状态已清零。");
                return true;
            default:
                sender.sendMessage("§e用法：/craftbomb status | delay <秒> | power <威力> | cooldown <秒> | toggle | player <名字> | reload");
                return true;
        }
    }

    private int setDelay(CommandSender sender, String[] args) {
        Double value = args.length < 2 ? null : parse(args[1], 0.1D, 60.0D);
        if (value == null) {
            sender.sendMessage("§c格式错误：只支持一位小数，范围 0.1–60，例如 /craftbomb delay 2.8");
            return 0;
        }
        settings.delaySeconds = value;
        settings.save();
        listener.resetAll();
        sender.sendMessage("§a工作台炸弹：打开界面 " + fmt(value) + " 秒后爆炸（" + settings.delayTicks() + " tick）");
        return 1;
    }

    private int setPower(CommandSender sender, String[] args) {
        Double value = args.length < 2 ? null : parse(args[1], 0.0D, 100.0D);
        if (value == null) {
            sender.sendMessage("§c格式错误：只支持一位小数，范围 0–100，例如 /craftbomb power 6.0");
            return 0;
        }
        settings.power = (float) (double) value;
        settings.save();
        sender.sendMessage("§a工作台炸弹：威力已设为 " + fmt(value) + "（闪电苦力怕为 6.0）");
        return 1;
    }

    private int setCooldown(CommandSender sender, String[] args) {
        Double value = args.length < 2 ? null : parse(args[1], 0.0D, 60.0D);
        if (value == null) {
            sender.sendMessage("§c格式错误：只支持一位小数，范围 0–60，例如 /craftbomb cooldown 5.0");
            return 0;
        }
        settings.cooldownSeconds = value;
        settings.save();
        sender.sendMessage("§a工作台炸弹：冷却已设为 " + fmt(value) + " 秒");
        return 1;
    }

    private int toggle(CommandSender sender) {
        settings.enabled = !settings.enabled;
        settings.save();
        listener.resetAll();
        sender.sendMessage(settings.enabled ? "§a工作台炸弹：已启用" : "§e工作台炸弹：已停用");
        return 1;
    }

    private int playerCommand(CommandSender sender, String[] args) {
        if (args.length < 2) {
            status(sender);
            return 1;
        }

        String action = args[1].toLowerCase(Locale.ROOT);
        if (action.equals("list")) {
            sender.sendMessage("§7生效玩家：" + settings.describePlayers());
            return 1;
        }
        if (action.equals("clear")) {
            settings.players.clear();
            settings.save();
            listener.resetAll();
            sender.sendMessage("§e已清空生效玩家，现在对所有玩家都不生效。");
            return 1;
        }

        boolean add;
        String name;
        if (args.length >= 3 && (action.equals("add") || action.equals("remove"))) {
            add = action.equals("add");
            name = args[2];
        } else if (action.equals("add")) {
            sender.sendMessage("§c用法：/craftbomb player add <玩家名>");
            return 0;
        } else if (action.equals("remove")) {
            sender.sendMessage("§c用法：/craftbomb player remove <玩家名>");
            return 0;
        } else {
            // /craftbomb player <名字> 等价于 add
            add = true;
            name = args[1];
        }

        Player online = Bukkit.getPlayerExact(name);
        String resolved = online != null ? online.getName() : name;

        if (add) {
            if (online == null) {
                sender.sendMessage("§e玩家 " + name + " 目前不在线，仍按名字记录（online-mode 下名字唯一，进服后即可匹配）。");
            }
            if (settings.addPlayer(resolved)) {
                listener.resetAll();
                sender.sendMessage("§a已加入生效名单：" + resolved);
            } else {
                sender.sendMessage("§e" + resolved + " 已经在名单里了。");
            }
        } else {
            if (settings.removePlayer(resolved)) {
                listener.resetAll();
                sender.sendMessage("§a已移出生效名单：" + resolved);
            } else {
                sender.sendMessage("§e名单里找不到 " + resolved + "。");
            }
        }
        return 1;
    }

    private void status(CommandSender sender) {
        sender.sendMessage("§6=== 工作台炸弹（Paper）===");
        sender.sendMessage("§7状态：§f" + (settings.enabled ? "开启" : "关闭"));
        sender.sendMessage("§7计时：§f" + fmt(settings.delaySeconds) + " 秒（" + settings.delayTicks() + " tick）");
        sender.sendMessage("§7威力：§f" + fmt(settings.power) + " §7（闪电苦力怕 = 6.0）");
        sender.sendMessage("§7冷却：§f" + fmt(settings.cooldownSeconds) + " 秒");
        sender.sendMessage("§7火焰：§f" + (settings.fire ? "开启" : "关闭"));
        sender.sendMessage("§7生效玩家：§f" + settings.describePlayers());
        sender.sendMessage("§7修改计时：§f/craftbomb delay 2.8");
        sender.sendMessage("§7指定玩家：§f/craftbomb player add <名字>");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (!sender.hasPermission("craftbomb.admin")) {
            return List.of();
        }
        if (args.length == 1) {
            return filter(List.of("status", "delay", "power", "cooldown", "toggle", "player", "reload"), args[0]);
        }
        if (args.length == 2 && args[0].equalsIgnoreCase("player")) {
            return filter(List.of("add", "remove", "list", "clear"), args[1]);
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String prefix) {
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(prefix.toLowerCase(Locale.ROOT))) {
                result.add(option);
            }
        }
        return result;
    }

    /** 校验“最多一位小数”的输入 */
    private static Double parse(String raw, double min, double max) {
        if (raw == null) {
            return null;
        }
        String text = raw.trim();
        if (!text.matches(ONE_DECIMAL)) {
            return null;
        }
        double value;
        try {
            value = Double.parseDouble(text);
        } catch (NumberFormatException e) {
            return null;
        }
        if (value < min || value > max) {
            return null;
        }
        return value;
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.1f", value);
    }
}
