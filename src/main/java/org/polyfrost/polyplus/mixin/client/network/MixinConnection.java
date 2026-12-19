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
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.ClientboundPacketListener;
import net.minecraft.network.ProtocolInfo;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import org.polyfrost.polyplus.client.network.ProtocolSpoof;
import org.polyfrost.polyplus.mixin.client.access.ServerStatusListenerAccessor;
//?}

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
    private static AbstractBootstrap<?, ?> polyplus$redirectChannel(
            @Coerce AbstractBootstrap<?, ?> bootstrap,
            Class<? extends Channel> channelClass,
            Operation<AbstractBootstrap<?, ?>> original
    ) {
        if (P2PConnectionContext.hasPendingJoin()) {
            return original.call(bootstrap, EosP2PChannel.class);
        }
        return original.call(bootstrap, channelClass);
    }

    //? if >= 26.4 {
    // the handshake lambda in initiateServerboundConnection
    @ModifyExpressionValue(
            method = "lambda$initiateServerboundConnection$0",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/WorldVersion;protocolVersion()I")
    )
    private int polyplus$spoofProtocol(int protocol, ProtocolInfo<?> outbound, ClientboundPacketListener listener) {
        if (listener instanceof ClientHandshakePacketListenerImpl handshake) return ProtocolSpoof.protocolFor(handshake.serverData, protocol);
        if (listener instanceof ServerStatusListenerAccessor status) return ProtocolSpoof.protocolFor(status.polyplus$getData(), protocol);
        return protocol;
    }
    //?}
}
