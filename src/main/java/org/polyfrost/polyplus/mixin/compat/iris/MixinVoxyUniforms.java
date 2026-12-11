package org.polyfrost.polyplus.mixin.compat.iris;

import org.joml.Matrix4f;
import org.polyfrost.polyplus.compat.iris.IrisLobbyVoxy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.iris.VoxyUniforms", remap = false)
public abstract class MixinVoxyUniforms {
    @Inject(method = "getProjection()Lorg/joml/Matrix4f;", at = @At("RETURN"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void polyplus$lobbyProjection(CallbackInfoReturnable<Matrix4f> cir) {
        cir.setReturnValue(IrisLobbyVoxy.projection(cir.getReturnValue()));
    }

    @Inject(method = "getModelView()Lorg/joml/Matrix4f;", at = @At("RETURN"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void polyplus$lobbyModelView(CallbackInfoReturnable<Matrix4f> cir) {
        cir.setReturnValue(IrisLobbyVoxy.modelView(cir.getReturnValue()));
    }

    @Inject(method = "getViewProjection()Lorg/joml/Matrix4f;", at = @At("RETURN"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void polyplus$lobbyViewProjection(CallbackInfoReturnable<Matrix4f> cir) {
        cir.setReturnValue(IrisLobbyVoxy.viewProjection(cir.getReturnValue()));
    }
}
