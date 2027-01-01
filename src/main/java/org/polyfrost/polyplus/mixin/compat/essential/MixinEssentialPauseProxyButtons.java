package org.polyfrost.polyplus.mixin.compat.essential;

import org.polyfrost.lint.annotations.AllowInjector;
import com.bawnorton.mixinsquared.TargetHandler;
import net.minecraft.client.gui.screens.PauseScreen;
import org.polyfrost.polyplus.client.gui.pausescreen.PauseCaptureInit;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PauseScreen.class, priority = 1500)
public class MixinEssentialPauseProxyButtons {
    @TargetHandler(mixin = "gg.essential.mixins.transformers.client.gui.MixinGuiPauseMenu_ProxyButtons", name = "addProxyButtons")
    @AllowInjector.CancellableInject(reason = "Only skips Essential's own proxy button handler, which no other mod targets")
    @Inject(method = "@MixinSquared:Handler", at = @At("HEAD"), cancellable = true, require = 0, expect = 0)
    private void polyplus$skipOnPauseCapture(CallbackInfo ci) {
        if (PauseCaptureInit.getRunning()) ci.cancel();
    }
}
