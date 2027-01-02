package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonElement
import java.util.UUID

/** A decoded Apollo module message. Text is Minecraft/adventure JSON; colours are ARGB, null when not sent. */
sealed interface ApolloMessage

object Cooldown {
    data class Style(val circleStart: Int?, val circleEnd: Int?, val circleEdge: Int?, val text: Int?)
    data class Display(val name: String, val durationMs: Long, val icon: ApolloIcon?, val style: Style?) : ApolloMessage
    data class Remove(val name: String) : ApolloMessage
    data object Reset : ApolloMessage
}

object Title {
    /** [subtitle] is null when the server left the type unspecified; Lunar Client shows nothing then. */
    data class Display(
        val subtitle: Boolean?,
        val textJson: String,
        val scale: Float,
        val fadeInMs: Long,
        val displayMs: Long,
        val fadeOutMs: Long,
        val interpolationScale: Float,
        val interpolationRate: Float,
    ) : ApolloMessage
    data object Reset : ApolloMessage
}

object Glow {
    data class Override(val player: UUID, val argb: Int?) : ApolloMessage
    data class Reset(val player: UUID) : ApolloMessage
    data object ResetAll : ApolloMessage
}

object Border {
    data class Display(
        val id: String,
        val world: String,
        val cancelEntry: Boolean,
        val cancelExit: Boolean,
        val canShrinkOrExpand: Boolean,
        val argb: Int,
        val minX: Double,
        val minZ: Double,
        val maxX: Double,
        val maxZ: Double,
        val durationTicks: Int,
    ) : ApolloMessage
    data class Remove(val id: String) : ApolloMessage
    data object Reset : ApolloMessage
}

object Nametag {
    enum class Visibility { DEFAULT, SHOWN, HIDDEN }
    data class Override(val player: UUID, val linesJson: List<String>, val visibility: Visibility) : ApolloMessage
    data class Reset(val player: UUID) : ApolloMessage
    data object ResetAll : ApolloMessage
}

object Team {
    const val MAX_MEMBERS = 256
    data class Member(val player: UUID, val nameJson: String?, val location: ApolloLocation?, val markerArgb: Int?)
    data class Update(val members: List<Member>) : ApolloMessage
    data object Reset : ApolloMessage
}

object Hologram {
    data class Display(
        val id: String,
        val location: ApolloLocation,
        val linesJson: List<String>,
        val throughWalls: Boolean,
        val shadow: Boolean,
        val background: Boolean,
    ) : ApolloMessage
    data class Remove(val id: String) : ApolloMessage
    data object Reset : ApolloMessage
}

object StaffMod {
    enum class Mod { XRAY, BHOP, NAMETAGS }
    data class Enable(val mods: Set<Mod>, val enabledByDefault: Boolean) : ApolloMessage
    data class Disable(val mods: Set<Mod>) : ApolloMessage
}

object Transfer {
    /** The server's request id, echoed back unchanged in the response. */
    class RequestId(val bytes: ByteArray) {
        override fun equals(other: Any?) = other is RequestId && bytes.contentEquals(other.bytes)
        override fun hashCode() = bytes.contentHashCode()
        override fun toString() = "RequestId(${bytes.toString(Charsets.UTF_8)})"
    }

    data class PingRequest(val requestId: RequestId, val servers: List<String>) : ApolloMessage
    data class TransferRequest(val requestId: RequestId, val server: String) : ApolloMessage
}

/** Round-trip requests from Apollo's mod_setting module; the response echoes [Transfer.RequestId]. */
object ModSetting {
    data class InstalledModsRequest(val requestId: Transfer.RequestId) : ApolloMessage
    data class ModStatusRequest(val requestId: Transfer.RequestId) : ApolloMessage
}

object Entity {
    data class RainbowSheep(val entities: List<ApolloEntityRef>, val enabled: Boolean) : ApolloMessage
    data class Flip(val entities: List<ApolloEntityRef>, val enabled: Boolean) : ApolloMessage
}

object Chat {
    const val MAX_BUTTONS = 32
    enum class Shape { ROUNDED_SQUARE, CIRCLE }

    sealed interface Part {
        data class Text(val json: String) : Part
        data class Icon(val icon: ApolloIcon?) : Part
    }

    data class Content(val parts: List<Part>, val scale: Float)

    sealed interface Action {
        data class RunCommand(val command: String) : Action
        data class OpenUrl(val url: String) : Action

        /** 1 opens the minimap, 2 the waypoints menu. */
        data class Client(val action: Int) : Action
    }

    data class Button(
        val id: String,
        val position: ApolloHudPosition?,
        val size: Pair<Float, Float>?,
        val shape: Shape,
        val background: Int?,
        val border: Int?,
        val hoveredBackground: Int?,
        val hoveredBorder: Int?,
        val content: Content?,
        val tooltipJson: List<String>?,
        val action: Action?,
    )

    data class DisplayLive(val messageId: Int, val json: String) : ApolloMessage
    data class RemoveLive(val messageId: Int) : ApolloMessage
    data class DisplayButtons(val buttons: List<Button>) : ApolloMessage
    data class UpdateButton(val id: String, val content: Content?, val tooltipJson: List<String>?) : ApolloMessage
    data class RemoveButton(val id: String) : ApolloMessage
    data object ResetButtons : ApolloMessage
}

object ColoredFire {
    data class Override(val player: UUID, val argb: Int) : ApolloMessage
    data class Reset(val player: UUID) : ApolloMessage
    data object ResetAll : ApolloMessage
}

object Limb {
    enum class Armor { HELMET, CHESTPLATE, LEGGINGS, BOOTS }
    enum class Body { HEAD, TORSO, LEFT_ARM, RIGHT_ARM, LEFT_LEG, RIGHT_LEG }
    data class ArmorPieces(val player: UUID, val pieces: Set<Armor>, val hide: Boolean) : ApolloMessage
    data class BodyParts(val player: UUID, val parts: Set<Body>, val hide: Boolean) : ApolloMessage
}

object Stopwatch {
    enum class Target { STOPWATCH, TIMER }
    enum class Op { START, STOP, RESET, REMOVE }

    data class AddStopwatch(
        val id: String,
        val name: String,
        val resetOnStart: Boolean,
        val preventModification: Boolean,
        val hideWhenStopped: Boolean,
        val displayFormat: String?,
        val textArgb: Int?,
        val position: ApolloHudPosition?,
    ) : ApolloMessage

    data class AddTimer(
        val id: String,
        val name: String,
        val durationMs: Long,
        val loop: Boolean,
        val preventModification: Boolean,
        val inGameNotification: Boolean,
        val hideWhenStopped: Boolean,
        val displayFormat: String?,
        val titleJson: String?,
        val textArgb: Int?,
        val position: ApolloHudPosition?,
    ) : ApolloMessage

    data class Control(val target: Target, val id: String, val op: Op) : ApolloMessage
    data class ResetAll(val target: Target) : ApolloMessage
}

/** Options the server sent for an Apollo module (`ConfigurableSettings`), such as `server_rule`. */

/** Markers the server places in the world (Apollo's marker module), drawn where they stand. */
object Marker {
    enum class Kind { NORMAL, DANGER, INFO, INTEREST }

    /** When a part of the marker shows; Apollo's UNSPECIFIED is [DEFAULT], which each part reads its own way. */
    enum class Show { DEFAULT, NEVER, HOVER, ALWAYS }

    /** What the marker points at, which decides its icon. */
    sealed interface Target {
        data class Item(val icon: ApolloIcon.Item) : Target
        data class Block(val icon: ApolloIcon.Item) : Target
        data class Entity(val type: String) : Target
        data class Player(val uuid: UUID?, val name: String) : Target
    }

    data class Style(
        val scale: Float,
        val animateOnHover: Boolean,
        val compact: Boolean,
        val textShadow: Boolean,
        val ownerSuffix: String,
        /** True for the owner's head, false for their name, null when the server left it to the client. */
        val ownerHead: Boolean?,
        val showOwner: Show,
        val showCoordinates: Show,
        val showDistance: Show,
        val showDescription: Show,
        /** True to show the description as the target's icon, false as text, null for the client's choice. */
        val descriptionIcon: Boolean?,
    )

    data class Display(
        val id: String,
        val location: ApolloLocation,
        val ownerId: UUID?,
        val ownerName: String,
        val kind: Kind,
        val color: Int?,
        val target: Target?,
        /** How long the marker stays, 0 for the client's default. */
        val durationMs: Long,
        val notify: Boolean,
        val chatNotify: Boolean,
        val middleClickRemove: Boolean,
        val style: Style?,
    ) : ApolloMessage

    data class Remove(val id: String) : ApolloMessage
    data object Reset : ApolloMessage
}

/**
 * Apollo's ping marker module: the server names the kinds of ping players may send, the client asks to ping a spot
 * ([ApolloPingRequest]), and the server shows the pings it accepts (usually to the pinging player's team).
 */
object PingMarker {
    data class Type(val id: String, val icon: ApolloIcon?)

    /** [replace] is true for the list message, which stands for every kind; a single kind is added or updated. */
    data class SetTypes(val types: List<Type>, val replace: Boolean) : ApolloMessage
    data class RemoveType(val id: String) : ApolloMessage
    data object ResetTypes : ApolloMessage

    data class Display(
        val id: UUID,
        val type: String,
        val location: ApolloLocation,
        /** ARGB, or null for the client's colour. */
        val color: Int?,
        val icon: ApolloIcon?,
        /** A sound to play when it shows, as a resource location, or null for none. */
        val sound: String?,
        /** How long it stays, 0 for the client's default. */
        val durationMs: Long,
        /** True for a ping the player should notice: drawn bigger and always with its distance. */
        val focus: Boolean,
    ) : ApolloMessage

    data class Remove(val id: UUID) : ApolloMessage
    data object Reset : ApolloMessage
}

/** Beacon beams the server places at blocks (Apollo's beam module). */
object Beam {
    /** [color] is ARGB, or null for the client's default. */
    data class Display(val id: String, val world: String, val x: Int, val y: Int, val z: Int, val color: Int?) : ApolloMessage
    data class Remove(val id: String) : ApolloMessage
    data object Reset : ApolloMessage
}

/** Build height limits per world (Apollo's height limit module). */
object HeightLimit {
    data class Override(val world: String, val limit: Int, val displayNameJson: String) : ApolloMessage
    data class Remove(val world: String) : ApolloMessage
    data object Reset : ApolloMessage
}

data class ModuleOptions(val module: String, val enable: Boolean, val properties: Map<String, JsonElement>) : ApolloMessage
