package org.polyfrost.polyplus.mixin.client;

//? if > 1.8.9 && < 26.3 {
/*import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
//? if >= 1.21.11 {
import net.minecraft.util.Util;
//?} else {
/^import net.minecraft.Util;
^///?}

@Mixin(Util.OS.class)
public class MixinUtilOpenUri {
    @WrapOperation(
        //? if >= 1.21.11 {
        method = "openUri(Ljava/net/URI;)V",
        //?} else {
        /^method = "method_671(Ljava/net/URI;)Ljava/lang/Process;", // the doPrivileged lambda in openUri
        ^///?}
        at = @At(value = "INVOKE", target = "Ljava/lang/Runtime;exec([Ljava/lang/String;)Ljava/lang/Process;")
    )
    private Process polyplus$discardOpenerOutput(Runtime runtime, String[] command, Operation<Process> original) throws IOException {
        // Vanilla closes the opener's output right away, and libgamemodeauto prints in every child process, so SIGPIPE kills it
        if ((Object) this != Util.OS.LINUX) return original.call(runtime, command);
        return new ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
    }
}
*///?}
