package org.polyfrost.polyplus.mixin.compat.distanthorizons;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

//? if dh {
/*import org.polyfrost.polyplus.compat.distanthorizons.DhLobbyGuard;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
*///?}

@Pseudo
@Mixin(targets = "com.seibel.distanthorizons.core.api.internal.ClientApi", remap = false)
public abstract class MixinDhClientApi {
    //? if dh {
    /*@WrapMethod(method = "renderLods()V", remap = false, require = 0, expect = 0)
    private void polyplus$skipLobbyLods(Operation<Void> original) {
        if (DhLobbyGuard.skipRender()) {
            return;
        }
        original.call();
    }

    @WrapMethod(method = "renderDeferredLodsForShaders()V", remap = false, require = 0, expect = 0)
    private void polyplus$skipLobbyDeferredLods(Operation<Void> original) {
        if (DhLobbyGuard.skipRender()) {
            return;
        }
        original.call();
    }

    @WrapMethod(method = "renderFadeOpaque()V", remap = false, require = 0, expect = 0)
    private void polyplus$skipLobbyFadeOpaque(Operation<Void> original) {
        if (DhLobbyGuard.skipRender()) {
            return;
        }
        original.call();
    }

    @WrapMethod(method = "renderFadeTransparent()V", remap = false, require = 0, expect = 0)
    private void polyplus$skipLobbyFadeTransparent(Operation<Void> original) {
        if (DhLobbyGuard.skipRender()) {
            return;
        }
        original.call();
    }
    *///?}
}
