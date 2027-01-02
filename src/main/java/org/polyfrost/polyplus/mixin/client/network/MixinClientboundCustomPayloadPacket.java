//~ identifier
package org.polyfrost.polyplus.mixin.client.network;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketUtils;
import net.minecraft.network.protocol.common.ClientCommonPacketListener;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.jspecify.annotations.Nullable;
import org.polyfrost.polyplus.server.ServerChannels;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientboundCustomPayloadPacket.class)
public class MixinClientboundCustomPayloadPacket {
    @Shadow
    @Final
    private CustomPacketPayload payload;

    @Unique
    private byte @Nullable [] polyplus$data;

    @ModifyExpressionValue(
            method = "<clinit>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/codec/StreamCodec;map(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;",
                    ordinal = 0
            )
    )
    private static StreamCodec<RegistryFriendlyByteBuf, ClientboundCustomPayloadPacket> polyplus$keepData(
            StreamCodec<RegistryFriendlyByteBuf, ClientboundCustomPayloadPacket> original
    ) {
        return StreamCodec.of((buffer, packet) -> {
            byte[] data = ((MixinClientboundCustomPayloadPacket) (Object) packet).polyplus$data;
            if (data != null) {
                buffer.writeIdentifier(packet.payload().type().id());
                buffer.writeBytes(data);
            } else {
                original.encode(buffer, packet);
            }
        }, buffer -> {
            int start = buffer.readerIndex();
            ClientboundCustomPayloadPacket packet = original.decode(buffer);
            ((MixinClientboundCustomPayloadPacket) (Object) packet).polyplus$data = ServerChannels.copyData(packet.payload(), buffer, start);
            return packet;
        });
    }

    @Inject(method = "handle(Lnet/minecraft/network/protocol/common/ClientCommonPacketListener;)V", at = @At("HEAD"))
    private void polyplus$receive(ClientCommonPacketListener listener, CallbackInfo ci) {
        byte[] data = polyplus$data;
        if (data == null) return;
        //? if >= 1.21.10 {
        PacketUtils.ensureRunningOnSameThread((ClientboundCustomPayloadPacket) (Object) this, listener, Minecraft.getInstance().packetProcessor());
        //?} else {
        /*PacketUtils.ensureRunningOnSameThread((ClientboundCustomPayloadPacket) (Object) this, listener, Minecraft.getInstance());
        *///?}
        ServerChannels.onPayload(payload, data);
    }
}
//?}
