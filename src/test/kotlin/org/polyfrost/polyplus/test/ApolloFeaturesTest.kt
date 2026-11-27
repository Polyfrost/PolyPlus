package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.ByteString
import com.google.protobuf.util.JsonFormat
import com.lunarclient.apollo.transfer.v1.PingData
import com.lunarclient.apollo.transfer.v1.PingResponse
import com.lunarclient.apollo.transfer.v1.TransferResponse
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects
import org.polyfrost.polyplus.client.apollo.ServerPinger
import org.polyfrost.polyplus.server.apollo.ApolloEntityRef
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloReplies
import org.polyfrost.polyplus.server.apollo.ColoredFire
import org.polyfrost.polyplus.server.apollo.Entity
import org.polyfrost.polyplus.server.apollo.Glow
import org.polyfrost.polyplus.server.apollo.Limb
import org.polyfrost.polyplus.server.apollo.Transfer
import java.util.UUID

class ApolloFeaturesTest {
    private val requestId = Transfer.RequestId("0f8e5c4a-1111-2222-3333-444455556666".toByteArray())
    private val registry = JsonFormat.TypeRegistry.newBuilder()
        .add(PingResponse.getDescriptor()).add(TransferResponse.getDescriptor()).build()

    @AfterEach
    fun clear() = ApolloEntityEffects.clear()

    @Test
    fun `ping response parses with the generated classes`() {
        val results = listOf(ApolloReplies.PingResult("mc.example.net", 42), ApolloReplies.PingResult("down.example.net", null))
        val expected = PingResponse.newBuilder().setRequestId(ByteString.copyFrom(requestId.bytes))
            .addPingData(PingData.newBuilder().setServerIp("mc.example.net").setStatus(PingData.Status.STATUS_SUCCESS).setPing(42))
            .addPingData(PingData.newBuilder().setServerIp("down.example.net").setStatus(PingData.Status.STATUS_TIMED_OUT))
            .build()

        assertEquals(expected, Any.parseFrom(ApolloReplies.pingResponse(requestId, results, false)).unpack(PingResponse::class.java))
        val json = Any.newBuilder()
        JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloReplies.pingResponse(requestId, results, true).toString(Charsets.UTF_8), json)
        assertEquals(expected, json.build().unpack(PingResponse::class.java))
    }

    @Test
    fun `transfer response parses with the generated classes`() {
        for (accepted in listOf(true, false)) {
            val status = if (accepted) TransferResponse.Status.STATUS_ACCEPTED else TransferResponse.Status.STATUS_REJECTED
            val expected = TransferResponse.newBuilder().setRequestId(ByteString.copyFrom(requestId.bytes)).setStatus(status).build()
            assertEquals(expected, Any.parseFrom(ApolloReplies.transferResponse(requestId, accepted, false)).unpack(TransferResponse::class.java))
            val json = Any.newBuilder()
            JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloReplies.transferResponse(requestId, accepted, true).toString(Charsets.UTF_8), json)
            assertEquals(expected, json.build().unpack(TransferResponse::class.java))
        }
    }

    @Test
    fun `server addresses resolve like vanilla`() {
        assertEquals("127.0.0.1" to 25566, ServerPinger.resolve("127.0.0.1:25566"))
        assertEquals("::1" to 25565, ServerPinger.resolve("[::1]"))
        assertEquals("::1" to 1234, ServerPinger.resolve("[::1]:1234"))
        assertEquals("localhost" to 25565, ServerPinger.resolve("localhost"))
    }

    @Test
    fun `entity effects follow the server and clear with the session`() {
        ApolloEntityEffects.initialize()
        val player = UUID.randomUUID()
        assertFalse(ApolloEntityEffects.active)

        ApolloFeatures.handle(Glow.Override(player, 0xFF00FF00.toInt()))
        ApolloFeatures.handle(ColoredFire.Override(player, 0xFF0000FF.toInt()))
        ApolloFeatures.handle(Limb.ArmorPieces(player, setOf(Limb.Armor.HELMET, Limb.Armor.BOOTS), true))
        ApolloFeatures.handle(Limb.ArmorPieces(player, setOf(Limb.Armor.BOOTS), false))
        ApolloFeatures.handle(Limb.BodyParts(player, setOf(Limb.Body.LEFT_ARM), true))
        ApolloFeatures.handle(Entity.RainbowSheep(listOf(ApolloEntityRef(7, null)), true))
        ApolloFeatures.handle(Entity.Flip(listOf(ApolloEntityRef(0, player)), true))

        assertTrue(ApolloEntityEffects.active)
        assertEquals(0xFF00FF00.toInt(), ApolloEntityEffects.glowColor(player))
        assertEquals(0xFF0000FF.toInt(), ApolloEntityEffects.fireColor(player))
        assertTrue(ApolloEntityEffects.isArmorHidden(player, Limb.Armor.HELMET))
        assertFalse(ApolloEntityEffects.isArmorHidden(player, Limb.Armor.BOOTS))
        assertTrue(ApolloEntityEffects.isBodyPartHidden(player, Limb.Body.LEFT_ARM))
        assertTrue(ApolloEntityEffects.isRainbowSheep(7, null))
        assertFalse(ApolloEntityEffects.isRainbowSheep(8, null))
        assertTrue(ApolloEntityEffects.isFlipped(99, player))
        assertFalse(ApolloEntityEffects.isFlipped(0, UUID.randomUUID()))

        ApolloFeatures.handle(Glow.Override(UUID.randomUUID(), null))
        ApolloFeatures.handle(Glow.Reset(player))
        assertNull(ApolloEntityEffects.glowColor(player))

        ApolloFeatures.reset()
        assertFalse(ApolloEntityEffects.active)
        assertNull(ApolloEntityEffects.fireColor(player))
        assertFalse(ApolloEntityEffects.isFlipped(99, player))
    }

    @Test
    fun `entities match by id when the client never learned the server's UUID`() {
        // 1.8.9 through ViaRewind: the server names mob 42 by id and UUID, the client knows it by id with its own UUID
        ApolloFeatures.reset()
        val serverUuid = UUID.randomUUID()
        ApolloFeatures.handle(Entity.RainbowSheep(listOf(ApolloEntityRef(42, serverUuid)), true))
        ApolloFeatures.handle(Entity.Flip(listOf(ApolloEntityRef(42, serverUuid)), true))
        assertTrue(ApolloEntityEffects.isRainbowSheep(42, UUID.randomUUID()))
        assertTrue(ApolloEntityEffects.isFlipped(42, UUID.randomUUID()))
        assertTrue(ApolloEntityEffects.isFlipped(7, serverUuid))

        ApolloFeatures.handle(Entity.Flip(listOf(ApolloEntityRef(42, serverUuid)), false))
        assertFalse(ApolloEntityEffects.isFlipped(42, UUID.randomUUID()))
        ApolloFeatures.reset()
    }
}
