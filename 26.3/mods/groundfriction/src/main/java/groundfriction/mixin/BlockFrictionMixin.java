package groundfriction.mixin;

import groundfriction.GroundFrictionConfig;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * 方块层面统一摩擦：任何读取 Block#getFriction 的实体（掉落物、船、矿车等）都拿到同一数值。
 *
 * 注意：冰、黏液块等子类若自行覆写了 getFriction 会绕开这里，因此生物与掉落物另有实体层注入兜底。
 */
@Mixin(Block.class)
public abstract class BlockFrictionMixin {

    @Inject(method = "getFriction", at = @At("RETURN"), cancellable = true)
    private void groundfriction$overrideBlockFriction(CallbackInfoReturnable<Float> cir) {
        if (GroundFrictionConfig.enabled) {
            cir.setReturnValue((float) GroundFrictionConfig.friction);
        }
    }
}
