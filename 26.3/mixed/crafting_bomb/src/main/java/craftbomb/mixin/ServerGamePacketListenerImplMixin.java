package craftbomb.mixin;

import craftbomb.CraftBombConfig;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 服务端拒绝“按配方书自动摆放”的请求 */
@Mixin(ServerGamePacketListenerImpl.class)
public class ServerGamePacketListenerImplMixin {

    @Inject(method = "handlePlaceRecipe", at = @At("HEAD"), cancellable = true)
    private void craftbomb$blockRecipeBook(ServerboundPlaceRecipePacket packet, CallbackInfo ci) {
        if (CraftBombConfig.disableRecipeBook) {
            ci.cancel();
        }
    }
}
