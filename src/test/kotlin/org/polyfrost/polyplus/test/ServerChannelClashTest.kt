package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import io.netty.buffer.Unpooled
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.minecraft.core.RegistryAccess
import net.minecraft.network.FriendlyByteBuf
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket
import net.minecraft.network.protocol.common.ServerboundCustomPayloadPacket
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.server.RawPayload
import org.polyfrost.polyplus.server.ServerChannels

class ServerChannelClashTest {
    private class OtherPayload(private val type: CustomPacketPayload.Type<OtherPayload>, val size: Int) : CustomPacketPayload {
        override fun type(): CustomPacketPayload.Type<OtherPayload> = type
    }

    private val data = ByteArray(10_000) { it.toByte() }

    private fun registerOther(channel: String) {
        val type = CustomPacketPayload.Type<OtherPayload>(Identifier.parse(channel))
        val codec: StreamCodec<FriendlyByteBuf, OtherPayload> = StreamCodec.of(
            { buffer, payload -> buffer.writeZero(payload.size) },
            { buffer -> OtherPayload(type, buffer.readableBytes()).also { buffer.skipBytes(it.size) } },
        )
        //? if >= 26.1 {
        PayloadTypeRegistry.serverboundPlay().register(type, codec)
        PayloadTypeRegistry.clientboundPlay().register(type, codec)
        //?} else {
        /*PayloadTypeRegistry.playC2S().register(type, codec)
        PayloadTypeRegistry.playS2C().register(type, codec)
        *///?}
    }

    private fun assertKept(id: Identifier, packet: ClientboundCustomPayloadPacket) {
        val recorded = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
        ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.encode(recorded, packet)
        assertEquals(id, Identifier.STREAM_CODEC.decode(recorded))
        assertArrayEquals(data, ByteArray(recorded.readableBytes()).also { recorded.readBytes(it) })
    }

    private fun assertBothWork(channel: String) {
        val id = Identifier.parse(channel)
        val incoming = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
        Identifier.STREAM_CODEC.encode(incoming, id)
        incoming.writeBytes(data)
        val packet = ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.decode(incoming)
        assertEquals(data.size, (packet.payload() as OtherPayload).size)
        assertKept(id, packet)

        val outgoing = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
        ServerboundCustomPayloadPacket.STREAM_CODEC.encode(outgoing, ServerboundCustomPayloadPacket(RawPayload(CustomPacketPayload.Type(id), data)))
        assertEquals(id, Identifier.STREAM_CODEC.decode(outgoing))
        assertArrayEquals(data, ByteArray(outgoing.readableBytes()).also { outgoing.readBytes(it) })
    }

    @Test
    fun `keeps the bytes of a channel nobody else registered when encoded again`() {
        val id = Identifier.parse("polyplus_test:alone")
        ServerChannels.register("polyplus_test:alone") {}
        val incoming = RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY)
        Identifier.STREAM_CODEC.encode(incoming, id)
        incoming.writeBytes(data)
        val packet = ClientboundCustomPayloadPacket.GAMEPLAY_STREAM_CODEC.decode(incoming)
        assertKept(id, packet)
    }

    @Test
    fun `shares a channel another mod registered first`() {
        registerOther("polyplus_test:first")
        ServerChannels.register("polyplus_test:first") {}
        assertBothWork("polyplus_test:first")
    }

    @Test
    fun `shares a channel another mod registers later`() {
        ServerChannels.register("polyplus_test:later") {}
        registerOther("polyplus_test:later")
        assertBothWork("polyplus_test:later")
    }
}
//?}
