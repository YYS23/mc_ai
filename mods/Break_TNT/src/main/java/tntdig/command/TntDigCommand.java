package tntdig.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.permissions.Permissions;
import tntdig.TntDigConfig;

/**
 * /tntdig 指令：两套功能分别开关、查看状态、重载配置。
 */
public final class TntDigCommand {

    private TntDigCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tntdig")
                .requires(source -> source.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER))
                .then(Commands.literal("status").executes(TntDigCommand::status))
                .then(Commands.literal("reload").executes(TntDigCommand::reload))
                .then(Commands.literal("tnt")
                        .then(Commands.literal("on").executes(ctx -> setTnt(ctx.getSource(), true)))
                        .then(Commands.literal("off").executes(ctx -> setTnt(ctx.getSource(), false))))
                .then(Commands.literal("creeper")
                        .then(Commands.literal("on").executes(ctx -> setCreeper(ctx.getSource(), true)))
                        .then(Commands.literal("off").executes(ctx -> setCreeper(ctx.getSource(), false)))));
    }

    private static int setTnt(CommandSourceStack source, boolean on) {
        TntDigConfig.breakTnt.enabled = on;
        TntDigConfig.save();
        source.sendSuccess(() -> Component.literal(on
                ? "§aTNT 破方块已开启：破坏方块会在原地生成点燃的 TNT"
                : "§7TNT 破方块已关闭：破坏方块恢复原版"), true);
        return 1;
    }

    private static int setCreeper(CommandSourceStack source, boolean on) {
        TntDigConfig.creeperAll.enabled = on;
        TntDigConfig.save();
        source.sendSuccess(() -> Component.literal(on
                ? "§a全员苦力怕已开启：所有生物（烈焰人/末影龙除外）会追踪并自爆"
                : "§7全员苦力怕已关闭：生物恢复原有 AI"), true);
        return 1;
    }

    private static int reload(CommandContext<CommandSourceStack> ctx) {
        TntDigConfig.load();
        ctx.getSource().sendSuccess(() -> Component.literal("§a配置已重新读取：config/tntdig.json（生物排除名单对已生成的生物不追溯）"), true);
        return 1;
    }

    private static int status(CommandContext<CommandSourceStack> ctx) {
        CommandSourceStack source = ctx.getSource();
        TntDigConfig.BreakTnt b = TntDigConfig.breakTnt;
        TntDigConfig.CreeperAll c = TntDigConfig.creeperAll;

        source.sendSuccess(() -> Component.literal("""
                §eTNT 破方块：%s
                §7  引信：%d tick（约 %.1f 秒） · 创造模式：%s
                §e全员苦力怕：%s
                §7  探测 %.0f 格 · 触发 %.1f 格 · 取消 %.1f 格
                §7  引信 %d tick · 威力 %.1f · 速度 %.2f · 追创造玩家：%s
                §7  排除：%s
                §7配置文件：config/tntdig.json"""
                .formatted(
                        b.enabled ? "§a开启" : "§7关闭",
                        b.fuseTicks, b.fuseTicks / 20.0D,
                        b.includeCreative ? "§a是" : "§7否",
                        c.enabled ? "§a开启" : "§7关闭",
                        c.detectRange, c.triggerRange, c.escapeRange,
                        c.fuseTicks, c.explosionPower, c.chaseSpeed,
                        c.trackCreativePlayers ? "§a是" : "§7否",
                        String.join("§7, §f", c.excludedEntities))), false);
        return 1;
    }
}
