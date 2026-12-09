package org.polyfrost.polyplus.mixin.compat.iris;

import org.polyfrost.polyplus.compat.iris.IrisLobbyUniforms;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
//? if >= 26.4 {
/*import com.llamalad7.mixinextras.sugar.Local;
import net.irisshaders.iris.gl.uniform.UniformHolder;
*///?} else {
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.gl.uniform.DynamicUniformHolder;
//?}

@Pseudo
@Mixin(targets = "net.irisshaders.iris.uniforms.CommonUniforms", remap = false)
public class MixinIrisCommonUniforms {
    //? if >= 26.4 {
    /*// Iris 1.12 gathers per-frame uniforms once per pipeline into a shared buffer
    @Inject(method = "addNonDynamicUniforms", at = @At("TAIL"), remap = false, require = 0)
    private static void polyplus$lobbyWave(CallbackInfo ci, @Local(argsOnly = true) UniformHolder uniforms) {
        IrisLobbyUniforms.register(uniforms);
    }
    *///?} else {
    @Inject(
            method = "addDynamicUniforms(Lnet/irisshaders/iris/gl/uniform/DynamicUniformHolder;Lnet/irisshaders/iris/gl/state/FogMode;)V",
            at = @At("TAIL"),
            remap = false,
            require = 0
    )
    private static void polyplus$lobbyWave(DynamicUniformHolder uniforms, FogMode fogMode, CallbackInfo ci) {
        IrisLobbyUniforms.register(uniforms);
    }
    //?}
}
