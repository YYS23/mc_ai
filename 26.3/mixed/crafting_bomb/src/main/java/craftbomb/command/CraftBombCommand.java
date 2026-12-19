package craftbomb.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import craftbomb.CraftBombConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * /craftbomb 指令：调节计时、威力、冷却与开关，全部即时生效并写入配置文件。
 */
public final class CraftBombCommand {

    private static final String ONE_DECIMAL = "\\d{1,2}(\\.\\d)?";

    private CraftBombCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("craftbomb")
                .then(Commands.literal("delay")
                        .then(Commands.argument("秒", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("1.0");
                                    builder.suggest("2.8");
                                    builder.suggest("5.0");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> setDelay(ctx.getSource(), StringArgumentType.getString(ctx, "秒")))))
                .then(Commands.literal("power")
                        .then(Commands.argument("威力", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("3.0");
                                    builder.suggest("6.0");
                                    builder.suggest("10.0");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> setPower(ctx.getSource(), StringArgumentType.getString(ctx, "威力")))))
                .then(Commands.literal("cooldown")
                        .then(Commands.argument("秒", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    builder.suggest("0");
                                    builder.suggest("5.0");
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> setCooldown(ctx.getSource(), StringArgumentType.getString(ctx, "秒")))))
                .then(Commands.literal("toggle")
                        .executes(CraftBombCommand::toggle))
                .then(Commands.literal("status")
                        .executes(CraftBombCommand::status))
        );
    }

    private static int setDelay(CommandSourceStack source, String raw) {
        Double value = parse(raw, 0.1D, 60.0D);
        if (value == null) {
            source.sendFailure(Component.literal("§c格式错误：只支持一位小数，范围 0.1–60，例如 2.8"));
            return 0;
        }
        CraftBombConfig.delaySeconds = value;
        CraftBombConfig.save();
        int ticks = CraftBombConfig.delayTicks();
        source.sendSuccess(() -> Component.literal("§a工作台炸弹：打开界面 " + fmt(value) + " 秒后爆炸（" + ticks + " tick）"), true);
        return 1;
    }

    private static int setPower(CommandSourceStack source, String raw) {
        Double value = parse(raw, 0.0D, 100.0D);
        if (value == null) {
            source.sendFailure(Component.literal("§c格式错误：只支持一位小数，范围 0–100，例如 6.0"));
            return 0;
        }
        CraftBombConfig.power = (float) (double) value;
        CraftBombConfig.save();
        source.sendSuccess(() -> Component.literal("§a工作台炸弹：威力已设为 " + fmt(value) + "（闪电苦力怕为 6.0）"), true);
        return 1;
    }

    private static int setCooldown(CommandSourceStack source, String raw) {
        Double value = parse(raw, 0.0D, 60.0D);
        if (value == null) {
            source.sendFailure(Component.literal("§c格式错误：只支持一位小数，范围 0–60，例如 5.0"));
            return 0;
        }
        CraftBombConfig.cooldownSeconds = value;
        CraftBombConfig.save();
        source.sendSuccess(() -> Component.literal("§a工作台炸弹：冷却已设为 " + fmt(value) + " 秒"), true);
        return 1;
    }

    private static int toggle(CommandContext<CommandSourceStack> ctx) {
        CraftBombConfig.enabled = !CraftBombConfig.enabled;
        CraftBombConfig.save();
        boolean enabled = CraftBombConfig.enabled;
        ctx.getSource().sendSuccess(() -> Component.literal(enabled
                ? "§a工作台炸弹：已启用"
                : "§e工作台炸弹：已停用"), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.literal("""
                §6=== 工作台炸弹 ===
                §7状态：§f%s
                §7计时：§f%s 秒（%d tick）
                §7威力：§f%s §7（闪电苦力怕 = 6.0）
                §7冷却：§f%s 秒
                §7火焰：§f%s
                §7配方书：§f%s
                §7修改计时：§f/craftbomb delay 2.8
                """.formatted(
                CraftBombConfig.enabled ? "开启" : "关闭",
                fmt(CraftBombConfig.delaySeconds),
                CraftBombConfig.delayTicks(),
                fmt(CraftBombConfig.power),
                fmt(CraftBombConfig.cooldownSeconds),
                CraftBombConfig.fire ? "开启" : "关闭",
                CraftBombConfig.disableRecipeBook ? "已禁用" : "启用"
        )), false);
        return 1;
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
