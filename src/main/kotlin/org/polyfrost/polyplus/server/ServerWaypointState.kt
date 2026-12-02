package org.polyfrost.polyplus.server

/**
 * Every waypoint the server sent this session, keyed by name as Apollo does. Only the ones in the player's current
 * server world reach the [Sink]; a world change swaps them.
 */
class ServerWaypointState(private val sink: () -> Sink?) {
    interface Sink {
        fun display(waypoint: ServerWaypoint)
        fun remove(name: String)
        fun setHidden(name: String, hidden: Boolean)
        fun clear()
    }

    private val waypoints = LinkedHashMap<String, ServerWaypoint>()
    private var world = ""

    @Synchronized
    fun display(waypoint: ServerWaypoint): Boolean {
        if (waypoint.name !in waypoints && waypoints.size >= MAX_WAYPOINTS) return false
        waypoints[waypoint.name] = waypoint
        val target = sink() ?: return true
        if (visible(waypoint)) target.display(waypoint) else target.remove(waypoint.name)
        return true
    }

    @Synchronized
    fun remove(name: String) {
        if (waypoints.remove(name) != null) sink()?.remove(name)
    }

    @Synchronized
    fun setHidden(name: String, hidden: Boolean) {
        val waypoint = waypoints[name] ?: return
        val updated = waypoint.copy(hidden = hidden)
        waypoints[name] = updated
        if (visible(updated)) sink()?.setHidden(name, hidden)
    }

    @Synchronized
    fun setWorld(world: String) {
        if (world == this.world) return
        this.world = world
        val target = sink() ?: return
        target.clear()
        waypoints.values.filter(::visible).forEach(target::display)
    }

    /** The server's "reset waypoints": every waypoint goes, but the player is still in the same world. */
    @Synchronized
    fun clear() {
        val hadAny = waypoints.isNotEmpty()
        waypoints.clear()
        if (hadAny) sink()?.clear()
    }

    /** The session ended: forget the waypoints and the world. */
    @Synchronized
    fun reset() {
        clear()
        world = ""
    }

    @Synchronized
    fun all(): List<ServerWaypoint> = waypoints.values.toList()

    @Synchronized
    fun inCurrentWorld(): List<ServerWaypoint> = waypoints.values.filter(::visible)

    private fun visible(waypoint: ServerWaypoint) = waypoint.world.isEmpty() || waypoint.world == world

    companion object {
        const val MAX_WAYPOINTS = 256
    }
}
