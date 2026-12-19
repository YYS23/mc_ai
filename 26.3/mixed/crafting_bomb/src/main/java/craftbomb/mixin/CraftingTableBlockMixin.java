package craftbomb.mixin;

import craftbomb.CraftBombTracker;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 记录玩家右键的是哪一个工作台，爆炸时以它为爆心 */
@Mixin(CraftingTableBlock.class)
public class CraftingTableBlockMixin {

    @Inject(method = "useWithoutItem", at = @At("RETURN"))
    private void craftbomb$rememberCraftingTable(BlockState state, Level level, BlockPos pos, Player player,
                                                 BlockHitResult hitResult, CallbackInfoReturnable<InteractionResult> cir) {
        if (player instanceof ServerPlayer serverPlayer) {
            CraftBombTracker.recordTable(serverPlayer, pos, level.dimension());
        }
    }
}
