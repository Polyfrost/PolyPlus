package org.polyfrost.polyplus.mixin.compat.dynamicfps;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.compat.DynamicFpsCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
//? if > 1.8.9 {
@Mixin(targets = "dynamic_fps.impl.DynamicFPSMod", remap = false)
//?} else {
/*@Mixin(targets = "net.lostluma.dynamic_fps.impl.fabric.DynamicFPSMod", remap = false)
*///?}
public class MixinDynamicFPSMod {
    //? if > 1.8.9 {
    @Inject(method = "checkForRender()Z", at = @At("HEAD"), remap = false, require = 0, expect = 0)
    private static void polyplus$trackAnimations(CallbackInfoReturnable<Boolean> cir) {
        DynamicFpsCompat.frame();
    }
    //?}

    @WrapMethod(method = "checkForRender(J)Z", remap = false, require = 0, expect = 0)
    private static boolean polyplus$renderDuringAnimations(long timeSinceLastRender, Operation<Boolean> original) {
        if (DynamicFpsCompat.holding()) return true;
        return original.call(timeSinceLastRender);
    }

    @WrapMethod(method = "powerState", remap = false, require = 0, expect = 0)
    private static Object polyplus$focusedDuringAnimations(Operation<Object> original) {
        //? if = 1.8.9 {
        /*DynamicFpsCompat.frame();
        *///?}
        Object held = DynamicFpsCompat.heldState();
        if (held != null) return held;
        return original.call();
    }
}
