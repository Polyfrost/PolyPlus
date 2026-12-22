package org.polyfrost.polyplus.mixin.compat.euphoria;

import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// SodiumConsole moved from `integration` to `integration.sodium` in EuphoriaPatcher 1.10.0; keep both.
@Pseudo
@Mixin(targets = {
        "com.euphoriapatches.euphoria_patcher.integration.sodium.SodiumConsole",
        "com.euphoriapatches.euphoria_patcher.integration.SodiumConsole"
}, remap = false)
public class MixinSodiumConsole {
    @AllowInjector.CancellableInject(reason = "Hiding the popup messages is the whole point")
    @Inject(
            method = "logMessage(IILjava/lang/String;)V",
            at = @At("HEAD"),
            cancellable = true,
            remap = false,
            require = 0,
            expect = 0
    )
    private static void polyplus$hidePopupMessages(CallbackInfo ci) {
        ci.cancel();
    }
}
