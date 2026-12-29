package org.polyfrost.polyplus.mixin.compat.hotwire;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moulberry.mixinconstraints.annotations.IfModLoaded;
import org.objectweb.asm.Opcodes;
import org.polyfrost.lint.annotations.AllowInjector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Hotwire opens its whole screen to show a crash report, both during play and at launch for the last session's crash,
 * and players who never opened Hotwire get its first-use warning on top. The report zip is still written to Hotwire's
 * reports folder and Hotwire's other prompts are untouched; only its screen opening by itself after a crash is skipped.
 */
@Pseudo
@Mixin(targets = "dev.moon.hotwire.engine.EngineScreens", remap = false)
public abstract class MixinHotwireCrashNotice {
    @AllowInjector.CancellableInject(reason = "Hotwire is not on the class path, so a wrap could not know the method's parameters")
    @IfModLoaded("hotwire-core")
    @Inject(method = "openOnCrashReport", at = @At("HEAD"), cancellable = true, require = 0, remap = false)
    private void polyplus$skipCrashOpen(CallbackInfo ci) {
        ci.cancel();
    }

    // Hotwire opens itself for a crash it caught when the player left a world under 90 s ago; with no leave time it
    // only adds the crash to its screen if that is already shown
    @IfModLoaded("hotwire-core")
    @ModifyExpressionValue(method = "lambda$offerCaughtCrash$0", at = @At(value = "FIELD", target = "Ldev/moon/hotwire/engine/EngineScreens;leftWorldAt:J", opcode = Opcodes.GETFIELD), require = 0, remap = false)
    private long polyplus$skipCaughtCrashOpen(long leftWorldAt) {
        return 0L;
    }
}
//?}
