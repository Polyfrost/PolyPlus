package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.world.phys.Vec3
import org.polyfrost.polyplus.server.TextComponents
import org.polyfrost.polyplus.server.apollo.StaffMod
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor as Graphics
//?} else {
/*import net.minecraft.client.gui.GuiGraphics as Graphics
import org.polyfrost.polyplus.mixin.client.apollo.ApolloGameRendererInvoker
*///?}

/**
 * Apollo text parsing shared by the Apollo pieces, Apollo markers ([ApolloMarkerRenderer]), and the staff Nametags
 * mod's tags, which show every player's name on the HUD through walls and at any distance. Holograms, team markers and
 * X-ray ores are drawn in the world by [ApolloWorldRenderer].
 */
object ApolloOverlayRenderer {
    private const val LINE_HEIGHT = 10
    private const val MAX_PARSED = 1024

    private val parsed = ConcurrentHashMap<String, Component>()

    /** Adventure/Minecraft JSON text to a component; plain text if the JSON can't be read. */
    fun parse(json: String): Component {
        parsed[json]?.let { return it }
        val decoded = if (TextComponents.nestsDeeperThan(json, TextComponents.MAX_COMPONENT_DEPTH)) {
            null
        } else {
            runCatching { ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElse(null) }.getOrNull()
        }
        val component = decoded ?: Component.literal(TextComponents.toPlainText(json))
        if (parsed.size > MAX_PARSED) parsed.clear()
        parsed[json] = component
        return component
    }

    @JvmStatic
    fun render(graphics: Graphics) {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return
        if (hudHidden(mc)) {
            ApolloMarkerRenderer.clearHover()
            return
        }
        val view = View.capture(mc)
        ApolloMarkerRenderer.render(graphics, view.partialTick)
        if (!ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)) return
        val firstPerson = mc.options.cameraType.isFirstPerson
        for (player in level.players()) {
            if (player == mc.player && firstPerson) continue
            val override = ApolloNametags.override(player.uuid)
            val lines = override?.linesJson?.takeIf { it.isNotEmpty() }?.map(::parse) ?: listOf(player.displayName ?: continue)
            val point = view.project(player.getPosition(view.partialTick).add(0.0, player.bbHeight + 0.5, 0.0)) ?: continue
            drawLines(graphics, mc, lines, point.x, point.y - (lines.size - 1) * LINE_HEIGHT / 2)
        }
    }

    /** F1: the vanilla HUD is hidden, so the Apollo HUD pieces are too. */
    fun hudHidden(mc: Minecraft): Boolean {
        //? if >= 26.2 {
        return mc.gui.hud.isHidden
        //?} else {
        /*return mc.options.hideGui
        *///?}
    }

    private fun drawLines(graphics: Graphics, mc: Minecraft, lines: List<Component>, x: Int, y: Int) {
        val font = mc.font
        var top = y - lines.size * LINE_HEIGHT / 2
        for (line in lines) {
            val width = font.width(line)
            val left = x - width / 2
            graphics.fill(left - 2, top - 1, left + width + 2, top + LINE_HEIGHT - 1, 0x40000000)
            //? if >= 26.1 {
            graphics.text(font, line, left, top, -1, true)
            //?} else {
            /*graphics.drawString(font, line, left, top, -1, true)
            *///?}
            top += LINE_HEIGHT
        }
    }

    private class Point(val x: Int, val y: Int)

    /** The camera this frame: position, orientation and field of view, in GUI-scaled screen space. */
    private class View(val position: Vec3, val partialTick: Float, yaw: Float, pitch: Float, fov: Double, private val width: Int, private val height: Int) {
        private val forward: Vec3
        private val right: Vec3
        private val up: Vec3
        private val scale = height / 2.0 / tan(Math.toRadians(fov) / 2)

        init {
            val y = Math.toRadians(yaw.toDouble())
            val p = Math.toRadians(pitch.toDouble())
            forward = Vec3(-sin(y) * cos(p), -sin(p), cos(y) * cos(p))
            right = Vec3(-cos(y), 0.0, -sin(y))
            up = right.cross(forward)
        }

        fun project(target: Vec3): Point? {
            val relative = target.subtract(position)
            val depth = relative.dot(forward)
            if (depth < 0.1) return null
            val sx = width / 2.0 + relative.dot(right) / depth * scale
            val sy = height / 2.0 - relative.dot(up) / depth * scale
            if (sx < -50 || sx > width + 50 || sy < -50 || sy > height + 50) return null
            return Point(sx.toInt(), sy.toInt())
        }

        companion object {
            fun capture(mc: Minecraft): View {
                //? if >= 26.2 {
                val camera = mc.gameRenderer.mainCamera()
                //?} else {
                /*val camera = mc.gameRenderer.mainCamera
                *///?}
                //? if >= 1.21.11 {
                val position = camera.position()
                val yaw = camera.yRot()
                val pitch = camera.xRot()
                //?} else {
                /*val position = camera.getPosition()
                val yaw = camera.getYRot()
                val pitch = camera.getXRot()
                *///?}
                //? if >= 1.21.11 {
                val partialTick = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
                //?} else {
                /*val partialTick = mc.timer.getGameTimeDeltaPartialTick(true)
                *///?}
                //? if >= 26.1 {
                val fov = camera.fov.toDouble()
                //?} else {
                /*val fov = (mc.gameRenderer as ApolloGameRendererInvoker).`polyplus$getFov`(camera, partialTick, true).toDouble()
                *///?}
                val window = mc.window
                return View(position, partialTick, yaw, pitch, fov, window.guiScaledWidth, window.guiScaledHeight)
            }
        }
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.render.Camera
import net.minecraft.client.render.Window
import net.minecraft.entity.Entity
import net.minecraft.text.Text
import org.polyfrost.polyplus.mixin.client.apollo.ApolloGameRendererInvoker
import org.polyfrost.polyplus.server.TextComponents
import org.polyfrost.polyplus.server.apollo.StaffMod
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

// 1.8.9: Apollo text parsing, markers and the staff Nametags mod's tags on the HUD, like the newer versions.
// Holograms, team markers and X-ray ores are drawn in the world by ApolloWorldRenderer.
object ApolloOverlayRenderer {
    private const val LINE_HEIGHT = 10
    private const val MAX_PARSED = 1024

    private val parsed = ConcurrentHashMap<String, String>()

    // Adventure/Minecraft JSON text to formatted text; plain text if the JSON can't be read.
    fun parse(json: String): String {
        parsed[json]?.let { return it }
        val text = if (TextComponents.nestsDeeperThan(json, TextComponents.MAX_COMPONENT_DEPTH)) {
            TextComponents.toPlainText(json)
        } else {
            runCatching { Text.Serializer.fromJson(json)?.formattedString }.getOrNull() ?: TextComponents.toPlainText(json)
        }
        if (parsed.size > MAX_PARSED) parsed.clear()
        parsed[json] = text
        return text
    }

    @JvmStatic
    fun render(tickDelta: Float) {
        val mc = Minecraft.getInstance()
        val world = mc.world ?: return
        if (hudHidden(mc)) {
            ApolloMarkerRenderer.clearHover()
            return
        }
        ApolloMarkerRenderer.render(null, tickDelta)
        if (!ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)) return
        val view = View.capture(mc, tickDelta) ?: return
        val firstPerson = mc.options.perspective == 0
        for (player in world.players.toList()) {
            if (player == mc.player && firstPerson) continue
            val override = ApolloNametags.override(player.uuid)
            val lines = override?.linesJson?.takeIf { it.isNotEmpty() }?.map(::parse) ?: listOf(player.displayName.formattedString)
            val point = view.project(lerp(player.lastX, player.x, tickDelta), lerp(player.lastY, player.y, tickDelta) + player.height + 0.5,
                lerp(player.lastZ, player.z, tickDelta)) ?: continue
            drawLines(mc, lines, point.x, point.y - (lines.size - 1) * LINE_HEIGHT / 2)
        }
    }

    // F1: the vanilla HUD is hidden, so the Apollo HUD pieces are too.
    fun hudHidden(mc: Minecraft): Boolean = mc.options.hideGui

    private fun drawLines(mc: Minecraft, lines: List<String>, x: Int, y: Int) {
        val font = mc.textRenderer
        var top = y - lines.size * LINE_HEIGHT / 2
        for (line in lines) {
            val width = font.getWidth(line)
            val left = x - width / 2
            GuiElement.fill(left - 2, top - 1, left + width + 2, top + LINE_HEIGHT - 1, 0x40000000)
            font.drawWithShadow(line, left.toFloat(), top.toFloat(), -1)
            top += LINE_HEIGHT
        }
    }

    private fun lerp(from: Double, to: Double, delta: Float) = from + (to - from) * delta

    private class Point(val x: Int, val y: Int)

    // The camera this frame: position, orientation and field of view, in GUI-scaled screen space.
    private class View(val x: Double, val y: Double, val z: Double, yaw: Float, pitch: Float, fov: Double, private val width: Int, private val height: Int) {
        private val fx: Double
        private val fy: Double
        private val fz: Double
        private val rx: Double
        private val rz: Double
        private val ux: Double
        private val uy: Double
        private val uz: Double
        private val scale = height / 2.0 / tan(Math.toRadians(fov) / 2)

        init {
            val yr = Math.toRadians(yaw.toDouble())
            val pr = Math.toRadians(pitch.toDouble())
            fx = -sin(yr) * cos(pr)
            fy = -sin(pr)
            fz = cos(yr) * cos(pr)
            rx = -cos(yr)
            rz = -sin(yr)
            // up = right x forward (right has no y part)
            ux = -rz * fy
            uy = rz * fx - rx * fz
            uz = rx * fy
        }

        fun project(tx: Double, ty: Double, tz: Double): Point? {
            val dx = tx - x
            val dy = ty - y
            val dz = tz - z
            val depth = dx * fx + dy * fy + dz * fz
            if (depth < 0.1) return null
            val sx = width / 2.0 + (dx * rx + dz * rz) / depth * scale
            val sy = height / 2.0 - (dx * ux + dy * uy + dz * uz) / depth * scale
            if (sx < -50 || sx > width + 50 || sy < -50 || sy > height + 50) return null
            return Point(sx.toInt(), sy.toInt())
        }

        companion object {
            fun capture(mc: Minecraft, tickDelta: Float): View? {
                val camera: Entity = mc.camera ?: return null
                // 1.8.9 keeps the camera's offset from the entity's interpolated feet from the last world frame
                val offset = Camera.offset()
                val x = camera.lastX + (camera.x - camera.lastX) * tickDelta + offset.x
                val y = camera.lastY + (camera.y - camera.lastY) * tickDelta + offset.y
                val z = camera.lastZ + (camera.z - camera.lastZ) * tickDelta + offset.z
                var yaw = camera.lastYaw + (camera.yaw - camera.lastYaw) * tickDelta
                var pitch = camera.lastPitch + (camera.pitch - camera.lastPitch) * tickDelta
                if (mc.options.perspective == 2) {
                    yaw += 180f
                    pitch = -pitch
                }
                val fov = (mc.gameRenderer as ApolloGameRendererInvoker).`polyplus$getFov`(tickDelta, true).toDouble()
                val window = Window(mc)
                return View(x, y, z, yaw, pitch, fov, window.scaledWidth.toInt(), window.scaledHeight.toInt())
            }
        }
    }
}
*///?}
