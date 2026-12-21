package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.Duration
import com.google.protobuf.Message
import com.google.protobuf.util.JsonFormat
import com.lunarclient.apollo.common.v1.Color
import com.lunarclient.apollo.common.v1.Icon
import com.lunarclient.apollo.common.v1.ItemStackIcon
import com.lunarclient.apollo.common.v1.Location
import com.lunarclient.apollo.common.v1.SimpleResourceLocationIcon
import com.lunarclient.apollo.common.v1.SimpleResourceLocationSound
import com.lunarclient.apollo.common.v1.Sound
import com.lunarclient.apollo.common.v1.Uuid
import com.lunarclient.apollo.pingmarker.v1.DisplayPlayerPingMessage
import com.lunarclient.apollo.pingmarker.v1.RemovePingMarkerTypeMessage
import com.lunarclient.apollo.pingmarker.v1.RemovePlayerPingMessage
import com.lunarclient.apollo.pingmarker.v1.RequestPlayerPingMessage
import com.lunarclient.apollo.pingmarker.v1.ResetPingMarkerTypesMessage
import com.lunarclient.apollo.pingmarker.v1.ResetPlayerPingMessage
import com.lunarclient.apollo.pingmarker.v1.SetPingMarkerTypeMessage
import com.lunarclient.apollo.pingmarker.v1.SetPingMarkerTypesMessage
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloMarkers
import org.polyfrost.polyplus.client.apollo.ApolloPings
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.ApolloLocation
import org.polyfrost.polyplus.server.apollo.ApolloMessage
import org.polyfrost.polyplus.server.apollo.ApolloPingRequest
import org.polyfrost.polyplus.server.apollo.Marker
import org.polyfrost.polyplus.server.apollo.PingMarker
import java.util.UUID

/** Apollo's ping marker module: one test per message, plus the ping request the client sends and how pings show. */
class ApolloPingMarkerTest {
    companion object {
        init {
            ApolloMarkers.initialize()
            ApolloPings.initialize()
        }
    }

    private val support = ApolloTestSupport(
        emptyList(),
        SetPingMarkerTypeMessage.getDefaultInstance(), SetPingMarkerTypesMessage.getDefaultInstance(),
        RemovePingMarkerTypeMessage.getDefaultInstance(), ResetPingMarkerTypesMessage.getDefaultInstance(),
        DisplayPlayerPingMessage.getDefaultInstance(), RemovePlayerPingMessage.getDefaultInstance(), ResetPlayerPingMessage.getDefaultInstance(),
    )

    private val pingId = UUID.fromString("7d1b2c3a-4e5f-4a6b-8c7d-9e0f1a2b3c4d")
    private fun uuid(uuid: UUID) = Uuid.newBuilder().setHigh64(uuid.mostSignificantBits).setLow64(uuid.leastSignificantBits).build()
    private fun check(expected: ApolloMessage, message: Message) = support.assertCommands(listOf(ServerCommand.Apollo(expected)), message)

    private val swordIcon = Icon.newBuilder().setItemStack(ItemStackIcon.newBuilder().setItemName("minecraft:iron_sword")).build()
    private val sword = ApolloIcon.Item("minecraft:iron_sword", 0, 0)

    @AfterEach
    fun clear() {
        ApolloMarkers.clear()
        ApolloPings.clear()
        ApolloMarkers.viewer = { null }
    }

    @Test
    fun `set one ping type`() {
        check(
            PingMarker.SetTypes(listOf(PingMarker.Type("enemy", sword)), replace = false),
            SetPingMarkerTypeMessage.newBuilder().setId("enemy").setIcon(swordIcon).build(),
        )
    }

    @Test
    fun `set every ping type`() {
        val message = SetPingMarkerTypesMessage.newBuilder()
            .addTypes(SetPingMarkerTypeMessage.newBuilder().setId("go"))
            .addTypes(SetPingMarkerTypeMessage.newBuilder().setId("danger").setIcon(Icon.newBuilder().setSimpleResourceLocation(SimpleResourceLocationIcon.newBuilder().setResourceLocation("pings:danger").setSize(12))))
            .build()
        check(
            PingMarker.SetTypes(listOf(PingMarker.Type("go", null), PingMarker.Type("danger", ApolloIcon.Resource("pings:danger", 12f, 12f))), replace = true),
            message,
        )
    }

    @Test
    fun `remove and reset ping types`() {
        check(PingMarker.RemoveType("go"), RemovePingMarkerTypeMessage.newBuilder().setId("go").build())
        check(PingMarker.ResetTypes, ResetPingMarkerTypesMessage.getDefaultInstance())
    }

    @Test
    fun `display player ping`() {
        val message = DisplayPlayerPingMessage.newBuilder().setId(uuid(pingId)).setType("enemy")
            .setLocation(Location.newBuilder().setWorld("world").setX(4.5).setY(70.0).setZ(-8.25))
            .setColor(Color.newBuilder().setColor(0xFFFF3030.toInt())).setIcon(swordIcon)
            .setSound(Sound.newBuilder().setSimpleResourceLocation(SimpleResourceLocationSound.newBuilder().setResourceLocation("minecraft:block.note_block.bell")))
            .setDuration(Duration.newBuilder().setSeconds(5)).setFocus(true).build()
        check(
            PingMarker.Display(pingId, "enemy", ApolloLocation("world", 4.5, 70.0, -8.25), 0xFFFF3030.toInt(), sword, "minecraft:block.note_block.bell", 5000, true),
            message,
        )
        // only an id and a place: the client's colour, icon and duration, no sound
        val plain = DisplayPlayerPingMessage.newBuilder().setId(uuid(pingId)).setLocation(Location.newBuilder().setWorld("world")).build()
        check(PingMarker.Display(pingId, "", ApolloLocation("world", 0.0, 0.0, 0.0), null, null, null, 0, false), plain)
    }

    @Test
    fun `remove and reset player pings`() {
        check(PingMarker.Remove(pingId), RemovePlayerPingMessage.newBuilder().setId(uuid(pingId)).build())
        check(PingMarker.Reset, ResetPlayerPingMessage.getDefaultInstance())
    }

    @Test
    fun `ping request parses with the generated classes`() {
        val source = ApolloLocation("world", 1.5, 65.62, -2.0)
        val target = ApolloLocation("world", 10.5, 64.0, 7.25)
        val id = UUID(-1L, Long.MIN_VALUE)
        val expected = RequestPlayerPingMessage.newBuilder().setId(uuid(id)).setType("danger")
            .setSourceLocation(Location.newBuilder().setWorld("world").setX(1.5).setY(65.62).setZ(-2.0))
            .setTargetLocation(Location.newBuilder().setWorld("world").setX(10.5).setY(64.0).setZ(7.25)).build()
        assertEquals(expected, Any.parseFrom(ApolloPingRequest.encode(id, "danger", source, target, false)).unpack(RequestPlayerPingMessage::class.java))
        val any = Any.newBuilder()
        val registry = JsonFormat.TypeRegistry.newBuilder().add(RequestPlayerPingMessage.getDescriptor()).build()
        JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloPingRequest.encode(id, "danger", source, target, true).toString(Charsets.UTF_8), any)
        assertEquals(expected, any.build().unpack(RequestPlayerPingMessage::class.java))
    }

    @Test
    fun `a PolyPlus ping asks for the server's kind of the same name, else its first`() {
        assertEquals("Danger", ApolloPingRequest.typeFor("danger", listOf("go", "Danger")))
        assertEquals("go", ApolloPingRequest.typeFor("loot", listOf("go", "Danger")))
        assertNull(ApolloPingRequest.typeFor("go", emptyList()))
    }

    @Test
    fun `ping types follow the server`() {
        assertFalse(ApolloPings.available())
        ApolloPings.set(PingMarker.SetTypes(listOf(PingMarker.Type("go", null), PingMarker.Type("enemy", sword)), replace = true))
        ApolloPings.set(PingMarker.SetTypes(listOf(PingMarker.Type("loot", null)), replace = false))
        assertEquals(listOf("go", "enemy", "loot"), ApolloPings.typeIds())
        ApolloPings.set(PingMarker.SetTypes(listOf(PingMarker.Type("danger", null)), replace = true))
        assertEquals(listOf("danger"), ApolloPings.typeIds())
        // a hostile server can't grow the list without bound
        ApolloPings.set(PingMarker.SetTypes((0 until 500).map { PingMarker.Type("t$it", null) }, replace = false))
        assertEquals(64, ApolloPings.typeIds().size)
        assertTrue(ApolloPings.available())
    }

    @Test
    fun `pings show as markers that go away on their own`() {
        ApolloPings.set(PingMarker.SetTypes(listOf(PingMarker.Type("enemy", sword)), replace = true))
        val ping = PingMarker.Display(pingId, "enemy", ApolloLocation("world", 4.5, 70.0, -8.25), null, null, null, 0, focus = false)
        ApolloPings.display(ping, now = 1_000)
        val marker = ApolloMarkers.shown(now = 1_000).single().marker
        // the kind's icon stands in when the ping has none; nothing about an owner, the distance always
        assertEquals(Marker.Target.Item(sword), marker.target)
        assertEquals(listOf("12m"), ApolloMarkers.labelLines(marker, hovered = false, distance = 12.4))
        assertFalse(marker.middleClickRemove)
        assertEquals(1, ApolloMarkers.shown(now = 1_000 + ApolloPings.DEFAULT_DURATION_MS - 1).size)
        assertTrue(ApolloMarkers.shown(now = 1_000 + ApolloPings.DEFAULT_DURATION_MS).isEmpty())
        // an icon that isn't an item leaves the kind's first letter, even when the kind is named like an item
        ApolloPings.set(PingMarker.SetTypes(listOf(PingMarker.Type("compass", ApolloIcon.Resource("lunar:textures/compass.png", 16f, 16f))), replace = true))
        assertEquals(Marker.Target.Entity("compass"), ApolloPings.asMarker(ping.copy(type = "compass")).target)
        // a focused ping is drawn bigger
        val focused = ApolloPings.asMarker(ping.copy(focus = true))
        assertTrue(ApolloMarkers.size(focused, 0f, 0.0) > ApolloMarkers.size(marker, 0f, 0.0))
    }

    @Test
    fun `the marker module's reset leaves pings, and the ping reset leaves markers`() {
        ApolloMarkers.viewer = { ApolloMarkers.Viewer(null, 0.0, 0.0, 0.0) }
        val marker = Marker.Display("m", ApolloLocation("world", 0.0, 0.0, 0.0), null, "", Marker.Kind.NORMAL, null, null, 0, false, false, false, null)
        val ping = PingMarker.Display(pingId, "", ApolloLocation("world", 0.0, 0.0, 0.0), null, null, null, 0, false)
        ApolloFeatures.handle(marker.copy(notify = false))
        ApolloFeatures.handle(ping)
        assertEquals(2, ApolloMarkers.count())
        ApolloFeatures.handle(Marker.Reset)
        assertEquals(listOf(ApolloPings.PREFIX + pingId), ApolloMarkers.shown().map { it.marker.id })
        ApolloFeatures.handle(marker)
        ApolloFeatures.handle(PingMarker.Reset)
        assertEquals(listOf("m"), ApolloMarkers.shown().map { it.marker.id })
        ApolloFeatures.handle(ping)
        ApolloFeatures.handle(PingMarker.Remove(pingId))
        assertEquals(listOf("m"), ApolloMarkers.shown().map { it.marker.id })
        // a session reset forgets the server's kinds
        ApolloFeatures.handle(PingMarker.SetTypes(listOf(PingMarker.Type("go", null)), replace = true))
        assertTrue(ApolloPings.available())
        ApolloFeatures.reset()
        assertFalse(ApolloPings.available())
    }
}
