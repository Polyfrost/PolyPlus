package org.polyfrost.polyplus.mixin.compat.iris;

import com.llamalad7.mixinextras.sugar.Local;
import org.polyfrost.polyplus.compat.iris.IrisLobbyReveal;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pipeline.transform.TransformPatcher", remap = false)
public abstract class MixinIrisTransformPatcher {
    @ModifyVariable(method = "patchSodium", at = @At("HEAD"), argsOnly = true, ordinal = 1, remap = false, require = 0, expect = 0)
    private static @Nullable String polyplus$lobbyVertex(
            @Nullable String vertex,
            @Local(argsOnly = true, ordinal = 0) @Nullable String name,
            @Local(argsOnly = true, ordinal = 2) @Nullable String geometry,
            @Local(argsOnly = true, ordinal = 3) @Nullable String tessControl,
            @Local(argsOnly = true, ordinal = 4) @Nullable String tessEval,
            @Local(argsOnly = true, ordinal = 5) @Nullable String fragment
    ) {
        return IrisLobbyReveal.vertex(name, vertex, geometry, tessControl, tessEval, fragment);
    }

    @ModifyVariable(method = "patchSodium", at = @At("HEAD"), argsOnly = true, ordinal = 5, remap = false, require = 0, expect = 0)
    private static @Nullable String polyplus$lobbyFragment(
            @Nullable String fragment,
            @Local(argsOnly = true, ordinal = 0) @Nullable String name,
            @Local(argsOnly = true, ordinal = 1) @Nullable String vertex,
            @Local(argsOnly = true, ordinal = 2) @Nullable String geometry,
            @Local(argsOnly = true, ordinal = 3) @Nullable String tessControl,
            @Local(argsOnly = true, ordinal = 4) @Nullable String tessEval
    ) {
        return IrisLobbyReveal.fragment(name, vertex, geometry, tessControl, tessEval, fragment);
    }
}
