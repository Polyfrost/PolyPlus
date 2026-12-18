package org.polyfrost.polyplus.mixin.client.network;

//? if >= 26.4 {
/*import net.minecraft.client.multiplayer.ServerData;
import org.polyfrost.polyplus.client.network.ProtocolSpoof;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

// the anonymous "Server Connector" thread started by ConnectScreen#connect
@Mixin(targets = "net.minecraft.client.gui.screens.ConnectScreen$1")
public class MixinConnectScreenConnector {
    @Shadow
    @Final
    ServerData val$server;

    @Inject(method = "run", at = @At("HEAD"))
    private void polyplus$pingForProtocol(CallbackInfo ci) {
        ProtocolSpoof.pingIfMissing(this.val$server);
    }
}
*///?}
