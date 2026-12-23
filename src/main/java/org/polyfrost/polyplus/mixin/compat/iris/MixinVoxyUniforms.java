package org.polyfrost.polyplus.mixin.compat.iris;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.joml.Matrix4f;
import org.polyfrost.polyplus.compat.iris.IrisLobbyVoxy;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.iris.VoxyUniforms", remap = false)
public abstract class MixinVoxyUniforms {
    @ModifyReturnValue(method = "getProjection()Lorg/joml/Matrix4f;", at = @At("RETURN"), remap = false, require = 0)
    private static Matrix4f polyplus$lobbyProjection(Matrix4f original) {
        return IrisLobbyVoxy.projection(original);
    }

    @ModifyReturnValue(method = "getModelView()Lorg/joml/Matrix4f;", at = @At("RETURN"), remap = false, require = 0)
    private static Matrix4f polyplus$lobbyModelView(Matrix4f original) {
        return IrisLobbyVoxy.modelView(original);
    }

    @ModifyReturnValue(method = "getViewProjection()Lorg/joml/Matrix4f;", at = @At("RETURN"), remap = false, require = 0)
    private static Matrix4f polyplus$lobbyViewProjection(Matrix4f original) {
        return IrisLobbyVoxy.viewProjection(original);
    }
}
