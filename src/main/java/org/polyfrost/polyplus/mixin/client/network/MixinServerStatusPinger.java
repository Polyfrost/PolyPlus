package org.polyfrost.polyplus.mixin.client.network;

//? if >= 26.4 {
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.SharedConstants;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerStatusPinger;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.EventLoopGroupHolder;
import org.polyfrost.polyplus.client.network.ProtocolSpoof;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerStatusPinger.class)
public class MixinServerStatusPinger {
    @WrapMethod(method = "pingServer")
    private void polyplus$probeAs264(ServerData data, Runnable onPersistentDataChange, Runnable onPongResponse, EventLoopGroupHolder eventLoopGroupHolder, Operation<Void> original) {
        Runnable onPong = ProtocolSpoof.probeBeforePong(
                data,
                SharedConstants.getCurrentVersion().protocolVersion(),
                onPongResponse,
                // the copy has no icon, so the server's would always look like a change worth saving
                (probe, onProbePong) -> original.call(probe, (Runnable) () -> {}, onProbePong, eventLoopGroupHolder)
        );
        original.call(data, onPersistentDataChange, onPong, eventLoopGroupHolder);
    }

    @Inject(method = "onPingFailed", at = @At("HEAD"))
    private void polyplus$finishFailedProbe(Component reason, ServerData data, CallbackInfo ci) {
        ProtocolSpoof.onPingFailed(data);
    }
}
//?}
