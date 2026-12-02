package org.polyfrost.polyplus.client.apollo

import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Marker
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.floor

/**
 * Markers an Apollo server placed (its marker module): kept until removed, reset or, when the server gave a duration,
 * until it runs out. [ApolloMarkerRenderer] draws them; the player can middle-click one away when the server allows it.
 */
object ApolloMarkers {
    private const val MAX_MARKERS = 256

    class Placed(val marker: Marker.Display, val expiresAt: Long)

    private val markers = ConcurrentHashMap<String, Placed>()

    /** Where chat notices go; the renderer side sets it, so this stays free of Minecraft's chat classes. */
    @Volatile
    var chat: (String) -> Unit = {}

    fun initialize() {
        ApolloFeatures.on<Marker.Display> { display(it, System.currentTimeMillis()) }
        ApolloFeatures.on<Marker.Remove> { markers.remove(it.id) }
        ApolloFeatures.on<Marker.Reset> { markers.clear() }
        ApolloFeatures.onReset { markers.clear() }
    }

    internal fun display(marker: Marker.Display, now: Long) {
        if (markers.size >= MAX_MARKERS && !markers.containsKey(marker.id)) return
        val expiresAt = if (marker.durationMs > 0) now + marker.durationMs else Long.MAX_VALUE
        val fresh = markers.put(marker.id, Placed(marker, expiresAt)) == null
        if (!fresh) return
        if (marker.notify) runCatching { Notifications.send(title(marker), description(marker)) }
        if (marker.chatNotify) runCatching { chat("${title(marker)}: ${description(marker)}") }
    }

    /** The markers still standing at [now]; expired ones are dropped. */
    fun shown(now: Long = System.currentTimeMillis()): Collection<Placed> {
        if (markers.isEmpty()) return emptyList()
        markers.values.removeIf { it.expiresAt <= now }
        return markers.values
    }

    /** The player middle-clicked a marker: gone, if the server lets players remove it. */
    fun removeByPlayer(id: String): Boolean {
        val placed = markers[id] ?: return false
        if (!placed.marker.middleClickRemove) return false
        return markers.remove(id) != null
    }

    fun count() = markers.size

    fun clear() = markers.clear()

    internal fun title(marker: Marker.Display): String {
        val owner = marker.ownerName.ifBlank { null }
        val kind = when (marker.kind) {
            Marker.Kind.NORMAL -> "Marker"
            Marker.Kind.DANGER -> "Danger"
            Marker.Kind.INFO -> "Info"
            Marker.Kind.INTEREST -> "Point of interest"
        }
        return if (owner == null) kind else "$kind from $owner"
    }

    internal fun description(marker: Marker.Display): String {
        val at = blockCoordinates(marker)
        val what = targetName(marker.target)
        return if (what == null) "At $at" else "$what at $at"
    }

    /** A readable name for what the marker points at, or null when it points at nothing in particular. */
    internal fun targetName(target: Marker.Target?): String? = when (target) {
        null -> null
        is Marker.Target.Player -> target.name.ifBlank { null }
        is Marker.Target.Entity -> pretty(target.type)
        is Marker.Target.Item -> target.icon.name?.let(::pretty)
        is Marker.Target.Block -> target.icon.name?.let(::pretty)
    }

    /** `minecraft:iron_golem` to `Iron Golem`. */
    internal fun pretty(id: String): String? = id.substringAfter(':').ifBlank { null }
        ?.split('_', ' ').orEmpty().filter { it.isNotEmpty() }
        .joinToString(" ") { part -> part.replaceFirstChar { it.uppercaseChar() } }.ifBlank { null }

    /**
     * The text lines under a marker: owner, description, coordinates and distance, each when its condition says so.
     * Unset parts follow Apollo's own defaults: the owner always (with "'s Marker" when no style came), the distance
     * and description on hover, coordinates never, the description as the target's icon. Compact markers show only the
     * distance until hovered.
     */
    fun labelLines(marker: Marker.Display, hovered: Boolean, distance: Double): List<String> {
        val style = marker.style
        fun shows(show: Marker.Show?, default: Marker.Show): Boolean = when (if (show == null || show == Marker.Show.DEFAULT) default else show) {
            Marker.Show.ALWAYS -> true
            Marker.Show.HOVER -> hovered
            else -> false
        }
        val lines = ArrayList<String>(4)
        val compact = style?.compact == true && !hovered
        if (!compact && shows(style?.showOwner, Marker.Show.ALWAYS)) {
            marker.ownerName.ifBlank { null }?.let { lines += it + (style?.ownerSuffix ?: DEFAULT_OWNER_SUFFIX) }
        }
        if (!compact && !descriptionAsIcon(marker) && shows(style?.showDescription, Marker.Show.HOVER)) {
            targetName(marker.target)?.let { lines += it }
        }
        if (!compact && shows(style?.showCoordinates, Marker.Show.NEVER)) {
            lines += blockCoordinates(marker)
        }
        if (shows(style?.showDistance, Marker.Show.HOVER)) lines += "${distance.roundToInt()}m"
        return lines
    }

    private const val DEFAULT_OWNER_SUFFIX = "'s Marker"

    /** Whether the description shows as the target's icon (Apollo's default) rather than as text. */
    fun descriptionAsIcon(marker: Marker.Display): Boolean = marker.style?.descriptionIcon ?: true

    /** The marked block's coordinates, as Minecraft shows them. */
    private fun blockCoordinates(marker: Marker.Display): String =
        marker.location.let { "${floor(it.x).toInt()}, ${floor(it.y).toInt()}, ${floor(it.z).toInt()}" }

    /** The pin's half-size in GUI pixels: the server's scale (0 means 1), bigger while hovered if it asked for that. */
    fun pinSize(marker: Marker.Display, hovered: Boolean): Int {
        val scale = marker.style?.scale?.takeIf { it > 0f }?.coerceIn(0.25f, 4f) ?: 1f
        val base = if (marker.style?.compact == true) 4f else 6f
        val grow = if (hovered && marker.style?.animateOnHover == true) 1.3f else 1f
        return (base * scale * grow).roundToInt().coerceAtLeast(2)
    }

    /** The marker's colour: the server's, else one per kind. */
    fun argb(marker: Marker.Display): Int = (marker.color ?: when (marker.kind) {
        Marker.Kind.NORMAL -> 0x4FA3FF
        Marker.Kind.DANGER -> 0xFF5050
        Marker.Kind.INFO -> 0xFFD23F
        Marker.Kind.INTEREST -> 0x4CE07A
    }) or 0xFF000000.toInt()
}
