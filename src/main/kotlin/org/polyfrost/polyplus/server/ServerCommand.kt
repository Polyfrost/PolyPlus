package org.polyfrost.polyplus.server

import org.polyfrost.polyplus.server.apollo.ApolloMessage

sealed interface ServerCommand {
    data class SetOptions(val values: Map<String, OptionValue?>) : ServerCommand
    data object ResetOptions : ServerCommand
    data class Notify(val title: String, val description: String, val durationMs: Long, val icon: String?) : ServerCommand
    data object ResetNotifications : ServerCommand

    /** The server world the player is in, which world-bound messages such as waypoints are matched against. */
    data class UpdateWorld(val world: String) : ServerCommand
    data class DisplayWaypoint(val waypoint: ServerWaypoint) : ServerCommand
    data class RemoveWaypoint(val name: String) : ServerCommand
    data class SetWaypointHidden(val name: String, val hidden: Boolean) : ServerCommand
    data object ResetWaypoints : ServerCommand

    /** Any other Apollo module message, handled by that module. */
    data class Apollo(val message: ApolloMessage) : ServerCommand
}

/**
 * A waypoint the server sent. Optional values are null when the player's own settings apply; [world] is empty when
 * the server didn't say which world it belongs to.
 */
data class ServerWaypoint(
    val name: String,
    val world: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val argb: Int,
    val preventRemoval: Boolean,
    val hidden: Boolean,
    val showBeam: Boolean,
    val highlightBlock: Boolean,
    val lineWidth: Float?,
    val showText: Boolean,
    val showDistance: Boolean?,
    val iconScale: Float?,
    val labelScale: Float?,
    val textShadow: Boolean,
)

sealed interface OptionValue {
    data class Bool(val value: Boolean) : OptionValue
    data class IntV(val value: Int) : OptionValue
    data class Num(val value: Double) : OptionValue
    data class Str(val value: String) : OptionValue

    fun asLookupKey(): String = when (this) {
        is Bool -> value.toString()
        is IntV -> value.toString()
        is Num -> if (value == Math.rint(value) && Math.abs(value) < 1e15) value.toLong().toString() else value.toString()
        is Str -> value
    }

    fun asDouble(): Double? = when (this) {
        is IntV -> value.toDouble()
        is Num -> value.takeIf { it.isFinite() }
        else -> null
    }

    fun asArgb(): Int? {
        if (this !is Str) return null
        val hex = value.removePrefix("#").removePrefix("0x")
        if (hex.isEmpty() || hex.length > 8) return null
        val parsed = hex.toLongOrNull(16) ?: return null
        return if (hex.length <= 6) (0xFF000000L or parsed).toInt() else parsed.toInt()
    }
}
