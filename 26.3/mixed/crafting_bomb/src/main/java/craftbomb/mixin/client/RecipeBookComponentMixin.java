package craftbomb.mixin.client;

import craftbomb.CraftBombConfig;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 配方书面板永不显示、也无法被打开 */
@Mixin(RecipeBookComponent.class)
public class RecipeBookComponentMixin {

    @Inject(method = "toggleVisibility", at = @At("HEAD"), cancellable = true)
    private void craftbomb$noToggle(CallbackInfo ci) {
        if (CraftBombConfig.disableRecipeBook) {
            ci.cancel();
        }
    }

    @Inject(method = "isVisible", at = @At("RETURN"), cancellable = true)
    private void craftbomb$neverVisible(CallbackInfoReturnable<Boolean> cir) {
        if (CraftBombConfig.disableRecipeBook) {
            cir.setReturnValue(false);
        }
    }
}
