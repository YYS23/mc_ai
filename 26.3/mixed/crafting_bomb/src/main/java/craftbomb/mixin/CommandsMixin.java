package craftbomb.mixin;

import craftbomb.command.CraftBombCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在服务端构建指令树时注册 /craftbomb */
@Mixin(Commands.class)
public class CommandsMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void craftbomb$registerCommand(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        CraftBombCommand.register(((Commands) (Object) this).getDispatcher());
    }
}
