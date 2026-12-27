package org.polyfrost.polyplus.server.apollo

import kotlinx.serialization.json.JsonObject
import org.polyfrost.polyplus.server.OneClientProtocol.MAX_KEY_BYTES
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.ServerWaypoint

/** Decodes `lunarclient.apollo.waypoint.v1`. */
internal object ApolloWaypoints {
    private const val PACKAGE = "lunarclient.apollo.waypoint.v1."
    private const val DISPLAY = PACKAGE + "DisplayWaypointMessage"
    private const val REMOVE = PACKAGE + "RemoveWaypointMessage"
    private const val SHOW = PACKAGE + "ShowWaypointMessage"
    private const val HIDE = PACKAGE + "HideWaypointMessage"
    private const val RESET = PACKAGE + "ResetWaypointsMessage"

    fun decode(type: String, reader: ProtoReader): List<ServerCommand>? = when (type) {
        DISPLAY -> listOf(ServerCommand.DisplayWaypoint(readWaypoint(reader)))
        REMOVE -> listOf(ServerCommand.RemoveWaypoint(readName(reader)))
        SHOW -> listOf(ServerCommand.SetWaypointHidden(readName(reader), false))
        HIDE -> listOf(ServerCommand.SetWaypointHidden(readName(reader), true))
        RESET -> listOf(ServerCommand.ResetWaypoints)
        else -> null
    }

    fun decodeJson(type: String, json: JsonObject): List<ServerCommand>? = when (type) {
        DISPLAY -> listOf(ServerCommand.DisplayWaypoint(readWaypoint(json)))
        REMOVE -> listOf(ServerCommand.RemoveWaypoint(name(json)))
        SHOW -> listOf(ServerCommand.SetWaypointHidden(name(json), false))
        HIDE -> listOf(ServerCommand.SetWaypointHidden(name(json), true))
        RESET -> listOf(ServerCommand.ResetWaypoints)
        else -> null
    }

    private fun readName(reader: ProtoReader): String {
        var name = ""
        reader.forEachField { number, tag -> if (number == 1) name = reader.string(MAX_KEY_BYTES) else reader.skip(tag) }
        return checkName(name)
    }

    private fun readWaypoint(reader: ProtoReader): ServerWaypoint {
        var name = ""
        var location = Location()
        var argb = 0
        var preventRemoval = false
        var hidden = false
        var showBeam = false
        var highlightBlock = false
        var lineWidth = 0f
        var style: Style? = null
        reader.forEachField { number, tag ->
            when (number) {
                1 -> name = reader.string(MAX_KEY_BYTES)
                2 -> location = readLocation(reader.message())
                3 -> argb = ApolloTypes.readColor(reader.message())
                4 -> preventRemoval = reader.bool()
                5 -> hidden = reader.bool()
                6 -> showBeam = reader.bool()
                7 -> highlightBlock = reader.bool()
                8 -> lineWidth = reader.float()
                9 -> style = readStyle(reader.message())
                else -> reader.skip(tag)
            }
        }
        return waypoint(name, location, argb, preventRemoval, hidden, showBeam, highlightBlock, lineWidth, style)
    }

    private fun readLocation(reader: ProtoReader): Location {
        var location = Location()
        reader.forEachField { number, tag ->
            location = when (number) {
                1 -> location.copy(world = reader.string(MAX_KEY_BYTES))
                2 -> location.copy(x = reader.sint32())
                3 -> location.copy(y = reader.sint32())
                4 -> location.copy(z = reader.sint32())
                else -> location.also { reader.skip(tag) }
            }
        }
        return location
    }

    private fun readStyle(reader: ProtoReader): Style {
        var style = Style()
        reader.forEachField { number, tag ->
            style = when (number) {
                1 -> style.copy(showText = reader.bool())
                4 -> style.copy(textIconScale = reader.float())
                5 -> style.copy(labelScale = reader.float())
                8 -> style.copy(textShadow = reader.bool())
                9 -> style.copy(showDistance = reader.bool())
                else -> style.also { reader.skip(tag) }
            }
        }
        return style
    }

    private fun readWaypoint(json: JsonObject): ServerWaypoint {
        val location = json.obj("location")?.let {
            Location(it.string(MAX_KEY_BYTES, "world").orEmpty(), it.int("x"), it.int("y"), it.int("z"))
        } ?: Location()
        val style = json.obj("style")?.let {
            Style(
                showText = it.bool("show_text", "showText"),
                textIconScale = it.float("text_icon_scale", "textIconScale"),
                labelScale = it.float("label_scale", "labelScale"),
                textShadow = it.bool("text_shadow", "textShadow"),
                showDistance = it.bool("show_distance", "showDistance"),
            )
        }
        return waypoint(
            name = json.string(MAX_KEY_BYTES, "name").orEmpty(),
            location = location,
            argb = ApolloTypes.color(json.obj("color")),
            preventRemoval = json.bool("prevent_removal", "preventRemoval"),
            hidden = json.bool("hidden"),
            showBeam = json.bool("show_beam", "showBeam"),
            highlightBlock = json.bool("highlight_block", "highlightBlock"),
            lineWidth = json.float("highlight_block_line_width", "highlightBlockLineWidth"),
            style = style,
        )
    }

    private fun name(json: JsonObject): String = checkName(json.string(MAX_KEY_BYTES, "name").orEmpty())

    private fun checkName(name: String): String = name.also { require(it.isNotEmpty()) { "Waypoint without a name" } }

    private fun waypoint(
        name: String,
        location: Location,
        argb: Int,
        preventRemoval: Boolean,
        hidden: Boolean,
        showBeam: Boolean,
        highlightBlock: Boolean,
        lineWidth: Float,
        style: Style?,
    ) = ServerWaypoint(
        name = checkName(name),
        world = location.world,
        x = location.x,
        y = location.y,
        z = location.z,
        argb = argb,
        preventRemoval = preventRemoval,
        hidden = hidden,
        showBeam = showBeam,
        highlightBlock = highlightBlock,
        lineWidth = lineWidth.takeIf { it.isFinite() && it > 0f },
        // a style left at Apollo's defaults defers to the player's own settings
        showText = style?.showText ?: true,
        showDistance = style?.showDistance?.takeIf { !it },
        iconScale = style?.textIconScale?.takeIf { it.isFinite() && it > 0f && it != DEFAULT_TEXT_ICON_SCALE },
        labelScale = style?.labelScale?.takeIf { it.isFinite() && it > 0f && it != DEFAULT_LABEL_SCALE },
        textShadow = style?.textShadow ?: false,
    )

    private const val DEFAULT_TEXT_ICON_SCALE = 1.5f
    private const val DEFAULT_LABEL_SCALE = 1.0f

    private data class Location(val world: String = "", val x: Int = 0, val y: Int = 0, val z: Int = 0)

    private data class Style(
        val showText: Boolean = false,
        val textIconScale: Float = 0f,
        val labelScale: Float = 0f,
        val textShadow: Boolean = false,
        val showDistance: Boolean = false,
    )
}
