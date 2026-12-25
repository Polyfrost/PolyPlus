package org.polyfrost.polyplus.mixin.compat.voicechat;

import org.polyfrost.polyplus.client.network.p2p.EosP2PAddress;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import java.net.SocketAddress;

@Pseudo
@Mixin(targets = "de.maxhenkel.voicechat.voice.client.ClientManager", remap = false)
public class MixinClientManager {
    @Inject(method = "resolveAddress", at = @At("HEAD"), cancellable = true, remap = false, require = 0, expect = 0)
    private static void polyplus$resolveP2PAddress(SocketAddress socketAddress, CallbackInfoReturnable<String> cir) {
        if (socketAddress instanceof EosP2PAddress) cir.setReturnValue("127.0.0.1");
    }
}
