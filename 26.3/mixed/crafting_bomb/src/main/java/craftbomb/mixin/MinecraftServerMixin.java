package craftbomb.mixin;

import craftbomb.CraftBombTracker;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.function.BooleanSupplier;

/** 每个服务端 tick 末尾检查所有玩家的工作台界面计时 */
@Mixin(MinecraftServer.class)
public class MinecraftServerMixin {

    @Inject(method = "tickServer", at = @At("TAIL"))
    private void craftbomb$tickServer(BooleanSupplier hasTimeLeft, CallbackInfo ci) {
        CraftBombTracker.tick((MinecraftServer) (Object) this);
    }
}
