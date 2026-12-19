package craftbomb.mixin.client;

import craftbomb.CraftBombConfig;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 不在界面右上角生成“配方书”按钮 */
@Mixin(AbstractRecipeBookScreen.class)
public class AbstractRecipeBookScreenMixin {

    @Inject(method = "initButton", at = @At("HEAD"), cancellable = true)
    private void craftbomb$removeRecipeBookButton(CallbackInfo ci) {
        if (CraftBombConfig.disableRecipeBook) {
            ci.cancel();
        }
    }
}
