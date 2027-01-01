//~ identifier
package org.polyfrost.polyplus.mixin.client.network;

//? if > 1.8.9 {
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket;
import org.polyfrost.polyplus.server.RawPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerboundCustomPayloadPacket.class)
public class MixinServerboundCustomPayloadPacket {
    @ModifyExpressionValue(
            method = "<clinit>",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/network/codec/StreamCodec;map(Ljava/util/function/Function;Ljava/util/function/Function;)Lnet/minecraft/network/codec/StreamCodec;"
            )
    )
    private static StreamCodec<FriendlyByteBuf, ServerboundCustomPayloadPacket> polyplus$writeRaw(
            StreamCodec<FriendlyByteBuf, ServerboundCustomPayloadPacket> original
    ) {
        return StreamCodec.of((buffer, packet) -> {
            if (packet.payload() instanceof RawPayload raw) {
                buffer.writeIdentifier(raw.type().id());
                buffer.writeBytes(raw.getData());
            } else {
                original.encode(buffer, packet);
            }
        }, original);
    }
}
//?}
