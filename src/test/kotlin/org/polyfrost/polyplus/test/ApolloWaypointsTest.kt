package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.lunarclient.apollo.common.v1.BlockLocation
import com.lunarclient.apollo.common.v1.Color
import com.lunarclient.apollo.player.v1.UpdatePlayerWorldMessage
import com.lunarclient.apollo.waypoint.v1.DisplayWaypointMessage
import com.lunarclient.apollo.waypoint.v1.HideWaypointMessage
import com.lunarclient.apollo.waypoint.v1.RemoveWaypointMessage
import com.lunarclient.apollo.waypoint.v1.ResetWaypointsMessage
import com.lunarclient.apollo.waypoint.v1.ShowWaypointMessage
import com.lunarclient.apollo.waypoint.v1.WaypointTextStyle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.ServerWaypoint
import org.polyfrost.polyplus.server.ServerWaypointState
import org.polyfrost.polyplus.server.apollo.ApolloProtocol
import kotlin.random.Random

class ApolloWaypointsTest {
    private val support = ApolloTestSupport(
        emptyList(),
        DisplayWaypointMessage.getDefaultInstance(),
        RemoveWaypointMessage.getDefaultInstance(),
        ShowWaypointMessage.getDefaultInstance(),
        HideWaypointMessage.getDefaultInstance(),
        ResetWaypointsMessage.getDefaultInstance(),
        UpdatePlayerWorldMessage.getDefaultInstance(),
    )

    private val orange = 0xFFFFC800.toInt()

    private fun koth() = DisplayWaypointMessage.newBuilder()
        .setName("KoTH")
        .setLocation(BlockLocation.newBuilder().setWorld("world").setX(500).setY(100).setZ(-500))
        .setColor(Color.newBuilder().setColor(orange))
        .setPreventRemoval(true)
        .setHidden(false)
        .setShowBeam(true)
        .setHighlightBlock(true)

    private fun waypoint(
        name: String = "KoTH",
        world: String = "world",
        preventRemoval: Boolean = true,
        showBeam: Boolean = true,
        highlightBlock: Boolean = true,
        lineWidth: Float? = null,
        showText: Boolean = true,
        showDistance: Boolean? = null,
        iconScale: Float? = null,
        labelScale: Float? = null,
        textShadow: Boolean = false,
    ) = ServerWaypoint(
        name, world, 500, 100, -500, orange, preventRemoval, false, showBeam, highlightBlock, lineWidth, showText,
        showDistance, iconScale, labelScale, textShadow,
    )

    @Test
    fun `display waypoint`() {
        support.assertCommands(listOf(ServerCommand.DisplayWaypoint(waypoint())), koth().build())
    }

    @Test
    fun `display waypoint with line width and text style`() {
        val message = koth()
            .setHighlightBlockLineWidth(4.5f)
            .setStyle(
                WaypointTextStyle.newBuilder()
                    .setShowText(true).setShowIcons(true).setTextIconScale(0.7f).setLabelScale(0.5f)
                    .setBoxPadding(4f).setBoxBorders(true).setTextShadow(true).setShowDistance(false),
            )
            .build()
        val expected = waypoint(lineWidth = 4.5f, showDistance = false, iconScale = 0.7f, labelScale = 0.5f, textShadow = true)
        support.assertCommands(listOf(ServerCommand.DisplayWaypoint(expected)), message)
    }

    @Test
    fun `style left at Apollo defaults defers to the player`() {
        val defaults = WaypointTextStyle.newBuilder()
            .setShowText(true).setTextIconScale(1.5f).setLabelScale(1f).setBoxPadding(4f).setBoxBorders(true).setShowDistance(true)
        support.assertCommands(listOf(ServerCommand.DisplayWaypoint(waypoint())), koth().setStyle(defaults).build())

        val noText = koth().setStyle(defaults.clone().setShowText(false)).build()
        support.assertCommands(listOf(ServerCommand.DisplayWaypoint(waypoint(showText = false))), noText)
    }

    @Test
    fun `display waypoint without beam or highlight`() {
        val message = koth().setShowBeam(false).setHighlightBlock(false).setPreventRemoval(false).build()
        support.assertCommands(listOf(ServerCommand.DisplayWaypoint(waypoint(preventRemoval = false, showBeam = false, highlightBlock = false))), message)
    }

    @Test
    fun `remove show hide and reset waypoints`() {
        support.assertCommands(listOf(ServerCommand.RemoveWaypoint("KoTH")), RemoveWaypointMessage.newBuilder().setName("KoTH").build())
        support.assertCommands(listOf(ServerCommand.SetWaypointHidden("KoTH", false)), ShowWaypointMessage.newBuilder().setName("KoTH").build())
        support.assertCommands(listOf(ServerCommand.SetWaypointHidden("KoTH", true)), HideWaypointMessage.newBuilder().setName("KoTH").build())
        support.assertCommands(listOf(ServerCommand.ResetWaypoints), ResetWaypointsMessage.getDefaultInstance())
    }

    @Test
    fun `update player world`() {
        support.assertCommands(listOf(ServerCommand.UpdateWorld("world_nether")), UpdatePlayerWorldMessage.newBuilder().setWorld("world_nether").build())
    }

    @Test
    fun `apollo example json payloads`() {
        val display = """{"@type":"type.googleapis.com/lunarclient.apollo.waypoint.v1.DisplayWaypointMessage","name":"KoTH",""" +
            """"location":{"world":"world","x":500,"y":100,"z":-500},"color":{"color":$orange},"prevent_removal":true,"hidden":false}"""
        assertEquals(
            listOf(ServerCommand.DisplayWaypoint(waypoint(showBeam = false, highlightBlock = false))),
            ApolloProtocol.decodeJson(display.toByteArray(), emptyList()).commands,
        )
        val hide = """{"@type":"type.googleapis.com/lunarclient.apollo.waypoint.v1.HideWaypointMessage","name":"KoTH"}"""
        assertEquals(listOf(ServerCommand.SetWaypointHidden("KoTH", true)), ApolloProtocol.decodeJson(hide.toByteArray(), emptyList()).commands)
    }

    @Test
    fun `waypoints without a name or with bad values are dropped`() {
        for (message in listOf(koth().setName("").build(), RemoveWaypointMessage.getDefaultInstance())) {
            assertThrows<IllegalArgumentException> { ApolloProtocol.decode(Any.pack(message).toByteArray(), emptyList()) }
        }
        val longName = koth().setName("x".repeat(300)).build()
        assertThrows<IllegalArgumentException> { ApolloProtocol.decode(Any.pack(longName).toByteArray(), emptyList()) }
        val badJson = """{"@type":"type.googleapis.com/lunarclient.apollo.waypoint.v1.DisplayWaypointMessage","name":"A","location":{"x":"far"}}"""
        assertThrows<IllegalArgumentException> { ApolloProtocol.decodeJson(badJson.toByteArray(), emptyList()) }

        val valid = Any.pack(koth().setStyle(WaypointTextStyle.newBuilder().setShowText(true)).build()).toByteArray()
        val random = Random(7)
        repeat(10_000) {
            val bytes = valid.copyOf()
            repeat(1 + random.nextInt(4)) { bytes[random.nextInt(bytes.size)] = random.nextInt(256).toByte() }
            try {
                ApolloProtocol.decode(bytes, emptyList())
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun `only waypoints in the current world reach wWaypoints`() {
        val sink = RecordingSink()
        val state = ServerWaypointState { sink }
        state.setWorld("world")
        state.display(waypoint(name = "here"))
        state.display(waypoint(name = "nether", world = "world_nether"))
        state.display(waypoint(name = "anywhere", world = ""))
        assertEquals(listOf("clear", "display here", "remove nether", "display anywhere"), sink.calls)

        sink.calls.clear()
        state.setWorld("world_nether")
        assertEquals(listOf("clear", "display nether", "display anywhere"), sink.calls)

        sink.calls.clear()
        state.setHidden("here", true)
        state.setHidden("nether", true)
        state.remove("missing")
        state.remove("anywhere")
        assertEquals(listOf("hide nether true", "remove anywhere"), sink.calls)
        assertTrue(state.all().first { it.name == "here" }.hidden)

        sink.calls.clear()
        state.reset()
        assertEquals(listOf("clear"), sink.calls)
        assertTrue(state.all().isEmpty())
    }

    @Test
    fun `waypoints sent after a reset still show in the current world`() {
        val sink = RecordingSink()
        val state = ServerWaypointState { sink }
        state.setWorld("world")
        state.display(waypoint(name = "before"))
        state.clear()
        sink.calls.clear()
        state.display(waypoint(name = "after"))
        assertEquals(listOf("display after"), sink.calls)

        // a session end forgets the world too, so the next session starts clean
        state.reset()
        sink.calls.clear()
        state.display(waypoint(name = "next session"))
        assertEquals(listOf("remove next session"), sink.calls)
    }

    @Test
    fun `waypoint count is capped`() {
        val state = ServerWaypointState { null }
        repeat(ServerWaypointState.MAX_WAYPOINTS) { assertTrue(state.display(waypoint(name = "w$it"))) }
        assertFalse(state.display(waypoint(name = "one too many")))
        assertTrue(state.display(waypoint(name = "w0", showText = false)))
    }

    private class RecordingSink : ServerWaypointState.Sink {
        val calls = ArrayList<String>()
        override fun display(waypoint: ServerWaypoint) {
            calls += "display ${waypoint.name}"
        }
        override fun remove(name: String) {
            calls += "remove $name"
        }
        override fun setHidden(name: String, hidden: Boolean) {
            calls += "hide $name $hidden"
        }
        override fun clear() {
            calls += "clear"
        }
    }
}
