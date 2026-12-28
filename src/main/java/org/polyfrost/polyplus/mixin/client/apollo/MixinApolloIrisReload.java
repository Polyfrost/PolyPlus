package org.polyfrost.polyplus.mixin.client.apollo;

//? if >= 26.2 {
import org.polyfrost.polyplus.client.apollo.ApolloServerRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Apollo `disable-chunk-reloading` server rule: F3 with Iris' reload key does nothing while the rule is on. */
@Pseudo
@Mixin(targets = "net.irisshaders.iris.Iris", remap = false)
public class MixinApolloIrisReload {
    @Inject(method = "handleDebugKeys", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private static void polyplus$apolloShaderReload(CallbackInfoReturnable<Boolean> cir) {
        if (ApolloServerRules.getDisableChunkReloading()) cir.setReturnValue(false);
    }
}
//?}
