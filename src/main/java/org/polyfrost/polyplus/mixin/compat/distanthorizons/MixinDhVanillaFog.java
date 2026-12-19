package org.polyfrost.polyplus.mixin.compat.distanthorizons;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if dh {
/*import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import org.polyfrost.polyplus.compat.distanthorizons.DhLobbyGuard;
*///?}

@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.common.commonMixins.MixinVanillaFogCommon", remap = false)
public abstract class MixinDhVanillaFog {
    //? if dh {
    /*//? if >= 1.21.6 {
    @WrapMethod(method = "cancelFog()Z", remap = false, require = 0, expect = 0)
    //?} else {
    /^@WrapMethod(method = "cancelFog", remap = false, require = 0, expect = 0)
    ^///?}
    private static boolean polyplus$inline$keepLobbyFog(Operation<Boolean> original) {
        return !DhLobbyGuard.skipRender() && original.call();
    }
    *///?}
}
