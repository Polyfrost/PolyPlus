package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.ServerWaypoint
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Beam
import java.util.concurrent.ConcurrentHashMap

/**
 * Beacon beams to draw: the ones Apollo's beam module placed, and one per server waypoint that asked for a beam.
 * [ApolloBeamRenderer] draws them like vanilla beacon beams, from the block up.
 */
object ApolloBeams {
    private const val MAX_BEAMS = 256
    private const val DEFAULT_ARGB = -1

    /** A beam at the block [x], [y], [z], in ARGB [argb]. */
    data class Shown(val x: Int, val y: Int, val z: Int, val argb: Int)

    private val beams = ConcurrentHashMap<String, Beam.Display>()

    /** The server waypoints in the player's world; set by the server integration, which owns them. */
    @Volatile
    var waypoints: () -> List<ServerWaypoint> = { emptyList() }

    /** Whether waypoints show at all (a server can switch them off through its mod settings). */
    @Volatile
    var waypointsShown: () -> Boolean = { true }

    @Volatile
    var waypointVisible: (String) -> Boolean = { true }

    @Volatile
    private var goneWaypoints = emptySet<String>()
    private var unseenLastTick = emptySet<String>()

    /** Whether server waypoints get their beams; a server can switch them off with Lunar's `waypoint-beams` setting. */
    @Volatile
    var waypointBeams = true

    fun initialize() {
        ApolloFeatures.on<Beam.Display> {
            if (beams.size >= MAX_BEAMS && !beams.containsKey(it.id)) return@on
            beams[it.id] = it
        }
        ApolloFeatures.on<Beam.Remove> { beams.remove(it.id) }
        ApolloFeatures.on<Beam.Reset> { beams.clear() }
        ApolloFeatures.onReset {
            beams.clear()
            waypointBeams = true
        }
    }

    fun tick() {
        val current = runCatching { waypoints() }.getOrDefault(emptyList())
        if (current.isEmpty() && unseenLastTick.isEmpty() && goneWaypoints.isEmpty()) return
        val unseen = current.mapNotNullTo(HashSet()) { waypoint -> waypoint.name.takeUnless(waypointVisible) }
        goneWaypoints = unseen intersect unseenLastTick
        unseenLastTick = unseen
    }

    /** Every beam to draw in the player's world right now. */
    fun shown(): List<Shown> {
        // read on the render thread; a waypoint update landing at the same moment costs this frame's waypoint beams, not the game
        val waypoints = runCatching { waypoints() }.getOrDefault(emptyList())
        return merge(beams.values, waypoints, waypointBeams && runCatching { waypointsShown() }.getOrDefault(true))
    }

    internal fun merge(module: Collection<Beam.Display>, waypoints: List<ServerWaypoint>, waypointsShown: Boolean): List<Shown> {
        val result = ArrayList<Shown>()
        // Lunar Client draws module beams whatever world they name
        for (beam in module) {
            result += Shown(beam.x, beam.y, beam.z, (beam.color ?: DEFAULT_ARGB) or 0xFF000000.toInt())
        }
        if (waypointsShown) {
            for (waypoint in waypoints) {
                if (!waypoint.showBeam || waypoint.hidden || waypoint.name in goneWaypoints) continue
                result += Shown(waypoint.x, waypoint.y, waypoint.z, waypoint.argb or 0xFF000000.toInt())
            }
        }
        return if (result.size > MAX_BEAMS) result.subList(0, MAX_BEAMS) else result
    }

    fun count() = beams.size
}
