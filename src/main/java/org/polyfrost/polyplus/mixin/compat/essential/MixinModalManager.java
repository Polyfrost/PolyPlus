package org.polyfrost.polyplus.mixin.compat.essential;

import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "gg.essential.partnermod.modal.ModalManager", remap = false)
public class MixinModalManager {
    @AllowInjector.CancellableInject(reason = "Skipping the partner modal is the whole point")
    @Inject(method = "registerEvents", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void polyplus$noModalEvents(CallbackInfo ci) {
        ci.cancel();
    }

    @AllowInjector.CancellableInject(reason = "Skipping the partner modal is the whole point")
    @Inject(method = "setModal", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private void polyplus$noModal(CallbackInfo ci) {
        ci.cancel();
    }
}
