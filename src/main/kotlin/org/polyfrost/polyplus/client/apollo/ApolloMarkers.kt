package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Marker
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt
import kotlin.math.floor

/**
 * Markers an Apollo server placed (its marker module): kept until removed, reset or
 * their time runs out. [ApolloMarkerRenderer] draws them in the world; the player can middle-click one away when the server allows it.
 */
object ApolloMarkers {
    private const val MAX_MARKERS = 256

    class Placed(val marker: Marker.Display, val expiresAt: Long)

    private val markers = ConcurrentHashMap<String, Placed>()

    /** How long a marker stays when the server leaves it to the client: Lunar's Markers mod default. */
    private const val DEFAULT_DURATION_MS = 20_000L

    /** Where chat notices go; the renderer side sets it, so this stays free of Minecraft's chat classes. */
    @Volatile
    var chat: (String) -> Unit = {}

    @Volatile
    var popup: (String, String) -> Unit = { _, _ -> }

    fun initialize() {
        ApolloFeatures.on<Marker.Display> { display(it, System.currentTimeMillis()) }
        ApolloFeatures.on<Marker.Remove> { markers.remove(it.id) }
        // the marker module's reset leaves Apollo pings, which share this list, to the ping module
        ApolloFeatures.on<Marker.Reset> { removeWhere { !it.startsWith(ApolloPings.PREFIX) } }
        ApolloFeatures.onReset { markers.clear() }
    }

    internal fun display(marker: Marker.Display, now: Long) {
        if (shown(now).size >= MAX_MARKERS && !markers.containsKey(marker.id)) return
        val expiresAt = now + (marker.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS)
        val fresh = markers.put(marker.id, Placed(marker, expiresAt)) == null
        if (!fresh) return
        if (marker.notify) runCatching { popup(title(marker), description(marker)) }
        if (marker.chatNotify) runCatching { chat("${title(marker)}: ${description(marker)}") }
    }

    /** Places or replaces [marker] without any notice: for Apollo pings, which the server shows as they come. */
    internal fun place(marker: Marker.Display, now: Long) {
        if (shown(now).size >= MAX_MARKERS && !markers.containsKey(marker.id)) return
        markers[marker.id] = Placed(marker, now + (marker.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS))
    }

    fun remove(id: String) = markers.remove(id)

    fun removeWhere(test: (String) -> Boolean) = markers.keys.removeIf(test)

    /** The markers still standing at [now]; expired ones are dropped. */
    fun shown(now: Long = System.currentTimeMillis()): Collection<Placed> {
        if (markers.isEmpty()) return emptyList()
        markers.values.removeIf { it.expiresAt <= now }
        return markers.values
    }

    /** The player middle-clicked a marker: gone, if the server lets players remove it. */
    fun removeByPlayer(id: String): Boolean {
        if (!isRemovable(id)) return false
        return markers.remove(id) != null
    }

    fun isRemovable(id: String): Boolean = markers[id]?.marker?.middleClickRemove == true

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
     * and description on hover, coordinates never, the description as the target's icon. Compact markers lay these
     * out in one row ([compact]) with the owner as a head, the description as an icon and no owner suffix. An owner
     * shown as a head ([ownerAsHead]) has no line here.
     */
    fun labelLines(marker: Marker.Display, hovered: Boolean, distance: Double): List<String> {
        val style = marker.style
        val lines = ArrayList<String>(4)
        if (showsOwner(marker, hovered) && !ownerAsHead(marker)) {
            val suffix = if (compact(marker)) "" else style?.ownerSuffix ?: DEFAULT_OWNER_SUFFIX
            marker.ownerName.ifBlank { null }?.let { lines += it + suffix }
        }
        if (!descriptionAsIcon(marker) && showsDescription(marker, hovered)) {
            targetName(marker.target)?.let { lines += it }
        }
        if (shows(style?.showCoordinates, Marker.Show.NEVER, hovered)) lines += blockCoordinates(marker)
        if (shows(style?.showDistance, Marker.Show.HOVER, hovered)) lines += "${distance.roundToInt()}m"
        return lines
    }

    /** Apollo's compact layout: everything in a single row. */
    fun compact(marker: Marker.Display): Boolean = marker.style?.compact == true

    /** Whether the owner shows under the marker right now (Apollo's default: always). */
    fun showsOwner(marker: Marker.Display, hovered: Boolean): Boolean = shows(marker.style?.showOwner, Marker.Show.ALWAYS, hovered)

    fun showsDescription(marker: Marker.Display, hovered: Boolean): Boolean =
        shows(marker.style?.showDescription, Marker.Show.HOVER, hovered)

    /**
     * Whether the owner shows as their head rather than their name: when the server asked for that (compact markers
     * always do) and said who it is.
     */
    fun ownerAsHead(marker: Marker.Display): Boolean = (compact(marker) || marker.style?.ownerHead == true) && marker.ownerId != null

    private fun shows(show: Marker.Show?, default: Marker.Show, hovered: Boolean): Boolean =
        when (if (show == null || show == Marker.Show.DEFAULT) default else show) {
            Marker.Show.ALWAYS -> true
            Marker.Show.HOVER -> hovered
            else -> false
        }

    private const val DEFAULT_OWNER_SUFFIX = "'s Marker"

    /** Whether the description shows as the target's icon (Apollo's default) rather than as text. */
    fun descriptionAsIcon(marker: Marker.Display): Boolean = compact(marker) || marker.style?.descriptionIcon ?: true

    /** The marked block's coordinates, as Minecraft shows them. */
    private fun blockCoordinates(marker: Marker.Display): String =
        marker.location.let { "${floor(it.x).toInt()}, ${floor(it.y).toInt()}, ${floor(it.z).toInt()}" }

    /**
     * The pin's half-size in text pixels: the server's scale (0 means 1, else Apollo's 0.5 to 2), bigger while hovered
     * when it animates (the Markers mod's default).
     */
    fun pinSize(marker: Marker.Display, hovered: Boolean): Int {
        val scale = marker.style?.scale?.takeIf { it > 0f }?.coerceIn(0.5f, 2f) ?: 1f
        val base = if (compact(marker)) 4f else 6f
        val grow = if (hovered && marker.style?.animateOnHover != false) 1.3f else 1f
        return (base * scale * grow).roundToInt().coerceAtLeast(2)
    }

    /**
     * The marker's colour: the server's, else the Markers mod's default for its kind. A server colour without alpha is
     * plain RGB, so it's opaque.
     */
    fun argb(marker: Marker.Display): Int {
        val color = marker.color ?: return when (marker.kind) {
            Marker.Kind.NORMAL -> 0xBEAEE1FC.toInt()
            Marker.Kind.DANGER -> 0xBEFF4200.toInt()
            Marker.Kind.INFO -> 0xFF349EEB.toInt()
            Marker.Kind.INTEREST -> 0xFFFFAA00.toInt()
        }
        return if (color ushr 24 == 0) color or 0xFF000000.toInt() else color
    }
}
