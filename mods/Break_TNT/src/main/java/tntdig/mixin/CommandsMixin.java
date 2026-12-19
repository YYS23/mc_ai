package tntdig.mixin;

import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import tntdig.command.TntDigCommand;

/** 在服务端构建指令树时注册 /tntdig */
@Mixin(Commands.class)
public class CommandsMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void tntdig$registerCommand(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        TntDigCommand.register(((Commands) (Object) this).getDispatcher());
    }
}
