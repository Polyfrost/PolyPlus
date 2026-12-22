package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 && < 26.3 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import net.minecraft.util.Util;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Util.OS.class)
public class MixinUtilOpenUri {
    @WrapOperation(
        method = "openUri(Ljava/net/URI;)V",
        at = @At(value = "INVOKE", target = "Ljava/lang/Runtime;exec([Ljava/lang/String;)Ljava/lang/Process;")
    )
    private Process polyplus$discardOpenerOutput(Runtime runtime, String[] command, Operation<Process> original) throws IOException {
        if ((Object) this != Util.OS.LINUX) return original.call(runtime, command);
        return new ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
    }
}
//?}
