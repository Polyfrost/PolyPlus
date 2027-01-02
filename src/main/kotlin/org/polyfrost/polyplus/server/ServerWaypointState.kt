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
    private var shown = true

    @Synchronized
    fun display(waypoint: ServerWaypoint): Boolean {
        if (waypoint.name !in waypoints && waypoints.size >= MAX_WAYPOINTS) return false
        waypoints[waypoint.name] = waypoint
        val target = target() ?: return true
        if (visible(waypoint)) target.display(waypoint) else target.remove(waypoint.name)
        return true
    }

    @Synchronized
    fun remove(name: String) {
        if (waypoints.remove(name) != null) target()?.remove(name)
    }

    @Synchronized
    fun setHidden(name: String, hidden: Boolean) {
        val waypoint = waypoints[name] ?: return
        val updated = waypoint.copy(hidden = hidden)
        waypoints[name] = updated
        if (visible(updated)) target()?.setHidden(name, hidden)
    }

    @Synchronized
    fun setWorld(world: String) {
        if (world == this.world) return
        this.world = world
        refill()
    }

    /** Takes the waypoints out of the sink or puts them back; the server's messages are still tracked in between. */
    @Synchronized
    fun setShown(shown: Boolean) {
        if (shown == this.shown) return
        this.shown = shown
        if (shown) refill() else if (waypoints.isNotEmpty()) sink()?.clear()
    }

    private fun refill() {
        val target = target() ?: return
        target.clear()
        waypoints.values.filter(::visible).forEach(target::display)
    }

    private fun target(): Sink? = if (shown) sink() else null

    /** The server's "reset waypoints": every waypoint goes, but the player is still in the same world. */
    @Synchronized
    fun clear() {
        val hadAny = waypoints.isNotEmpty()
        waypoints.clear()
        if (hadAny) target()?.clear()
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
