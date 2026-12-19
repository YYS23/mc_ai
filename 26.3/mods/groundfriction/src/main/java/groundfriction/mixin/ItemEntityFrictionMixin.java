package groundfriction.mixin;

import groundfriction.GroundFrictionConfig;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * 掉落物层兜底：ItemEntity 每 tick 用脚下方块摩擦乘速度，
 * 这里把该调用的返回值换成统一值，保证掉落物和生物滑得一样。
 */
@Mixin(ItemEntity.class)
public abstract class ItemEntityFrictionMixin {

    @Redirect(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float groundfriction$overrideItemFriction(Block block) {
        return GroundFrictionConfig.enabled ? (float) GroundFrictionConfig.friction : block.getFriction();
    }
}
