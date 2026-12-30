package org.polyfrost.polyplus.mixin.compat.evergreenhud;

import org.polyfrost.mediasession.MediaFilter;
import org.polyfrost.polyplus.compat.EvergreenMediaCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// HudMedia exists since EvergreenHUD 3.10.5
@Pseudo
@Mixin(targets = "org.polyfrost.evergreenhud.client.utils.media.HudMedia", remap = false)
public class MixinHudMedia {
    @Inject(method = "setFilter", at = @At("RETURN"), require = 0, expect = 0)
    private void polyplus$shareSources(MediaFilter filter, CallbackInfo ci) {
        EvergreenMediaCompat.filterChanged(filter);
    }

    @Inject(method = "release", at = @At("RETURN"), require = 0, expect = 0)
    private void polyplus$forgetSources(CallbackInfo ci) {
        EvergreenMediaCompat.hudRemoved();
    }
}
