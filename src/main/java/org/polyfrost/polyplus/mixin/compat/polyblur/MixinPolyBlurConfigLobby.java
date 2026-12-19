package org.polyfrost.polyplus.mixin.compat.polyblur;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.polyfrost.polyblur.client.PolyBlurConfig", remap = false)
public class MixinPolyBlurConfigLobby {
    @WrapMethod(method = "isEnabled", remap = false, require = 0, expect = 0)
    private boolean polyplus$sharpLobby(Operation<Boolean> original) {
        if (LobbyScene.terrainActive() || LobbyScene.showing()) return false;
        return original.call();
    }
}
