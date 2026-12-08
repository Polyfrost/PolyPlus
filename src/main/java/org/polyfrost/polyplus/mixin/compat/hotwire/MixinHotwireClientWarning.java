package org.polyfrost.polyplus.mixin.compat.hotwire;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Hotwire opens its own screen over the main menu on every launch until its owner note is dismissed, which is meant
 * for modified clients but also hits every new player. Only the modified client check is kept.
 */
@Pseudo
@Mixin(targets = "dev.moon.hotwire.fabric.ClientWarning", remap = false)
public abstract class MixinHotwireClientWarning {
    @IfModLoaded("hotwire-core")
    @ModifyExpressionValue(method = "openWhenReady", at = @At(value = "INVOKE", target = "Ldev/moon/hotwire/engine/HotwireEngine;isOwnerNoteSeen()Z"), require = 0, remap = false)
    private static boolean polyplus$skipFirstLaunchOpen(boolean seen) {
        return true;
    }
}
