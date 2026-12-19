package org.polyfrost.polyplus.mixin.client.lobby;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.mojang.blaze3d.audio.Channel;
import org.polyfrost.polyplus.client.lobby.LobbySoundGate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Channel.class)
public class MixinChannel {
    @WrapMethod(method = "play")
    private void polyplus$holdLobbyStart(Operation<Void> original) {
        if (LobbySoundGate.play((Channel) (Object) this)) return;
        original.call();
    }
}
//?}
