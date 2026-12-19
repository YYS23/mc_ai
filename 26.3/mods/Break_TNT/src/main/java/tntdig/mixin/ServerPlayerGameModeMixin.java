package tntdig.mixin;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import tntdig.TntOnBreak;

/**
 * 需求 1 的入口：玩家破坏方块统一走 ServerPlayerGameMode#destroyBlock。
 * 只在真正破坏成功（返回 true）时，于原方块位置生成点燃的 TNT。
 */
@Mixin(ServerPlayerGameMode.class)
public abstract class ServerPlayerGameModeMixin {

    @Shadow
    @Final
    protected ServerPlayer player;

    @Inject(method = "destroyBlock", at = @At("RETURN"))
    private void tntdig$spawnTntAfterBreak(BlockPos pos, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        TntOnBreak.afterBlockDestroyed(this.player, pos);
    }
}
