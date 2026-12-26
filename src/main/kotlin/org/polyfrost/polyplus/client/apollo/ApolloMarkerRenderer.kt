package org.polyfrost.polyplus.client.apollo

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.ping.PingCanvas
import org.polyfrost.polyplus.client.ping.PingFaces
import org.polyfrost.polyplus.client.ping.PingGraphics
import org.polyfrost.polyplus.client.ping.PingProjection
import org.polyfrost.polyplus.client.ping.PingTargeting
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.Marker
import java.util.UUID
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sqrt

//? if > 1.8.9 {
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.core.Holder
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
//?} else {
/*import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.resources.Identifier
import net.minecraft.text.LiteralText
*///?}

/**
 * Draws Apollo markers on the HUD like Lunar's Markers mod: projected to the screen, a diamond pin in the marker's
 * colour with what it marks above it (or the player's head on the pin, for a player) and its text under it, in one row
 * for compact markers. Its size follows the server's scale, the hover animation and the distance. A marker within 5
 * pixels of the crosshair counts as hovered once it is a second old; middle-clicking it removes it when the server
 * allows that.
 */
object ApolloMarkerRenderer {
    private const val HEAD_SIZE = 8
    private const val ICON_SIZE = 16
    private const val ROW_GAP = 2
    private const val LINE_HEIGHT = 10
    private const val PIN = "\u25C6"
    private const val OUTLINE = 0xC0000000.toInt()

    /** The pin's half-size, and half the diamond glyph's height and where its middle sits below the top of the line. */
    private const val PIN_SIZE = 6
    private const val COMPACT_PIN_SIZE = 4
    private const val PIN_HALF = 3f
    private const val PIN_MIDDLE = 4f
    private const val HOVER_RADIUS = 5f
    private const val HOVER_DELAY_MS = 1000L
    private const val HOVER_STALE_MS = 200L
    private const val HOVER_ANIMATION_MS = 250f
    private const val SOUND_VOLUME = 0.5f

    /** The removable marker under the crosshair in the last frame, for the middle click. */
    @Volatile
    private var hoveredId: String? = null
    private var hoveredAt = 0L
    private val hoverProgress = HashMap<String, Float>()
    private var lastFrameAt = 0L

    private class Shown(val marker: Marker.Display, val x: Float, val y: Float, val distance: Double, val hovered: Boolean, val hover: Float)

    fun initialize() {
        ApolloWorldRenderer.initialize()
        ApolloMarkers.chat = { text -> ClientPlatform.runOnMain { chatLine(text) } }
        ApolloMarkers.viewer = ::viewer
        ApolloMarkers.sound = { x, y, z, pitch -> ClientPlatform.runOnMain { playSound(x, y, z, pitch) } }
        //? if > 1.8.9 {
        ApolloPings.sound = { id ->
            val location = Identifier.tryParse(id)
            if (location != null) ClientPlatform.runOnMain {
                //~ if >= 26.4 'SoundEvent.createVariableRangeEvent(location)' -> 'Holder.direct(SoundEvent.createVariableRangeEvent(location))'
                Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Holder.direct(SoundEvent.createVariableRangeEvent(location)), 1f, 1f))
            }
        }
        //?} else {
        /*ApolloPings.sound = { id ->
            ClientPlatform.runOnMain { Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier.fromNamespaceAndPath(id.removePrefix("minecraft:")), 1f, 1f)) }
        }
        *///?}
    }

    private fun viewer(): ApolloMarkers.Viewer? {
        val player = Minecraft.getInstance().player ?: return null
        return ApolloMarkers.Viewer(player.uuid, player.x, player.y, player.z)
    }

    private fun chatLine(text: String) {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        mc.gui.hud.chat.addClientSystemMessage(Component.literal(text))
        //?} else if >= 26.1 {
        /*mc.gui.chat.addClientSystemMessage(Component.literal(text))
        *///?} else if > 1.8.9 {
        /*mc.gui.chat.addMessage(Component.literal(text))
        *///?} else {
        /*mc.gui.chat.addMessage(LiteralText(text))
        *///?}
    }

    private fun playSound(x: Double, y: Double, z: Double, pitch: Float) {
        //? if > 1.8.9 {
        Minecraft.getInstance().level?.playLocalSound(x, y, z, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, SOUND_VOLUME, pitch, false)
        //?} else {
        /*Minecraft.getInstance().level?.playSound(x, y, z, "random.successful_hit", SOUND_VOLUME, pitch, false)
        *///?}
    }

    @JvmStatic
    fun clearHover() {
        hoveredId = null
    }

    @JvmStatic
    fun render(graphics: PingGraphics?, partialTick: Float) {
        val mc = Minecraft.getInstance()
        val player = mc.player
        val markers = if (PolyPlusConfig.apolloEnabled && PolyPlusConfig.apolloMarkers && player != null) ApolloMarkers.shown() else emptyList()
        if (player == null || markers.isEmpty()) {
            hoveredId = null
            hoverProgress.clear()
            lastFrameAt = 0L
            return
        }
        val now = System.currentTimeMillis()
        val step = if (lastFrameAt == 0L) 0f else (now - lastFrameAt) / HOVER_ANIMATION_MS
        lastFrameAt = now
        //? if > 1.8.9 {
        val camera = mc.cameraEntity ?: player
        //?} else {
        /*val camera = mc.cameraEntity ?: player
        *///?}
        // Lunar shows markers within the render distance, counted in chunks from the camera
        val chunks = (PingTargeting.viewDistance() / 16).toInt()
        val cameraX = chunk(camera.x)
        val cameraY = chunk(camera.y)
        val cameraZ = chunk(camera.z)
        val width = PingProjection.guiWidth()
        val height = PingProjection.guiHeight()
        val shown = ArrayList<Shown>()
        for (placed in markers) {
            val marker = placed.marker
            val location = marker.location
            if (maxOf(abs(chunk(location.x) - cameraX), abs(chunk(location.z) - cameraZ)) > chunks || abs(chunk(location.y) - cameraY) > chunks) continue
            val point = PingProjection.project(location.x, location.y, location.z, partialTick) ?: continue
            if (!point.onScreen) continue
            val dx = location.x - player.x
            val dy = location.y - player.y
            val dz = location.z - player.z
            val hovered = now - placed.placedAt > HOVER_DELAY_MS &&
                abs(point.x - width / 2f) < HOVER_RADIUS && abs(point.y - height / 2f) < HOVER_RADIUS
            val hover = if (ApolloMarkers.animates(marker)) {
                ((hoverProgress[marker.id] ?: 0f) + if (hovered) step else -step).coerceIn(0f, 1f)
            } else 0f
            hoverProgress[marker.id] = hover
            val distance = sqrt(dx * dx + dy * dy + dz * dz)
            // too small to draw: also not hovered, so it can't take middle-click
            if (ApolloMarkers.size(marker, hover, distance) <= 0f) continue
            shown += Shown(marker, point.x, point.y, distance, hovered, hover)
        }
        if (hoverProgress.size > shown.size) hoverProgress.keys.retainAll(shown.mapTo(HashSet()) { it.marker.id })
        // far markers first, so nearer ones draw on top, and the nearest hovered one is the one middle-click removes
        shown.sortByDescending { it.distance }
        hoveredId = shown.lastOrNull { it.hovered && it.marker.middleClickRemove }?.marker?.id
        hoveredAt = System.currentTimeMillis()
        if (shown.isEmpty()) return
        val canvas = PingCanvas(graphics)
        val guiScale = Platform.screen().viewportWidth() / width
        for (marker in shown) draw(canvas, marker, guiScale)
    }

    private fun chunk(coordinate: Double) = floor(coordinate / 16).toInt()

    private fun draw(canvas: PingCanvas, shown: Shown, guiScale: Float) {
        val marker = shown.marker
        val size = ApolloMarkers.size(marker, shown.hover, shown.distance)
        if (size <= 0f) return
        // snapped to whole screen pixels and sized in screen pixels (two per unit), like Lunar
        canvas.push((shown.x * guiScale).roundToInt() / guiScale, (shown.y * guiScale).roundToInt() / guiScale, size / guiScale * 2f)
        val pin = if (ApolloMarkers.compact(marker)) COMPACT_PIN_SIZE else PIN_SIZE
        val middle = -pin.toFloat()
        val pinHalfWidth = canvas.width(PIN) / 2f
        // the diamond's tip on the marked spot, over a slightly bigger dark one as its outline
        canvas.push(0f, middle, (pin + 1) / PIN_HALF)
        text(canvas, PIN, -pinHalfWidth, -PIN_MIDDLE, OUTLINE, true)
        canvas.pop()
        canvas.push(0f, middle, pin / PIN_HALF)
        text(canvas, PIN, -pinHalfWidth, -PIN_MIDDLE, ApolloMarkers.argb(marker), true)
        canvas.pop()
        if (!ApolloMarkers.compact(marker)) drawDescription(canvas, marker, shown.hovered, pin, middle)
        drawLabel(canvas, marker, shown.hovered, shown.distance)
        canvas.pop()
    }

    private fun drawDescription(canvas: PingCanvas, marker: Marker.Display, hovered: Boolean, pin: Int, middle: Float) {
        if (!ApolloMarkers.descriptionAsIcon(marker) || !ApolloMarkers.showsDescription(marker, hovered)) return
        val target = marker.target
        val icon = when (target) {
            is Marker.Target.Item -> target.icon
            is Marker.Target.Block -> target.icon
            else -> null
        }
        val stack = icon?.let(ApolloHudRenderer::item)
        val playerId = (target as? Marker.Target.Player)?.uuid
        when {
            stack != null -> {
                canvas.push(-ICON_SIZE / 2f, middle - pin - ICON_SIZE - 2f, 1f)
                canvas.item(stack, 0, 0)
                canvas.pop()
            }

            playerId != null -> head(canvas, playerId, -HEAD_SIZE / 2f, middle - HEAD_SIZE / 2f)

            else -> {
                val name = icon?.name?.let(ApolloMarkers::pretty) ?: ApolloMarkers.targetName(target) ?: return
                val initial = name.take(1).uppercase()
                text(canvas, initial, -canvas.width(initial) / 2f + 0.5f, middle - PIN_MIDDLE + 0.5f, -1, true)
            }
        }
    }

    private fun drawLabel(canvas: PingCanvas, marker: Marker.Display, hovered: Boolean, distance: Double) {
        val lines = ApolloMarkers.labelLines(marker, hovered, distance)
        val owner = marker.ownerId?.takeIf { ApolloMarkers.ownerAsHead(marker) && ApolloMarkers.showsOwner(marker, hovered) }
        val shadow = marker.style?.textShadow ?: true
        var y = 4f
        if (ApolloMarkers.compact(marker)) {
            // one row: owner head, the description as an item icon or the target's head (else its name), then the text
            val target = marker.target.takeIf { ApolloMarkers.showsDescription(marker, hovered) }
            val stack = when (target) {
                is Marker.Target.Item -> target.icon
                is Marker.Target.Block -> target.icon
                else -> null
            }?.let(ApolloHudRenderer::item)
            val targetHead = (target as? Marker.Target.Player)?.uuid
            val targetName = target?.takeIf { stack == null && targetHead == null }?.let(ApolloMarkers::targetName)
            val row = (listOfNotNull(targetName) + lines).joinToString("  ")
            val widths = listOfNotNull(
                owner?.let { HEAD_SIZE },
                stack?.let { ICON_SIZE },
                targetHead?.let { HEAD_SIZE },
                canvas.width(row).takeIf { row.isNotEmpty() },
            )
            var x = -(widths.sum() + ROW_GAP * (widths.size - 1).coerceAtLeast(0)) / 2f
            if (owner != null) {
                head(canvas, owner, x, y)
                x += HEAD_SIZE + ROW_GAP
            }
            if (stack != null) {
                canvas.push(x, y + HEAD_SIZE / 2f - ICON_SIZE / 2f, 1f)
                canvas.item(stack, 0, 0)
                canvas.pop()
                x += ICON_SIZE + ROW_GAP
            }
            if (targetHead != null) {
                head(canvas, targetHead, x, y)
                x += HEAD_SIZE + ROW_GAP
            }
            if (row.isNotEmpty()) text(canvas, row, x, y, -1, shadow)
            return
        }
        if (owner != null) {
            head(canvas, owner, -HEAD_SIZE / 2f, y)
            y += HEAD_SIZE + 2
        }
        for (line in lines) {
            text(canvas, line, -canvas.width(line) / 2f, y, -1, shadow)
            y += LINE_HEIGHT
        }
    }

    private fun text(canvas: PingCanvas, text: String, x: Float, y: Float, color: Int, shadow: Boolean) {
        canvas.push(x, y, 1f)
        canvas.text(text, 0, 0, color, shadow)
        canvas.pop()
    }

    private fun head(canvas: PingCanvas, uuid: UUID, x: Float, y: Float) {
        val id = uuid.toString()
        canvas.push(x, y, HEAD_SIZE.toFloat() / PingFaces.SIDE)
        // the server picks these ids: only players this connection knows, so a face never starts a profile lookup
        val face = if (listed(uuid)) PingFaces.pixels(id) else null
        if (face == null) {
            canvas.fill(0, 0, PingFaces.SIDE, PingFaces.SIDE, PingFaces.placeholder(id))
        } else {
            for (i in face.indices) {
                if (face[i] ushr 24 == 0) continue
                val px = i % PingFaces.SIDE
                val py = i / PingFaces.SIDE
                canvas.fill(px, py, px + 1, py + 1, face[i])
            }
        }
        canvas.pop()
    }

    //? if > 1.8.9 {
    private fun listed(uuid: UUID) = Minecraft.getInstance().connection?.getPlayerInfo(uuid) != null
    //?} else {
    /*private fun listed(uuid: UUID) = Minecraft.getInstance().connection?.getPlayerInfo(uuid) != null
    *///?}

    /** The removable marker under the crosshair now; nothing is hovered while markers aren't drawn. */
    fun hoveredRemovable(): String? = hoveredId?.takeIf { id ->
        // the HUD skips drawing (F1, markers off) without telling us, so only a hover from a recent frame counts
        System.currentTimeMillis() - hoveredAt < HOVER_STALE_MS && ApolloMarkers.shown().any { it.marker.id == id && it.marker.middleClickRemove }
    }

    /** Removes the marker under the crosshair; false when there is none, so the pick-block key does its usual job. */
    @JvmStatic
    fun removeHovered(): Boolean = hoveredRemovable()?.let(ApolloMarkers::removeByPlayer) ?: false
}
