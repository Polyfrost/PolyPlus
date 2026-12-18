package org.polyfrost.polyplus.mixin.client.network;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.netty.bootstrap.AbstractBootstrap;
import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import org.polyfrost.polyplus.client.network.p2p.EosP2PChannel;
import org.polyfrost.polyplus.client.network.p2p.P2PConnectionContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
//? if >= 26.4 {
/*import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.ClientboundPacketListener;
import org.polyfrost.polyplus.client.network.ProtocolSpoof;
import org.polyfrost.polyplus.mixin.client.access.ClientHandshakePacketListenerAccessor;
*///?}

@Mixin(value = Connection.class, priority = 1001)
public abstract class MixinConnection {
    @WrapOperation(
        method = "connect",
        at = @At(
            value = "INVOKE",
            target = "channel(Ljava/lang/Class;)Lio/netty/bootstrap/AbstractBootstrap;"
        ),
        require = 0
    )
    private static AbstractBootstrap polyplus$redirectChannel(
        @Coerce AbstractBootstrap<?, ?> bootstrap,
        Class<? extends Channel> channelClass,
        Operation<AbstractBootstrap> original
    ) {
        if (P2PConnectionContext.hasPendingJoin()) {
            return original.call(bootstrap, EosP2PChannel.class);
        }
        return original.call(bootstrap, channelClass);
    }

    //? if >= 26.4 {
    /*// the handshake lambda in initiateServerboundConnection
    @ModifyExpressionValue(
        method = "lambda$initiateServerboundConnection$0",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldVersion;protocolVersion()I")
    )
    private int polyplus$spoofProtocol(int protocol, @Local(argsOnly = true) ClientboundPacketListener listener) {
        return listener instanceof ClientHandshakePacketListenerAccessor handshake
            ? ProtocolSpoof.protocolFor(handshake.polyplus$getServerData(), protocol)
            : protocol;
    }
    *///?}
}
