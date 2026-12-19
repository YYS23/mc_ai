package dev.crafttp;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class CraftTpCommand {
    private CraftTpCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("crafttp")
                .then(Commands.literal("dims")
                        .then(Commands.literal("two").executes(ctx -> setMode(ctx, CraftTpConfig.DimensionMode.TWO)))
                        .then(Commands.literal("three").executes(ctx -> setMode(ctx, CraftTpConfig.DimensionMode.THREE)))
                        .then(Commands.literal("toggle").executes(CraftTpCommand::toggleMode)))
                .then(Commands.literal("on").executes(ctx -> setEnabled(ctx, true)))
                .then(Commands.literal("off").executes(ctx -> setEnabled(ctx, false)))
                .then(Commands.literal("status").executes(CraftTpCommand::status))
                .then(Commands.literal("test").executes(CraftTpCommand::test)));
    }

    private static int setMode(CommandContext<CommandSourceStack> ctx, CraftTpConfig.DimensionMode mode) {
        CraftTp.config.dimensionMode = mode;
        CraftTp.config.save();
        ctx.getSource().sendSuccess(() -> Component.literal("维度池已切换为：" + describeMode(mode)), false);
        return 1;
    }

    private static int toggleMode(CommandContext<CommandSourceStack> ctx) {
        CraftTpConfig.DimensionMode next = CraftTp.config.dimensionMode == CraftTpConfig.DimensionMode.THREE
                ? CraftTpConfig.DimensionMode.TWO : CraftTpConfig.DimensionMode.THREE;
        return setMode(ctx, next);
    }

    private static int setEnabled(CommandContext<CommandSourceStack> ctx, boolean enabled) {
        CraftTp.config.enabled = enabled;
        CraftTp.config.save();
        ctx.getSource().sendSuccess(() -> Component.literal(enabled ? "合成传送已开启" : "合成传送已关闭"), false);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        CraftTpConfig cfg = CraftTp.config;
        String text = "合成传送：" + (cfg.enabled ? "开启" : "关闭")
                + "\n维度池：" + describeMode(cfg.dimensionMode)
                + "\n跨维概率：" + percent(cfg.crossDimensionChance)
                + "　原地升空：" + percent(cfg.liftChance) + "（+" + cfg.liftHeight + " 格）"
                + "\n下界虚空：" + percent(cfg.netherVoidChance)
                + "　冷却：" + String.format("%.2f", cfg.cooldownTicks / 20.0) + " 秒"
                + "　延迟：" + String.format("%.2f", cfg.teleportDelayTicks / 20.0) + " 秒";
        ctx.getSource().sendSuccess(() -> Component.literal(text), false);
        return 1;
    }

    private static int test(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("只有玩家可以执行这个测试"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("手动触发一次传送"), false);
        TeleportManager.force(player);
        return 1;
    }

    private static String describeMode(CraftTpConfig.DimensionMode mode) {
        return mode == CraftTpConfig.DimensionMode.THREE ? "主世界 + 下界 + 末地（三选一）" : "主世界 + 下界（二选一）";
    }

    private static String percent(double value) {
        return Math.round(value * 100.0) + "%";
    }
}
