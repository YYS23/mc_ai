package groundfriction.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import groundfriction.GroundFrictionConfig;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * /friction 指令：设置统一地面摩擦、开关与查看状态，全部即时生效并写入配置文件。
 *
 * 摩擦值含义：每 tick 保留的速度比例。原版地面 0.6，冰 0.98，1.0 表示完全不减速。
 */
public final class FrictionCommand {

    /** 0 / 0.9 / 1 / 1.000 这类，最多三位小数 */
    private static final Pattern VALUE_PATTERN = Pattern.compile("\\d(\\.\\d{1,3})?");

    private FrictionCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("friction")
                .then(Commands.literal("on").executes(ctx -> setEnabled(ctx.getSource(), true)))
                .then(Commands.literal("off").executes(ctx -> setEnabled(ctx.getSource(), false)))
                .then(Commands.literal("status").executes(FrictionCommand::status))
                .then(Commands.argument("摩擦值", StringArgumentType.word())
                        .suggests((ctx, builder) -> {
                            builder.suggest("0.6");
                            builder.suggest("0.98");
                            builder.suggest("0.99");
                            builder.suggest("0.999");
                            return builder.buildFuture();
                        })
                        .executes(ctx -> setFriction(ctx.getSource(), StringArgumentType.getString(ctx, "摩擦值")))));
    }

    private static int setFriction(CommandSourceStack source, String raw) {
        if (!VALUE_PATTERN.matcher(raw).matches()) {
            source.sendFailure(Component.literal("§c摩擦值格式不对：只支持 0 到 1，最多三位小数，例如 0.999"));
            return 0;
        }
        double value;
        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            source.sendFailure(Component.literal("§c摩擦值无法解析：" + raw));
            return 0;
        }
        if (value < 0.0D || value > 1.0D) {
            source.sendFailure(Component.literal("§c摩擦值必须在 0.000 到 1.000 之间"));
            return 0;
        }
        GroundFrictionConfig.friction = value;
        GroundFrictionConfig.save();
        source.sendSuccess(() -> Component.literal("§a地面摩擦已设为 " + fmt(value)
                + "（越大越滑，原版地面 0.6、冰 0.98）"), true);
        return 1;
    }

    private static int setEnabled(CommandSourceStack source, boolean on) {
        GroundFrictionConfig.enabled = on;
        GroundFrictionConfig.save();
        source.sendSuccess(() -> Component.literal(on
                ? "§a地面摩擦已启用：" + fmt(GroundFrictionConfig.friction)
                : "§7地面摩擦已停用，恢复原版方块摩擦"), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        source.sendSuccess(() -> Component.literal("""
                §e地面摩擦：%s
                §7当前值：%s（越大越滑；原版地面 0.6，冰 0.98，1.0 不减速）
                §7配置文件：config/groundfriction.json"""
                .formatted(GroundFrictionConfig.enabled ? "§a启用" : "§7停用", fmt(GroundFrictionConfig.friction))), false);
        return 1;
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%.3f", value);
    }
}
