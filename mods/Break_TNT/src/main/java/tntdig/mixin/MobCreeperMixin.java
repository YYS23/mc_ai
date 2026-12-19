package tntdig.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tntdig.CreeperBehavior;

/**
 * 需求 2 的安装点：每个 Mob 第一次在服务端 tick 时，向它的 GoalSelector 里加一次苦力怕行为。
 * 用 @Unique 字段保证每个实体只装一次，不每 tick 扫描。
 */
@Mixin(Mob.class)
public abstract class MobCreeperMixin {

    @Unique
    private boolean tntdig$creeperGoalInstalled;

    @Inject(method = "tick", at = @At("HEAD"))
    private void tntdig$installCreeperBehavior(CallbackInfo ci) {
        if (tntdig$creeperGoalInstalled) return;

        Mob self = (Mob) (Object) this;
        if (!(self.level() instanceof ServerLevel)) return;
        if (CreeperBehavior.install(self)) {
            tntdig$creeperGoalInstalled = true;
        }
    }
}
