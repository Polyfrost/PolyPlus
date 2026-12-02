package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.world.phys.Vec3
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.Marker
import kotlin.math.abs

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor as Graphics
//?} else {
/*import net.minecraft.client.gui.GuiGraphics as Graphics
*///?}

/**
 * Draws Apollo markers on the HUD where they stand in the world: a diamond pin in the marker's colour with the item it
 * points at above it, and text under it (owner, what it marks, coordinates, distance) as the server's style asks.
 * The marker nearest the crosshair counts as hovered; middle-clicking it removes it when the server allows that.
 */
object ApolloMarkerRenderer {
    private const val MAX_DISTANCE = 512.0
    private const val HOVER_PAD = 6

    /** The removable marker under the crosshair in the last frame, for the middle click. */
    @Volatile
    private var hoveredRemovable: String? = null

    fun initialize() {
        ApolloMarkers.chat = { text -> ClientPlatform.runOnMain { chatLine(Component.literal(text)) } }
        // before vanilla handles the pick-block key this tick, so a middle click on a marker doesn't also pick a block
        ClientTickEvents.START_CLIENT_TICK.register(ClientTickEvents.StartTick { mc ->
            val id = hoveredRemovable ?: return@StartTick
            if (ClientPlatform.currentScreen() != null) return@StartTick
            if (mc.options.keyPickItem.consumeClick()) {
                ApolloMarkers.removeByPlayer(id)
                hoveredRemovable = null
            }
        })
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

    @JvmStatic
    fun render(graphics: Graphics) {
        val placed = ApolloMarkers.shown()
        if (placed.isEmpty()) {
            hoveredRemovable = null
            return
        }
        val mc = Minecraft.getInstance()
        if (mc.level == null || ApolloOverlayRenderer.hudHidden(mc)) return
        val view = ApolloOverlayRenderer.View.capture(mc) ?: return
        val centerX = mc.window.guiScaledWidth / 2
        val centerY = mc.window.guiScaledHeight / 2
        val points = placed.mapNotNull { p ->
            if (!ApolloWorld.matches(p.marker.location.world)) return@mapNotNull null
            val point = view.project(Vec3(p.marker.location.x, p.marker.location.y, p.marker.location.z)) ?: return@mapNotNull null
            if (point.distance > MAX_DISTANCE) null else p to point
        }
        // the marker nearest the crosshair, within its pin, is the hovered one
        val hovered = points.filter { (p, point) ->
            val reach = ApolloMarkers.pinSize(p.marker, false) + HOVER_PAD
            abs(point.x - centerX) <= reach && abs(point.y - centerY) <= reach + 8
        }.minByOrNull { (_, point) -> abs(point.x - centerX) + abs(point.y - centerY) }?.first
        hoveredRemovable = hovered?.marker?.takeIf { it.middleClickRemove }?.id
        // far markers first, so nearer ones draw on top
        for ((p, point) in points.sortedByDescending { it.second.distance }) draw(graphics, mc, p.marker, point, p === hovered)
    }

    private fun draw(graphics: Graphics, mc: Minecraft, marker: Marker.Display, point: ApolloOverlayRenderer.Point, hovered: Boolean) {
        val size = ApolloMarkers.pinSize(marker, hovered)
        val argb = ApolloMarkers.argb(marker)
        // a diamond pin, the tip on the marked spot
        val tipY = point.y
        val midY = tipY - size
        for (row in -size..size) {
            val half = size - abs(row)
            graphics.fill(point.x - half - 1, midY + row, point.x + half + 2, midY + row + 1, 0xC0000000.toInt())
            if (half > 0) graphics.fill(point.x - half + 1, midY + row, point.x + half, midY + row + 1, argb)
        }
        val icon = when (val target = marker.target) {
            is Marker.Target.Item -> target.icon
            is Marker.Target.Block -> target.icon
            else -> null
        }
        if (icon != null && ApolloMarkers.descriptionAsIcon(marker) && (marker.style?.compact != true || hovered)) {
            ApolloHudRenderer.drawIcon(graphics, mc, icon, icon.name ?: "", point.x - 8, midY - size - 18)
        } else if (marker.target is Marker.Target.Player || marker.target is Marker.Target.Entity) {
            val initial = ApolloMarkers.targetName(marker.target)?.take(1)?.uppercase()
            if (initial != null) ApolloHudRenderer.text(graphics, mc, Component.literal(initial), point.x - mc.font.width(initial) / 2 + 1, midY - 3, -1)
        }
        val lines = ApolloMarkers.labelLines(marker, hovered, point.distance)
        if (lines.isEmpty()) return
        val shadow = marker.style?.textShadow ?: true
        val top = tipY + 4 + lines.size * 10 / 2
        ApolloOverlayRenderer.drawLines(graphics, mc, lines.map { Component.literal(it) }, point.x, top, shadow, true)
    }

    /** For the rig: whether a removable marker is under the crosshair. */
    fun hoveredRemovable(): String? = hoveredRemovable
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.render.Window
import net.minecraft.text.LiteralText
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.apollo.Marker
import kotlin.math.abs

// 1.8.9: Apollo markers on the HUD where they stand, like the newer versions. A press of the pick-block key on the
// marker under the crosshair removes it when the server allows that.
object ApolloMarkerRenderer {
    private const val MAX_DISTANCE = 512.0
    private const val HOVER_PAD = 6

    @Volatile
    private var hoveredRemovable: String? = null

    fun initialize() {
        ApolloMarkers.chat = { text -> ClientPlatform.runOnMain { Minecraft.getInstance().gui.chat.addMessage(LiteralText(text)) } }
        // at the start of the tick, before vanilla handles the pick-block key, so the press doesn't also pick a block
        eventHandler { _: TickEvent.Start ->
            val id = hoveredRemovable ?: return@eventHandler
            val mc = Minecraft.getInstance()
            if (mc.screen == null && mc.options.pickItemKey.consumeClick()) {
                ApolloMarkers.removeByPlayer(id)
                hoveredRemovable = null
            }
        }.register()
    }

    @JvmStatic
    fun render(tickDelta: Float) {
        val mc = Minecraft.getInstance()
        val placed = ApolloMarkers.shown()
        if (placed.isEmpty()) {
            hoveredRemovable = null
            return
        }
        if (mc.world == null || ApolloOverlayRenderer.hudHidden(mc)) return
        val view = ApolloOverlayRenderer.View.capture(mc, tickDelta) ?: return
        val window = Window(mc)
        val centerX = window.scaledWidth.toInt() / 2
        val centerY = window.scaledHeight.toInt() / 2
        val points = ApolloMarkers.shown().mapNotNull { p ->
            if (!ApolloWorld.matches(p.marker.location.world)) return@mapNotNull null
            val point = view.project(p.marker.location.x, p.marker.location.y, p.marker.location.z) ?: return@mapNotNull null
            if (point.distance > MAX_DISTANCE) null else p to point
        }
        val hovered = points.filter { (p, point) ->
            val reach = ApolloMarkers.pinSize(p.marker, false) + HOVER_PAD
            abs(point.x - centerX) <= reach && abs(point.y - centerY) <= reach + 8
        }.minByOrNull { (_, point) -> abs(point.x - centerX) + abs(point.y - centerY) }?.first
        hoveredRemovable = hovered?.marker?.takeIf { it.middleClickRemove }?.id
        for ((p, point) in points.sortedByDescending { it.second.distance }) draw(mc, p.marker, point, p === hovered)
    }

    private fun draw(mc: Minecraft, marker: Marker.Display, point: ApolloOverlayRenderer.Point, hovered: Boolean) {
        val size = ApolloMarkers.pinSize(marker, hovered)
        val argb = ApolloMarkers.argb(marker)
        val midY = point.y - size
        for (row in -size..size) {
            val half = size - abs(row)
            GuiElement.fill(point.x - half - 1, midY + row, point.x + half + 2, midY + row + 1, 0xC0000000.toInt())
            if (half > 0) GuiElement.fill(point.x - half + 1, midY + row, point.x + half, midY + row + 1, argb)
        }
        val icon = when (val target = marker.target) {
            is Marker.Target.Item -> target.icon
            is Marker.Target.Block -> target.icon
            else -> null
        }
        if (icon != null && ApolloMarkers.descriptionAsIcon(marker) && (marker.style?.compact != true || hovered)) {
            ApolloHudRenderer.drawIcon(mc, icon, icon.name ?: "", point.x - 8, midY - size - 18)
        } else if (marker.target is Marker.Target.Player || marker.target is Marker.Target.Entity) {
            val initial = ApolloMarkers.targetName(marker.target)?.take(1)?.uppercase()
            if (initial != null) ApolloHudRenderer.text(mc, initial, point.x - mc.textRenderer.getWidth(initial) / 2 + 1, midY - 3, -1)
        }
        val lines = ApolloMarkers.labelLines(marker, hovered, point.distance)
        if (lines.isEmpty()) return
        ApolloOverlayRenderer.drawLines(mc, lines, point.x, point.y + 4 + lines.size * 10 / 2, marker.style?.textShadow ?: true, true)
    }

    // For the rig: whether a removable marker is under the crosshair.
    fun hoveredRemovable(): String? = hoveredRemovable
}
*///?}
