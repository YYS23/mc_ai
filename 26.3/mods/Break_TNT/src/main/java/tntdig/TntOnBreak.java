package tntdig;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.item.PrimedTnt;

/**
 * 需求 1：玩家破坏方块后，在方块底部中心生成一个点燃的 TNT。
 * 位置和原版点燃 TNT 方块一致：(x+0.5, y, z+0.5)。
 */
public final class TntOnBreak {

    private TntOnBreak() {
    }

    public static void afterBlockDestroyed(ServerPlayer player, BlockPos pos) {
        TntDigConfig.BreakTnt cfg = TntDigConfig.breakTnt;
        if (!cfg.enabled) return;
        if (player.isSpectator()) return;
        if (!cfg.includeCreative && player.isCreative()) return;

        ServerLevel level = player.level();
        int fuse = cfg.fuseTicks;
        if (fuse < 0) fuse = 0;
        if (fuse > 72000) fuse = 72000;

        PrimedTnt tnt = new PrimedTnt(level, pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, player);
        tnt.setFuse(fuse);
        level.addFreshEntity(tnt);
        level.playSound(null, tnt.getX(), tnt.getY(), tnt.getZ(), SoundEvents.TNT_PRIMED,
                SoundSource.BLOCKS, 1.0F, 1.0F);
    }
}
