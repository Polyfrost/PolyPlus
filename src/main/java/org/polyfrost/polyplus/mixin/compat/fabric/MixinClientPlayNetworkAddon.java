package org.polyfrost.polyplus.mixin.compat.fabric;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import org.polyfrost.polyplus.client.lobby.LobbyCompat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.fabricmc.fabric.impl.networking.client.ClientPlayNetworkAddon", remap = false)
public class MixinClientPlayNetworkAddon {
    @WrapMethod(method = "invokeInitEvent", remap = false, require = 0)
    private void polyplus$quietLobbyConnection(Operation<Void> original) {
        if (LobbyCompat.quietConnection()) return;
        original.call();
    }
}
//?}
