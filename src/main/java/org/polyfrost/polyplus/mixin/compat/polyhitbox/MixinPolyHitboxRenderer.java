package org.polyfrost.polyplus.mixin.compat.polyhitbox;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.polyfrost.polyhitbox.render.HitboxRenderer", remap = false)
public class MixinPolyHitboxRenderer {
    @WrapMethod(method = "beginFrame", remap = false, require = 0, expect = 0)
    private boolean polyplus$hideInLobby(Operation<Boolean> original) {
        if (LobbyScene.terrainActive()) return false;
        return original.call();
    }
}
