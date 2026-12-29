package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.ByteString
import com.google.protobuf.util.JsonFormat
import com.google.protobuf.Value
import com.lunarclient.apollo.configurable.v1.ConfigurableSettings
import com.lunarclient.apollo.modsetting.v1.InstalledModsResponse
import com.lunarclient.apollo.modsetting.v1.ModOptionStatus
import com.lunarclient.apollo.modsetting.v1.ModStatusResponse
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
import java.net.InetAddress
import java.util.UUID
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.polyfrost.polyplus.server.OptionValue
import org.polyfrost.polyplus.server.ServerCommand

class ApolloFeaturesTest {
    private val requestId = Transfer.RequestId("0f8e5c4a-1111-2222-3333-444455556666".toByteArray())
    private val registry = JsonFormat.TypeRegistry.newBuilder()
        .add(PingResponse.getDescriptor()).add(TransferResponse.getDescriptor()).add(ConfigurableSettings.getDescriptor())
        .add(InstalledModsResponse.getDescriptor()).add(ModStatusResponse.getDescriptor()).build()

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
    fun `mod settings reply parses with the generated classes`() {
        // what Apollo's ModSettingModule reads back: the mod_setting module with each option's value now in use
        val values = linkedMapOf(
            "waypoints.enabled" to JsonPrimitive(false),
            "waypoints.death-waypoint" to JsonPrimitive(true),
            "zoom.zoom-factor" to JsonPrimitive(0.0),
            "crosshair.style" to JsonPrimitive("CROSS"),
        )
        val expected = ConfigurableSettings.newBuilder().setApolloModule("mod_setting").setEnable(true)
            .putProperties("waypoints.enabled", Value.newBuilder().setBoolValue(false).build())
            .putProperties("waypoints.death-waypoint", Value.newBuilder().setBoolValue(true).build())
            .putProperties("zoom.zoom-factor", Value.newBuilder().setNumberValue(0.0).build())
            .putProperties("crosshair.style", Value.newBuilder().setStringValue("CROSS").build())
            .build()
        val proto = Any.parseFrom(ApolloReplies.modSettings(values, false)).unpack(ConfigurableSettings::class.java)
        assertEquals(expected, proto)
        // false and 0 must still be present, or the server would read the value as unset
        assertEquals(Value.KindCase.BOOL_VALUE, proto.getPropertiesOrThrow("waypoints.enabled").kindCase)
        assertEquals(Value.KindCase.NUMBER_VALUE, proto.getPropertiesOrThrow("zoom.zoom-factor").kindCase)
        val json = Any.newBuilder()
        JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloReplies.modSettings(values, true).toString(Charsets.UTF_8), json)
        assertEquals(expected, json.build().unpack(ConfigurableSettings::class.java))
    }

    @Test
    fun `mod setting responses complete the request in one page`() {
        val id = ByteString.copyFrom(requestId.bytes)
        val installed = InstalledModsResponse.newBuilder().setRequestId(id).setPage(0).setTotalPages(1).build()
        assertEquals(installed, Any.parseFrom(ApolloReplies.modSettingResponse(requestId, false, emptyMap(), false).single()).unpack(InstalledModsResponse::class.java))
        val installedJson = Any.newBuilder()
        JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloReplies.modSettingResponse(requestId, false, emptyMap(), true).single().toString(Charsets.UTF_8), installedJson)
        assertEquals(installed, installedJson.build().unpack(InstalledModsResponse::class.java))

        // page 0 replaces everything Apollo stored for the player, so it lists what was reported before
        val reported = linkedMapOf("waypoints.enabled" to JsonPrimitive(false), "zoom.zoom-factor" to JsonPrimitive(2.5))
        val status = ModStatusResponse.newBuilder().setRequestId(id).setTotalPages(1)
            .addModOptions(ModOptionStatus.newBuilder().setKey("waypoints.enabled").setValue(Value.newBuilder().setBoolValue(false)))
            .addModOptions(ModOptionStatus.newBuilder().setKey("zoom.zoom-factor").setValue(Value.newBuilder().setNumberValue(2.5)))
            .build()
        assertEquals(status, Any.parseFrom(ApolloReplies.modSettingResponse(requestId, true, reported, false).single()).unpack(ModStatusResponse::class.java))
        val statusJson = Any.newBuilder()
        JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloReplies.modSettingResponse(requestId, true, reported, true).single().toString(Charsets.UTF_8), statusJson)
        assertEquals(status, statusJson.build().unpack(ModStatusResponse::class.java))
    }

    @Test
    fun `mod settings reply holds only options the client applies`() {
        val commands = listOf(
            ServerCommand.SetOptions(linkedMapOf("waypoints.enabled" to OptionValue.Bool(false), "unbound.option" to OptionValue.Bool(true))),
            ServerCommand.SetOptions(linkedMapOf("waypoints.death-waypoint" to null, "combat.disable-miss-penalty" to OptionValue.Bool(true))),
            ServerCommand.ResetNotifications,
        )
        val current = mapOf(
            "waypoints.enabled" to JsonPrimitive(false),
            // reset by the server (null): the player's own value is what's in use now
            "waypoints.death-waypoint" to JsonPrimitive(true),
            "combat.disable-miss-penalty" to JsonPrimitive(true),
        )
        val values = ApolloReplies.modSettingValues(commands) { current[it] }
        assertEquals(mapOf("waypoints.enabled" to JsonPrimitive(false), "waypoints.death-waypoint" to JsonPrimitive(true)), values)
        assertTrue(ApolloReplies.modSettingValues(listOf(ServerCommand.ResetNotifications)) { JsonPrimitive(true) }.isEmpty())
        assertTrue(ApolloReplies.modSettingValues(commands) { JsonNull }.isEmpty())

        val color = listOf(ServerCommand.SetOptions(mapOf("damage-tint.vignette-color" to OptionValue.Str("80ff2010"))))
        val rgba = JsonArray(listOf(255, 32, 16, 128).map(::JsonPrimitive))
        for (stored in listOf(rgba, JsonObject(mapOf("rgba" to rgba, "chroma" to JsonPrimitive(true))))) {
            assertEquals(mapOf("damage-tint.vignette-color" to JsonPrimitive("80ff2010")), ApolloReplies.modSettingValues(color) { stored })
        }
    }

    @Test
    fun `mod status responses page by 100 like Lunar Client`() {
        val values = (0 until 250).associate { "option-$it" to JsonPrimitive(it) }
        for (json in listOf(false, true)) {
            val pages = ApolloReplies.modSettingResponse(requestId, true, values, json).map { bytes ->
                if (!json) return@map Any.parseFrom(bytes).unpack(ModStatusResponse::class.java)
                val any = Any.newBuilder()
                JsonFormat.parser().usingTypeRegistry(registry).merge(bytes.toString(Charsets.UTF_8), any)
                any.build().unpack(ModStatusResponse::class.java)
            }
            assertEquals(listOf(0, 1, 2), pages.map { it.page })
            assertEquals(listOf(3, 3, 3), pages.map { it.totalPages })
            assertEquals(listOf(100, 100, 50), pages.map { it.modOptionsCount })
            assertEquals("option-249", pages.last().modOptionsList.last().key)
        }
    }

    @Test
    fun `ping requests dedupe and ping at most 10 like Lunar Client`() {
        val servers = (1..12).map { "s$it.example.com" } + "s1.example.com"
        val plan = ServerPinger.plan(servers)
        assertEquals(servers.distinct(), plan.map { it.first })
        assertEquals(List(10) { true } + listOf(false, false), plan.map { it.second })
        assertEquals(emptyList<Pair<String, Boolean>>(), ServerPinger.plan(emptyList()))
    }

    @Test
    fun `server addresses parse like vanilla`() {
        assertEquals("127.0.0.1" to 25566, ServerPinger.parse("127.0.0.1:25566"))
        assertEquals("::1" to 25565, ServerPinger.parse("[::1]"))
        assertEquals("::1" to 1234, ServerPinger.parse("[::1]:1234"))
        assertEquals("localhost" to 25565, ServerPinger.parse("localhost"))
    }

    @Test
    fun `local addresses are not pinged`() {
        for (ip in listOf("127.0.0.1", "0.0.0.0", "10.1.2.3", "172.16.0.1", "192.168.1.1", "169.254.1.1", "::1", "fe80::1", "fd00::1")) {
            assertTrue(ServerPinger.isLocal(InetAddress.getByName(ip)), ip)
        }
        for (ip in listOf("1.1.1.1", "172.32.0.1", "2606:4700::1")) assertFalse(ServerPinger.isLocal(InetAddress.getByName(ip)), ip)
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

    @Test
    fun `coloured fire drops on unload and id matches drop on level change`() {
        ApolloEntityEffects.initialize()
        ApolloFeatures.reset()
        val player = UUID.randomUUID()
        val loaded = mutableSetOf(player)
        ApolloFeatures.handle(ColoredFire.Override(player, 0xFF0000FF.toInt()))
        ApolloFeatures.handle(Entity.Flip(listOf(ApolloEntityRef(42, null), ApolloEntityRef(0, player)), true))

        ApolloEntityEffects.pruneFire { it in loaded }
        assertEquals(0xFF0000FF.toInt(), ApolloEntityEffects.fireColor(player))
        loaded.clear()
        ApolloEntityEffects.pruneFire { it in loaded }
        assertNull(ApolloEntityEffects.fireColor(player))

        ApolloFeatures.handle(ColoredFire.Override(player, 0xFF0000FF.toInt()))
        ApolloEntityEffects.pruneFire { true }
        ApolloEntityEffects.persistFireOnUnload = true
        ApolloEntityEffects.pruneFire { false }
        assertEquals(0xFF0000FF.toInt(), ApolloEntityEffects.fireColor(player))

        ApolloEntityEffects.levelChanged()
        assertFalse(ApolloEntityEffects.isFlipped(42, null))
        assertTrue(ApolloEntityEffects.isFlipped(1, player))
        ApolloFeatures.reset()
    }
}
