package org.polyfrost.polyplus.mixin.compat.spatialgui;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyScene;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "org.tastytrash.spatialGUI.client.SpatialGUIClient", remap = false)
public class MixinSpatialGUIClient {
    @WrapMethod(method = "shouldHookScreen", require = 0)
    private static boolean polyplus$skipLobby(Operation<Boolean> original) {
        if (LobbyScene.showing()) return false;
        return original.call();
    }
}
//?}
