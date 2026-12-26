package org.polyfrost.polyplus.test

import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.apollo.ApolloBeams
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimits
import org.polyfrost.polyplus.client.apollo.ApolloHud
import org.polyfrost.polyplus.client.apollo.ApolloNametags
import org.polyfrost.polyplus.client.apollo.ApolloPings
import org.polyfrost.polyplus.client.apollo.ApolloServerRules
import org.polyfrost.polyplus.client.apollo.ApolloStaffMods
import org.polyfrost.polyplus.client.apollo.ApolloWorld
import org.polyfrost.polyplus.server.ServerWaypoint
import org.polyfrost.polyplus.server.ServerWaypointState
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Beam
import org.polyfrost.polyplus.server.apollo.HeightLimit
import org.polyfrost.polyplus.server.apollo.ModuleOptions
import org.polyfrost.polyplus.server.apollo.Nametag
import org.polyfrost.polyplus.server.apollo.PingMarker
import org.polyfrost.polyplus.server.apollo.StaffMod
import org.polyfrost.polyplus.server.apollo.Stopwatch
import java.util.UUID

class ApolloSwitchTest {
    companion object {
        init {
            ApolloBeams.initialize()
            ApolloHeightLimits.initialize()
            ApolloHud.initialize()
            ApolloNametags.initialize()
            ApolloPings.initialize()
            ApolloServerRules.initialize()
            ApolloStaffMods.initialize()
        }
    }

    private val renamed = UUID(0, 1)
    private val hidden = UUID(0, 2)

    @BeforeEach
    @AfterEach
    fun reset() {
        PolyPlusConfig.apolloEnabled = true
        ApolloWorld.current = ""
        ApolloFeatures.reset()
    }

    @Test
    fun `off hides the extras and on brings them back`() {
        ApolloWorld.current = "world"
        ApolloFeatures.handle(HeightLimit.Override("world", 100, ""))
        ApolloFeatures.handle(PingMarker.SetTypes(listOf(PingMarker.Type("danger", null)), true))
        ApolloFeatures.handle(Nametag.Override(renamed, listOf("\"Boss\""), Nametag.Visibility.DEFAULT))
        ApolloFeatures.handle(Stopwatch.AddStopwatch("run", "run", false, false, false, null, null, null))
        PolyPlusConfig.apolloEnabled = false
        ApolloFeatures.handle(Beam.Display("while off", "world", 1, 2, 3, null))

        assertTrue(ApolloBeams.shown().isEmpty())
        assertNull(ApolloHeightLimits.shown(99.0))
        assertFalse(ApolloPings.available())
        assertNull(ApolloNametags.override(renamed))
        assertTrue(ApolloHud.clocks().isEmpty())

        PolyPlusConfig.apolloEnabled = true
        assertEquals(1, ApolloBeams.shown().size)
        assertNotNull(ApolloHeightLimits.shown(99.0))
        assertTrue(ApolloPings.available())
        assertNotNull(ApolloNametags.override(renamed))
        assertEquals(1, ApolloHud.clocks().size)
    }

    @Test
    fun `off keeps the server's rules`() {
        ApolloFeatures.handle(ModuleOptions("server_rule", true, mapOf("competitive-game" to JsonPrimitive(true))))
        ApolloFeatures.handle(Nametag.Override(hidden, emptyList(), Nametag.Visibility.HIDDEN))
        PolyPlusConfig.apolloEnabled = false

        assertTrue(ApolloServerRules.competitiveGame)
        assertTrue(ApolloNametags.isHidden(hidden))
    }

    @Test
    fun `off stops staff mods and on brings back the ones that were on`() {
        ApolloFeatures.handle(StaffMod.Enable(setOf(StaffMod.Mod.XRAY, StaffMod.Mod.BHOP), true))
        assertEquals(false, ApolloStaffMods.toggle(StaffMod.Mod.BHOP))
        PolyPlusConfig.apolloEnabled = false

        assertFalse(ApolloStaffMods.isEnabled(StaffMod.Mod.XRAY))
        assertNull(ApolloStaffMods.toggle(StaffMod.Mod.XRAY))

        PolyPlusConfig.apolloEnabled = true
        assertTrue(ApolloStaffMods.isEnabled(StaffMod.Mod.XRAY))
        assertFalse(ApolloStaffMods.isEnabled(StaffMod.Mod.BHOP))
    }

    @Test
    fun `waypoints leave the sink while off and changes made meanwhile show once on`() {
        val shown = LinkedHashSet<String>()
        val sink = object : ServerWaypointState.Sink {
            override fun display(waypoint: ServerWaypoint) {
                shown += waypoint.name
            }
            override fun remove(name: String) {
                shown -= name
            }
            override fun setHidden(name: String, hidden: Boolean) = Unit
            override fun clear() = shown.clear()
        }
        val state = ServerWaypointState { sink }
        state.setWorld("world")
        state.display(waypoint("spawn"))
        state.display(waypoint("shop"))

        state.setShown(false)
        assertTrue(shown.isEmpty())
        state.display(waypoint("arena"))
        state.remove("shop")
        assertTrue(shown.isEmpty())

        state.setShown(true)
        assertEquals(setOf("spawn", "arena"), shown)
    }

    private fun waypoint(name: String) =
        ServerWaypoint(name, "world", 0, 0, 0, -1, false, false, false, false, null, true, null, null, null, false)
}
