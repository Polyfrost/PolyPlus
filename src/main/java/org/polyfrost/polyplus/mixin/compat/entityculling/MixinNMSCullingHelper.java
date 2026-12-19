package org.polyfrost.polyplus.mixin.compat.entityculling;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.api.lobby.LobbyApi;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = {"dev.tr7zw.entityculling.NMSCullingHelper", "dev.tr7zw.entityculling.util.NMSCullingHelper"}, remap = false)
public class MixinNMSCullingHelper {
    @WrapMethod(method = "ignoresCulling", remap = false, require = 0, expect = 0)
    private static boolean polyplus$keepLobbyEntities(Operation<Boolean> original) {
        if (LobbyApi.isRendering()) return true;
        return original.call();
    }
}
//?}
