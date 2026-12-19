package speedboost.mixin;

import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import speedboost.SpeedBoostConfig;

/**
 * 给每个生物的移动速度挂一个统一修饰符。
 *
 * 用 ADD_MULTIPLIED_TOTAL、amount=0.2，等价于药水「速度 I」（移动速度 ×1.2）。
 * 用 transient 修饰符而不是药水效果：不占效果栏、牛奶洗不掉。
 *
 * 两个挂载点：
 * 1. 构造完成时立刻挂上——新生成的生物、刚登入的玩家马上生效，不依赖实体 tick。
 * 2. tick 时补挂——覆盖存档里早就存在的生物，以及被其它逻辑清掉修饰符的情况。
 * 两个入口都只是查一次 map，命中即返回，开销可以忽略。
 */
@Mixin(LivingEntity.class)
public abstract class LivingEntitySpeedMixin {

    @Unique
    private static final Identifier SPEEDBOOST_ID = Identifier.fromNamespaceAndPath("speedboost", "bonus");

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;)V", at = @At("TAIL"))
    private void speedboost$onConstruct(CallbackInfo ci) {
        speedboost$ensureModifier();
    }

    @Inject(method = "tick", at = @At("HEAD"))
    private void speedboost$onTick(CallbackInfo ci) {
        speedboost$ensureModifier();
    }

    @Unique
    private void speedboost$ensureModifier() {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide()) {
            return;
        }
        AttributeInstance instance = self.getAttribute(Attributes.MOVEMENT_SPEED);
        if (instance == null) {
            return;
        }

        AttributeModifier existing = instance.getModifier(SPEEDBOOST_ID);

        if (!SpeedBoostConfig.enabled) {
            if (existing != null) {
                instance.removeModifier(SPEEDBOOST_ID);
            }
            return;
        }

        double wanted = SpeedBoostConfig.speedBonus;
        if (existing != null) {
            if (Double.compare(existing.amount(), wanted) == 0) {
                return;
            }
            instance.removeModifier(SPEEDBOOST_ID);
        }
        instance.addTransientModifier(new AttributeModifier(SPEEDBOOST_ID, wanted,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
    }
}
