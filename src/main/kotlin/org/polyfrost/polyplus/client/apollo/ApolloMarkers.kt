package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Marker
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Markers an Apollo server placed (its marker module): kept until removed, reset or
 * their time runs out. [ApolloMarkerRenderer] draws them on the HUD; the player can middle-click one away when the server allows it.
 */
object ApolloMarkers {
    private const val MAX_MARKERS = 256

    class Placed(val marker: Marker.Display, val expiresAt: Long, val placedAt: Long)

    /** The local player, where markers are measured from. */
    class Viewer(val uuid: UUID?, val x: Double, val y: Double, val z: Double)

    private val markers = ConcurrentHashMap<String, Placed>()

    /** How long a marker stays when the server leaves it to the client: Lunar's Markers mod default. */
    private const val DEFAULT_DURATION_MS = 20_000L

    /** Where chat notices go; the renderer side sets it, so this stays free of Minecraft's chat classes. */
    @Volatile
    var chat: (String) -> Unit = {}

    @Volatile
    var popup: (String, String) -> Unit = { _, _ -> }

    /** Plays the new-marker sound at a spot with a pitch. */
    @Volatile
    var sound: (Double, Double, Double, Float) -> Unit = { _, _, _, _ -> }

    /** The local player; null when there is none, so markers are dropped like Lunar does. */
    @Volatile
    var viewer: () -> Viewer? = { null }

    /** Markers placed further than this from the player are dropped on arrival; Lunar ignores the world name. */
    private const val RECEIVE_RANGE = 1024.0

    fun initialize() {
        ApolloFeatures.on<Marker.Display> { display(it, System.currentTimeMillis()) }
        ApolloFeatures.on<Marker.Remove> { markers.remove(it.id) }
        // the marker module's reset leaves Apollo pings, which share this list, to the ping module
        ApolloFeatures.on<Marker.Reset> { removeWhere { id -> !id.startsWith(ApolloPings.PREFIX) } }
        ApolloFeatures.onReset { markers.clear() }
    }

    internal fun display(marker: Marker.Display, now: Long) {
        val viewer = viewer() ?: return
        if (!inRange(marker, viewer)) return
        if (shown(now).size >= MAX_MARKERS && !markers.containsKey(marker.id)) return
        val expiresAt = now + (marker.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS)
        val fresh = markers.put(marker.id, Placed(marker, expiresAt, now)) == null
        if (fresh && PolyPlusConfig.apolloEnabled) announce(marker, viewer)
    }

    /** Lunar measures from the player's block. */
    internal fun inRange(marker: Marker.Display, viewer: Viewer): Boolean {
        val dx = marker.location.x - floor(viewer.x)
        val dy = marker.location.y - floor(viewer.y)
        val dz = marker.location.z - floor(viewer.z)
        return dx * dx + dy * dy + dz * dz <= RECEIVE_RANGE * RECEIVE_RANGE
    }

    private fun announce(marker: Marker.Display, viewer: Viewer) {
        val location = marker.location
        val dx = location.x - viewer.x
        val dy = location.y - viewer.y
        val dz = location.z - viewer.z
        val distance = sqrt(dx * dx + dy * dy + dz * dz)
        // a few blocks from the player toward the marker, so it is heard from its direction
        val toward = if (distance > 0) PI / distance else 0.0
        val pitch = if (marker.kind == Marker.Kind.DANGER) 0.5f else 2f
        val _ = runCatching { sound(viewer.x + dx * toward, viewer.y + dy * toward, viewer.z + dz * toward, pitch) }
        val own = viewer.uuid != null && marker.ownerId == viewer.uuid
        val text = notice(marker, own, distance)
        if (marker.chatNotify) {
            val _ = runCatching { chat(text) }
        }
        if (marker.notify) {
            val _ = runCatching { popup(NOTICE_TITLE, text.replace(FORMATTING, "")) }
        }
    }

    private const val NOTICE_TITLE = "Markers"
    private val FORMATTING = Regex("\u00A7.")

    /** Lunar's chat line for a new marker, with its colours as formatting codes. */
    internal fun notice(marker: Marker.Display, own: Boolean, distance: Double): String {
        val who = if (own) "\u00A7aYou" else "\u00A77${marker.ownerName}"
        val flag = when (marker.kind) {
            Marker.Kind.NORMAL -> ""
            Marker.Kind.DANGER -> "\u00A7c(danger) "
            Marker.Kind.INFO -> "\u00A7b(!) "
            Marker.Kind.INTEREST -> "\u00A76(?) "
        }
        val target = targetName(marker.target) ?: "Unknown"
        val at = marker.location.let { String.format(Locale.ROOT, "%.1f %.1f %.1f", it.x, it.y, it.z) }
        val away = String.format(Locale.ROOT, "%.1f", distance)
        return "$who\u00A77 marked \u00A7a$target $flag\u00A77$away blocks away\u00A78 ($at)"
    }

    /** Places or replaces [marker] without any notice: for Apollo pings, which the server shows as they come. */
    internal fun place(marker: Marker.Display, now: Long) {
        if (shown(now).size >= MAX_MARKERS && !markers.containsKey(marker.id)) return
        markers[marker.id] = Placed(marker, now + (marker.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS), now)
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
     * Whether the owner shows as their head rather than their name: unless the server asked for the name (the Markers
     * mod's default is the head; compact markers always use it), and when it said who it is.
     */
    fun ownerAsHead(marker: Marker.Display): Boolean = (compact(marker) || marker.style?.ownerHead ?: true) && marker.ownerId != null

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
     * How big the marker draws, as a factor of its base size: the server's scale as sent, up to 25% bigger with the
     * hover animation ([hover] 0 to 1), smaller with distance until it vanishes about 341 blocks away at scale 1.
     */
    fun size(marker: Marker.Display, hover: Float, distance: Double): Float =
        (((marker.style?.scale ?: 1f) + 0.05f) * (1f + hover * 0.25f) - distance / 325.0).toFloat()

    /** Whether the marker grows while hovered (the Markers mod's default). */
    fun animates(marker: Marker.Display): Boolean = marker.style?.animateOnHover ?: true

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
