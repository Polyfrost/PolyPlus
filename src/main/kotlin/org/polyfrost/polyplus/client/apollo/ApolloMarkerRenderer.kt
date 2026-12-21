package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.Holder
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.Marker
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Draws Apollo markers in the world, through walls, at a readable size far away: a diamond pin in the marker's colour
 * with the item it points at above it (or the player's head on the pin, for a player), and text under it (owner, what
 * it marks, coordinates, distance) as the server's style asks, in one row for compact markers. The pin under the
 * crosshair counts as hovered; middle-clicking it removes it when the server allows that.
 */
object ApolloMarkerRenderer {
    private const val MAX_DISTANCE = 512.0
    private const val DRAW_DISTANCE = 32.0
    private const val HEAD_SIZE = 8f
    private const val ICON_SIZE = 16f
    private const val ROW_GAP = 2f
    private const val PIN = "\u25C6"
    private const val OUTLINE = 0xC0000000.toInt()
    /** Half the diamond glyph's height, and where its middle sits below the top of the line, in text pixels. */
    private const val PIN_HALF = 3f
    private const val PIN_MIDDLE = 4f

    /** The removable marker under the crosshair in the last frame, for the middle click. */
    @Volatile
    private var hoveredId: String? = null

    private class Shown(val marker: Marker.Display, val distance: Double, val scale: Float, val crossX: Double, val crossY: Double)

    fun initialize() {
        ApolloWorldRenderer.initialize()
        ApolloMarkers.chat = { text -> ClientPlatform.runOnMain { chatLine(Component.literal(text)) } }
        ApolloPings.sound = { id ->
            val location = Identifier.tryParse(id)
            if (location != null) ClientPlatform.runOnMain {
                //~ if >= 26.4 'SoundEvent.createVariableRangeEvent(location)' -> 'Holder.direct(SoundEvent.createVariableRangeEvent(location))'
                Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvent.createVariableRangeEvent(location)), 1f, 1f))
            }
        }
    }

    private fun chatLine(message: Component) {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        mc.gui.hud.chat.addClientSystemMessage(message)
        //?} else if >= 26.1 {
        /*mc.gui.chat.addClientSystemMessage(message)
        *///?} else {
        /*mc.gui.chat.addMessage(message)
        *///?}
    }

    /** Markers are drawn in the world by [renderWorld]; kept for the HUD hook. */
    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    internal fun clearHover() {
        hoveredId = null
    }

    internal fun renderWorld(frame: ApolloWorldRenderer.Frame) {
        val shown = ArrayList<Shown>()
        for (placed in ApolloMarkers.shown()) {
            val location = placed.marker.location
            if (!ApolloWorld.matches(location.world)) continue
            val dx = location.x - frame.eyeX
            val dy = location.y - frame.eyeY
            val dz = location.z - frame.eyeZ
            val distance = sqrt(dx * dx + dy * dy + dz * dz)
            if (distance > MAX_DISTANCE) continue
            val scale = ApolloWorldRenderer.fixedSizeScale(dx, dy, dz)
            // where the crosshair is in the marker's billboard, in its text pixels from the tip; nowhere when behind
            val ahead = frame.depth(dx, dy, dz) > 0
            val crossX = if (ahead) -frame.rightOf(dx, dy, dz) / scale else Double.NaN
            val crossY = if (ahead) frame.upOf(dx, dy, dz) / scale else Double.NaN
            shown += Shown(placed.marker, distance, scale, crossX, crossY)
        }
        if (shown.isEmpty()) return
        // far markers first, so nearer ones draw on top, and the nearest pin under the crosshair is hovered
        shown.sortByDescending { it.distance }
        val hovered = shown.lastOrNull(::underCrosshair)
        hoveredId = hovered?.marker?.takeIf { it.middleClickRemove }?.id
        for (marker in shown) draw(frame, marker, marker === hovered)
    }

    private fun underCrosshair(shown: Shown): Boolean {
        val size = ApolloMarkers.pinSize(shown.marker, false)
        return abs(shown.crossX) + abs(shown.crossY + size) <= size + 1
    }

    private fun draw(frame: ApolloWorldRenderer.Frame, shown: Shown, hovered: Boolean) {
        val marker = shown.marker
        val location = marker.location
        // pulled in and shrunk alike, so it looks the same but stays inside the far plane at low render distances
        val pull = minOf(1.0, DRAW_DISTANCE / shown.distance)
        val x = frame.eyeX + (location.x - frame.eyeX) * pull
        val y = frame.eyeY + (location.y - frame.eyeY) * pull
        val z = frame.eyeZ + (location.z - frame.eyeZ) * pull
        ApolloWorldRenderer.billboard(frame, x, y, z, shown.scale * pull.toFloat()) {
            val size = ApolloMarkers.pinSize(marker, hovered)
            val middle = -size.toFloat()
            val pinHalfWidth = ApolloWorldRenderer.width(PIN) / 2f
            // the diamond's tip on the marked spot, over a slightly bigger dark one as its outline
            ApolloWorldRenderer.nested(0f, middle, (size + 1) / PIN_HALF) {
                ApolloWorldRenderer.text(PIN, -pinHalfWidth, -PIN_MIDDLE, OUTLINE, false, true, 0)
            }
            ApolloWorldRenderer.nested(0f, middle, size / PIN_HALF) {
                ApolloWorldRenderer.text(PIN, -pinHalfWidth, -PIN_MIDDLE, ApolloMarkers.argb(marker), false, true, 0)
            }
            if (!ApolloMarkers.compact(marker)) drawDescription(marker, hovered, size, middle)
            drawLabel(marker, hovered, shown.distance)
        }
    }

    private fun drawDescription(marker: Marker.Display, hovered: Boolean, size: Int, middle: Float) {
        if (!ApolloMarkers.descriptionAsIcon(marker) || !ApolloMarkers.showsDescription(marker, hovered)) return
        val target = marker.target
        val icon = when (target) {
            is Marker.Target.Item -> target.icon
            is Marker.Target.Block -> target.icon
            else -> null
        }
        val playerId = (target as? Marker.Target.Player)?.uuid
        when {
            icon != null && ApolloWorldRenderer.item(icon, 0f, middle - size - ICON_SIZE / 2 - 2, ICON_SIZE) -> Unit
            playerId != null -> ApolloWorldRenderer.head(playerId, -HEAD_SIZE / 2, middle - HEAD_SIZE / 2, HEAD_SIZE)
            else -> {
                val name = icon?.name?.let(ApolloMarkers::pretty) ?: ApolloMarkers.targetName(target) ?: return
                val initial = name.take(1).uppercase()
                ApolloWorldRenderer.text(initial, -ApolloWorldRenderer.width(initial) / 2f + 0.5f, middle - PIN_MIDDLE + 0.5f, -1, true, true, 0)
            }
        }
    }

    private fun drawLabel(marker: Marker.Display, hovered: Boolean, distance: Double) {
        val lines = ApolloMarkers.labelLines(marker, hovered, distance)
        val owner = marker.ownerId?.takeIf { ApolloMarkers.ownerAsHead(marker) && ApolloMarkers.showsOwner(marker, hovered) }
        val shadow = marker.style?.textShadow ?: true
        var y = 4f
        if (ApolloMarkers.compact(marker)) {
            // one row: owner head, the description as an item icon or the target's head (else its name), then the text
            val target = marker.target.takeIf { ApolloMarkers.showsDescription(marker, hovered) }
            val icon = when (target) {
                is Marker.Target.Item -> target.icon
                is Marker.Target.Block -> target.icon
                else -> null
            }?.takeIf { ApolloHudRenderer.item(it) != null }
            val targetHead = (target as? Marker.Target.Player)?.uuid
            val targetName = target?.takeIf { icon == null && targetHead == null }?.let(ApolloMarkers::targetName)
            val row = (listOfNotNull(targetName) + lines).joinToString("  ")
            val widths = listOfNotNull(
                owner?.let { HEAD_SIZE },
                icon?.let { ICON_SIZE },
                targetHead?.let { HEAD_SIZE },
                ApolloWorldRenderer.width(row).toFloat().takeIf { row.isNotEmpty() },
            )
            var x = -(widths.sum() + ROW_GAP * (widths.size - 1).coerceAtLeast(0)) / 2f
            if (owner != null) {
                ApolloWorldRenderer.head(owner, x, y, HEAD_SIZE)
                x += HEAD_SIZE + ROW_GAP
            }
            if (icon != null) {
                ApolloWorldRenderer.item(icon, x + ICON_SIZE / 2, y + HEAD_SIZE / 2, ICON_SIZE)
                x += ICON_SIZE + ROW_GAP
            }
            if (targetHead != null) {
                ApolloWorldRenderer.head(targetHead, x, y, HEAD_SIZE)
                x += HEAD_SIZE + ROW_GAP
            }
            if (row.isNotEmpty()) ApolloWorldRenderer.text(row, x, y, -1, shadow, true, 0)
            return
        }
        if (owner != null) {
            ApolloWorldRenderer.head(owner, -HEAD_SIZE / 2, y, HEAD_SIZE)
            y += HEAD_SIZE + 2
        }
        for (line in lines) {
            ApolloWorldRenderer.text(line, -ApolloWorldRenderer.width(line) / 2f, y, -1, shadow, true, 0)
            y += ApolloWorldRenderer.LINE_HEIGHT
        }
    }

    /** The removable marker under the crosshair now; nothing is hovered while markers aren't drawn. */
    fun hoveredRemovable(): String? = hoveredId?.takeIf { id ->
        ApolloMarkers.shown().any { it.marker.id == id && it.marker.middleClickRemove && ApolloWorld.matches(it.marker.location.world) }
    }

    /** Removes the marker under the crosshair; false when there is none, so the pick-block key does its usual job. */
    @JvmStatic
    fun removeHovered(): Boolean = hoveredRemovable()?.let(ApolloMarkers::removeByPlayer) ?: false
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.resource.Identifier
import net.minecraft.text.LiteralText
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.Marker
import kotlin.math.abs
import kotlin.math.sqrt

// 1.8.9: Apollo markers in the world, like the newer versions. A press of the pick-block key on the pin under the
// crosshair removes it when the server allows that.
object ApolloMarkerRenderer {
    private const val MAX_DISTANCE = 512.0
    private const val DRAW_DISTANCE = 32.0
    private const val HEAD_SIZE = 8f
    private const val ICON_SIZE = 16f
    private const val ROW_GAP = 2f
    private const val PIN = "\u25C6"
    private const val OUTLINE = 0xC0000000.toInt()
    private const val PIN_HALF = 3f
    private const val PIN_MIDDLE = 4f

    @Volatile
    private var hoveredId: String? = null

    private class Shown(val marker: Marker.Display, val distance: Double, val scale: Float, val crossX: Double, val crossY: Double)

    fun initialize() {
        ApolloWorldRenderer.initialize()
        ApolloMarkers.chat = { text -> ClientPlatform.runOnMain { Minecraft.getInstance().gui.chat.addMessage(LiteralText(text)) } }
        // 1.8.9 names its sounds without a namespace (`note.pling`), so newer ids just play nothing
        ApolloPings.sound = { id ->
            ClientPlatform.runOnMain { Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier(id.removePrefix("minecraft:")), 1f, 1f)) }
        }
    }

    // Markers are drawn in the world by renderWorld; kept for the HUD hook.
    @JvmStatic
    @Suppress("UNUSED_PARAMETER")
    internal fun clearHover() {
        hoveredId = null
    }

    internal fun renderWorld(frame: ApolloWorldRenderer.Frame) {
        val shown = ArrayList<Shown>()
        for (placed in ApolloMarkers.shown()) {
            val location = placed.marker.location
            if (!ApolloWorld.matches(location.world)) continue
            val dx = location.x - frame.eyeX
            val dy = location.y - frame.eyeY
            val dz = location.z - frame.eyeZ
            val distance = sqrt(dx * dx + dy * dy + dz * dz)
            if (distance > MAX_DISTANCE) continue
            val scale = ApolloWorldRenderer.fixedSizeScale(dx, dy, dz)
            val ahead = frame.depth(dx, dy, dz) > 0
            val crossX = if (ahead) -frame.rightOf(dx, dy, dz) / scale else Double.NaN
            val crossY = if (ahead) frame.upOf(dx, dy, dz) / scale else Double.NaN
            shown += Shown(placed.marker, distance, scale, crossX, crossY)
        }
        if (shown.isEmpty()) return
        shown.sortByDescending { it.distance }
        val hovered = shown.lastOrNull(::underCrosshair)
        hoveredId = hovered?.marker?.takeIf { it.middleClickRemove }?.id
        for (marker in shown) draw(frame, marker, marker === hovered)
    }

    private fun underCrosshair(shown: Shown): Boolean {
        val size = ApolloMarkers.pinSize(shown.marker, false)
        return abs(shown.crossX) + abs(shown.crossY + size) <= size + 1
    }

    private fun draw(frame: ApolloWorldRenderer.Frame, shown: Shown, hovered: Boolean) {
        val marker = shown.marker
        val location = marker.location
        // pulled in and shrunk alike, so it looks the same but stays inside the far plane at low render distances
        val pull = minOf(1.0, DRAW_DISTANCE / shown.distance)
        val x = frame.eyeX + (location.x - frame.eyeX) * pull
        val y = frame.eyeY + (location.y - frame.eyeY) * pull
        val z = frame.eyeZ + (location.z - frame.eyeZ) * pull
        ApolloWorldRenderer.billboard(frame, x, y, z, shown.scale * pull.toFloat()) {
            val size = ApolloMarkers.pinSize(marker, hovered)
            val middle = -size.toFloat()
            val pinHalfWidth = ApolloWorldRenderer.width(PIN) / 2f
            ApolloWorldRenderer.nested(0f, middle, (size + 1) / PIN_HALF) {
                ApolloWorldRenderer.text(PIN, -pinHalfWidth, -PIN_MIDDLE, OUTLINE, false, true, 0)
            }
            ApolloWorldRenderer.nested(0f, middle, size / PIN_HALF) {
                ApolloWorldRenderer.text(PIN, -pinHalfWidth, -PIN_MIDDLE, ApolloMarkers.argb(marker), false, true, 0)
            }
            if (!ApolloMarkers.compact(marker)) drawDescription(marker, hovered, size, middle)
            drawLabel(marker, hovered, shown.distance)
        }
    }

    private fun drawDescription(marker: Marker.Display, hovered: Boolean, size: Int, middle: Float) {
        if (!ApolloMarkers.descriptionAsIcon(marker) || !ApolloMarkers.showsDescription(marker, hovered)) return
        val target = marker.target
        val icon = when (target) {
            is Marker.Target.Item -> target.icon
            is Marker.Target.Block -> target.icon
            else -> null
        }
        val playerId = (target as? Marker.Target.Player)?.uuid
        when {
            icon != null && ApolloWorldRenderer.item(icon, 0f, middle - size - ICON_SIZE / 2 - 2, ICON_SIZE) -> Unit
            playerId != null -> ApolloWorldRenderer.head(playerId, -HEAD_SIZE / 2, middle - HEAD_SIZE / 2, HEAD_SIZE)
            else -> {
                val name = icon?.name?.let(ApolloMarkers::pretty) ?: ApolloMarkers.targetName(target) ?: return
                val initial = name.take(1).uppercase()
                ApolloWorldRenderer.text(initial, -ApolloWorldRenderer.width(initial) / 2f + 0.5f, middle - PIN_MIDDLE + 0.5f, -1, true, true, 0)
            }
        }
    }

    private fun drawLabel(marker: Marker.Display, hovered: Boolean, distance: Double) {
        val lines = ApolloMarkers.labelLines(marker, hovered, distance)
        val owner = marker.ownerId?.takeIf { ApolloMarkers.ownerAsHead(marker) && ApolloMarkers.showsOwner(marker, hovered) }
        val shadow = marker.style?.textShadow ?: true
        var y = 4f
        if (ApolloMarkers.compact(marker)) {
            // one row: owner head, the description as an item icon or the target's head (else its name), then the text
            val target = marker.target.takeIf { ApolloMarkers.showsDescription(marker, hovered) }
            val icon = when (target) {
                is Marker.Target.Item -> target.icon
                is Marker.Target.Block -> target.icon
                else -> null
            }?.takeIf { ApolloHudRenderer.item(it) != null }
            val targetHead = (target as? Marker.Target.Player)?.uuid
            val targetName = target?.takeIf { icon == null && targetHead == null }?.let(ApolloMarkers::targetName)
            val row = (listOfNotNull(targetName) + lines).joinToString("  ")
            val widths = listOfNotNull(
                owner?.let { HEAD_SIZE },
                icon?.let { ICON_SIZE },
                targetHead?.let { HEAD_SIZE },
                ApolloWorldRenderer.width(row).toFloat().takeIf { row.isNotEmpty() },
            )
            var x = -(widths.sum() + ROW_GAP * (widths.size - 1).coerceAtLeast(0)) / 2f
            if (owner != null) {
                ApolloWorldRenderer.head(owner, x, y, HEAD_SIZE)
                x += HEAD_SIZE + ROW_GAP
            }
            if (icon != null) {
                ApolloWorldRenderer.item(icon, x + ICON_SIZE / 2, y + HEAD_SIZE / 2, ICON_SIZE)
                x += ICON_SIZE + ROW_GAP
            }
            if (targetHead != null) {
                ApolloWorldRenderer.head(targetHead, x, y, HEAD_SIZE)
                x += HEAD_SIZE + ROW_GAP
            }
            if (row.isNotEmpty()) ApolloWorldRenderer.text(row, x, y, -1, shadow, true, 0)
            return
        }
        if (owner != null) {
            ApolloWorldRenderer.head(owner, -HEAD_SIZE / 2, y, HEAD_SIZE)
            y += HEAD_SIZE + 2
        }
        for (line in lines) {
            ApolloWorldRenderer.text(line, -ApolloWorldRenderer.width(line) / 2f, y, -1, shadow, true, 0)
            y += ApolloWorldRenderer.LINE_HEIGHT
        }
    }

    // The removable marker under the crosshair now; nothing is hovered while markers aren't drawn.
    fun hoveredRemovable(): String? = hoveredId?.takeIf { id ->
        ApolloMarkers.shown().any { it.marker.id == id && it.marker.middleClickRemove && ApolloWorld.matches(it.marker.location.world) }
    }

    // Removes the marker under the crosshair; false when there is none, so the pick-block key does its usual job.
    @JvmStatic
    fun removeHovered(): Boolean = hoveredRemovable()?.let(ApolloMarkers::removeByPlayer) ?: false
}
*///?}
