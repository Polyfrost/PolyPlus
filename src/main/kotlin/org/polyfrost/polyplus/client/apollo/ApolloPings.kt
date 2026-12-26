package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.ApolloLocation
import org.polyfrost.polyplus.server.apollo.ApolloPingRequest
import org.polyfrost.polyplus.server.apollo.Marker
import org.polyfrost.polyplus.server.apollo.PingMarker
import java.util.UUID

/**
 * Apollo's ping marker module. Once the server names the kinds of ping it takes, PolyPlus's ping key asks the server
 * for a ping ([request]) instead of sending a party ping, and the pings the server shows are drawn by
 * [ApolloMarkerRenderer] like markers: the kind's icon, the distance, bigger when the server wants them noticed.
 */
object ApolloPings {
    /** Pings live among [ApolloMarkers] under this id prefix, apart from the marker module's own markers. */
    const val PREFIX = "apollo-ping:"

    /** How long a ping stays when the server doesn't say: as long as a party ping. */
    const val DEFAULT_DURATION_MS = 8000L
    private const val MAX_TYPES = 64
    private const val FOCUS_SCALE = 1.5f

    private val types = LinkedHashMap<String, PingMarker.Type>()

    @Volatile
    private var json = false

    /** Plays a ping's sound by resource location; the renderer side sets it, so this stays free of Minecraft. */
    @Volatile
    var sound: (String) -> Unit = {}

    fun initialize() {
        ApolloFeatures.on<PingMarker.SetTypes> { set(it) }
        ApolloFeatures.on<PingMarker.RemoveType> { synchronized(types) { types.remove(it.id) } }
        ApolloFeatures.on<PingMarker.ResetTypes> { synchronized(types) { types.clear() } }
        ApolloFeatures.on<PingMarker.Display> { display(it, System.currentTimeMillis()) }
        ApolloFeatures.on<PingMarker.Remove> { ApolloMarkers.remove(PREFIX + it.id) }
        ApolloFeatures.on<PingMarker.Reset> { ApolloMarkers.removeWhere { id -> id.startsWith(PREFIX) } }
        ApolloFeatures.onReset { synchronized(types) { types.clear() } }
    }

    internal fun set(message: PingMarker.SetTypes) {
        json = ApolloBridge.handlingJson
        synchronized(types) {
            if (message.replace) types.clear()
            for (type in message.types) {
                if (types.size >= MAX_TYPES && !types.containsKey(type.id)) continue
                types[type.id] = type
            }
        }
    }

    internal fun display(ping: PingMarker.Display, now: Long) {
        ApolloMarkers.place(asMarker(ping), now)
        if (PolyPlusConfig.apolloEnabled) ping.sound?.let { val _ = runCatching { sound(it) } }
    }

    /** The kinds the server takes, in the order it sent them. */
    fun typeIds(): List<String> = synchronized(types) { types.keys.toList() }

    /** Whether the server takes pings, so the ping key goes to it. */
    fun available(): Boolean = PolyPlusConfig.apolloEnabled && synchronized(types) { types.isNotEmpty() }

    /**
     * Asks the server to ping [target] from [source] with the kind matching PolyPlus's [kind]; false when the server
     * named no kinds or the request couldn't be sent.
     */
    fun request(kind: String, source: ApolloLocation, target: ApolloLocation): Boolean {
        val type = ApolloPingRequest.typeFor(kind, typeIds()) ?: return false
        return ApolloBridge.reply(json, ApolloPingRequest.encode(UUID.randomUUID(), type, source, target, json))
    }

    /** A ping as a marker: the server's icon (or its kind's) above the pin, the distance always under it. */
    internal fun asMarker(ping: PingMarker.Display): Marker.Display {
        val icon = ping.icon ?: synchronized(types) { types[ping.type]?.icon }
        return Marker.Display(
            id = PREFIX + ping.id,
            location = ping.location,
            ownerId = null,
            ownerName = "",
            kind = Marker.Kind.NORMAL,
            color = ping.color,
            // an icon that isn't an item can't be drawn, so the kind's first letter stands in for it
            target = icon?.let { if (it is ApolloIcon.Item) Marker.Target.Item(it) else Marker.Target.Entity(ping.type) },
            durationMs = ping.durationMs.takeIf { it > 0 } ?: DEFAULT_DURATION_MS,
            notify = false,
            chatNotify = false,
            middleClickRemove = false,
            style = Marker.Style(
                scale = if (ping.focus) FOCUS_SCALE else 1f, animateOnHover = false, compact = false, textShadow = true,
                ownerSuffix = "", ownerHead = null, showOwner = Marker.Show.NEVER, showCoordinates = Marker.Show.NEVER,
                showDistance = Marker.Show.ALWAYS, showDescription = Marker.Show.ALWAYS, descriptionIcon = true,
            ),
        )
    }

    fun clear() = synchronized(types) { types.clear() }
}
