package groundfriction.mixin;

import groundfriction.command.FrictionCommand;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.Commands;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 在服务端构建指令树时注册 /friction（与 /craftbomb 互不干扰） */
@Mixin(Commands.class)
public class CommandsMixin {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void groundfriction$registerCommand(Commands.CommandSelection selection, CommandBuildContext context, CallbackInfo ci) {
        FrictionCommand.register(((Commands) (Object) this).getDispatcher());
    }
}
