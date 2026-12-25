package org.polyfrost.polyplus.mixin.compat.essential;

import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "gg.essential.partnermod.EssentialPartner", remap = false)
public class MixinEssentialPartner {
    @AllowInjector.CancellableInject(reason = "Skipping the partner ad button is the whole point")
    @Inject(method = "createButton", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void polyplus$noAdButton(CallbackInfo ci) {
        ci.cancel();
    }
}
