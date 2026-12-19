package groundfriction.mixin;

import groundfriction.GroundFrictionConfig;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * 生物层兜底：直接改写 LivingEntity 计算移动时拿到的摩擦系数，
 * 这样即使脚下方块（冰、黏液块等）自写覆写了 Block#getFriction，玩家和生物依然滑。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntityFrictionMixin {

    @ModifyVariable(method = "handleRelativeFrictionAndCalculateMovement", at = @At("HEAD"), argsOnly = true, index = 2)
    private float groundfriction$overrideLivingFriction(float friction) {
        return GroundFrictionConfig.enabled ? (float) GroundFrictionConfig.friction : friction;
    }
}
