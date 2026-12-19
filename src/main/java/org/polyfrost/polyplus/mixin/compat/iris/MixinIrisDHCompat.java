package org.polyfrost.polyplus.mixin.compat.iris;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import org.objectweb.asm.Opcodes;
import org.polyfrost.polyplus.compat.iris.IrisLobbyDh;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.compat.dh.DHCompat", remap = false)
public abstract class MixinIrisDHCompat {
    @ModifyExpressionValue(
            method = "<init>(Lnet/irisshaders/iris/pipeline/IrisRenderingPipeline;Z)V",
            at = @At(value = "FIELD", target = "Lnet/irisshaders/iris/compat/dh/DHCompat;dhPresent:Z", opcode = Opcodes.GETSTATIC),
            remap = false,
            require = 0,
            expect = 0
    )
    private boolean polyplus$inertForLobby(boolean present, IrisRenderingPipeline pipeline) {
        return present && !IrisLobbyDh.isBuilding() && !IrisLobbyDh.isLobbyPipeline(pipeline);
    }

    @WrapMethod(method = "checkFrame()Z", remap = false, require = 0, expect = 0)
    private static boolean polyplus$noLobbyFrameCheck(Operation<Boolean> original) {
        Boolean held = IrisLobbyDh.frameCheck();
        if (held != null) {
            return held;
        }
        return original.call();
    }

    @WrapMethod(method = "hasRenderingEnabled()Z", remap = false, require = 0, expect = 0)
    private static boolean polyplus$noLobbyRendering(Operation<Boolean> original) {
        if (IrisLobbyDh.engaged()) {
            return false;
        }
        return original.call();
    }
}
