package speedboost.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import speedboost.SpeedBoostConfig;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * /speedboost 指令：调节全体移动速度加成、开关与查看状态。
 *
 * 参数是「额外比例」：0.2 = ×1.2（速度 I），1 = ×2，2.5 = ×3.5。
 */
public final class SpeedBoostCommand {

    /** 0 / 0.2 / 1 / 10 这类，最多两位小数 */
    private static final Pattern VALUE_PATTERN = Pattern.compile("\\d{1,2}(\\.\\d{1,2})?");

    private SpeedBoostCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("speedboost")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("on").executes(ctx -> setEnabled(ctx.getSource(), true)))
                .then(Commands.literal("off").executes(ctx -> setEnabled(ctx.getSource(), false)))
                .then(Commands.literal("status").executes(SpeedBoostCommand::status))
                .then(Commands.argument("加成", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("0.2");
                            builder.suggest("0.5");
                            builder.suggest("1");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> setBonus(ctx.getSource(), StringArgumentType.getString(ctx, "加成")))));
    }

    private static int setBonus(CommandSourceStack source, String raw) {
        if (!VALUE_PATTERN.matcher(raw).matches()) {
            source.sendFailure(Component.literal("§c格式不对：只支持 0 到 10，最多两位小数，例如 0.2"));
            return 0;
        }
        double value;
        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            source.sendFailure(Component.literal("§c数值无法解析：" + raw));
            return 0;
        }
        if (value < 0.0D || value > 10.0D) {
            source.sendFailure(Component.literal("§c加成必须在 0 到 10 之间（0.2 = 速度 I）"));
            return 0;
        }
        SpeedBoostConfig.speedBonus = value;
        SpeedBoostConfig.save();
        source.sendSuccess(() -> Component.literal("§a全体移动速度加成已设为 +" + fmt(value)
                + "（" + fmt(value * 100.0D) + "% ，0.2 等同速度 I）"), true);
        return 1;
    }

    private static int setEnabled(CommandSourceStack source, boolean on) {
        SpeedBoostConfig.enabled = on;
        SpeedBoostConfig.save();
        source.sendSuccess(() -> Component.literal(on
                ? "§a全体加速已启用：+" + fmt(SpeedBoostConfig.speedBonus * 100.0D) + "%"
                : "§7全体加速已停用，所有生物恢复原始移速"), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.literal("""
                §e全体加速：%s
                §7当前加成：+%s%%（0.2 = 速度 I，1 = 翻倍）
                §7配置文件：config/speedboost.json"""
                .formatted(SpeedBoostConfig.enabled ? "§a启用" : "§7停用",
                        fmt(SpeedBoostConfig.speedBonus * 100.0D))), false);
        return 1;
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }
}
