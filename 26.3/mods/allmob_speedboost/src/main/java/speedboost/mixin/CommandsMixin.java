package speedboost.mixin;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import speedboost.command.SpeedBoostCommand;

/** 在服务端构建指令树时注册 /speedboost */
@Mixin(Commands.class)
public class CommandsMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void speedboost$registerCommand(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        SpeedBoostCommand.register(((Commands) (Object) this).getDispatcher());
    }
}
