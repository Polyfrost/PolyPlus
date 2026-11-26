package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import org.polyfrost.polyplus.server.TextComponents
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Nametag
import org.polyfrost.polyplus.server.apollo.StaffMod
import org.polyfrost.polyplus.server.apollo.Team
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor as Graphics
//?} else {
/*import net.minecraft.client.gui.GuiGraphics as Graphics
*///?}

/**
 * Draws Apollo holograms and team markers on the HUD at the screen position of their world location: holograms as
 * text lines, team markers as a small arrow in the member's colour above their head.
 */
object ApolloOverlayRenderer {
    private const val MAX_DISTANCE = 128.0
    private const val LINE_HEIGHT = 10
    private const val MAX_PARSED = 1024

    private val parsed = ConcurrentHashMap<String, Component>()

    /** Adventure/Minecraft JSON text to a component; plain text if the JSON can't be read. */
    fun parse(json: String): Component {
        parsed[json]?.let { return it }
        val component = runCatching {
            ComponentSerialization.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseString(json)).result().orElse(null)
        }.getOrNull() ?: Component.literal(TextComponents.toPlainText(json))
        if (parsed.size > MAX_PARSED) parsed.clear()
        parsed[json] = component
        return component
    }

    @JvmStatic
    fun render(graphics: Graphics) {
        val holograms = ApolloOverlay.holograms()
        val team = ApolloOverlay.team()
        val staffNametags = ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)
        val ores = ApolloStaffModEffects.ores()
        if (holograms.isEmpty() && team.isEmpty() && ores.isEmpty() && !ApolloNametags.active && !staffNametags) return
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return
        if (hudHidden(mc)) return
        val view = View.capture(mc) ?: return
        for (message in holograms) {
            if (!ApolloWorld.matches(message.location.world)) continue
            val target = Vec3(message.location.x, message.location.y, message.location.z)
            val point = view.project(target) ?: continue
            if (point.distance > MAX_DISTANCE) continue
            if (!message.throughWalls && blocked(mc, view.position, target)) continue
            drawLines(graphics, mc, message.linesJson.map(::parse), point.x, point.y, message.shadow, message.background)
        }
        // X-ray: a small square in the ore's colour, through walls
        for (ore in ores) {
            val point = view.project(Vec3(ore.x, ore.y, ore.z)) ?: continue
            graphics.fill(point.x - 3, point.y - 3, point.x + 3, point.y + 3, 0xA0000000.toInt())
            graphics.fill(point.x - 2, point.y - 2, point.x + 2, point.y + 2, ore.argb)
        }
        drawNametags(graphics, mc, view)
        val self = mc.player?.uuid
        for (member in team) {
            if (member.player == self) continue
            val target = memberPosition(mc, member) ?: continue
            val point = view.project(target) ?: continue
            drawMarker(graphics, point.x, point.y, member.markerArgb ?: -1)
        }
    }

    /**
     * Nametags PolyPlus draws instead of vanilla: the server's replacement lines (or the player's name when it only
     * forced visibility), and with the staff Nametags mod every player's name, through walls and at any distance.
     */
    private fun drawNametags(graphics: Graphics, mc: Minecraft, view: View) {
        val staff = ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)
        if (!staff && !ApolloNametags.active) return
        val level = mc.level ?: return
        val firstPerson = mc.options.cameraType.isFirstPerson
        for (player in level.players()) {
            if (player == mc.player && firstPerson) continue
            val override = ApolloNametags.override(player.uuid)
            if (override == null && !staff) continue
            if (override?.visibility == Nametag.Visibility.HIDDEN && !staff) continue
            val forced = staff || override?.visibility == Nametag.Visibility.SHOWN
            if (!forced && (player.isInvisible || player.isDiscrete)) continue
            val lines = override?.linesJson?.takeIf { it.isNotEmpty() }?.map(::parse) ?: listOf(player.displayName ?: continue)
            val point = view.project(Vec3(player.x, player.y + player.bbHeight + 0.5, player.z)) ?: continue
            if (!staff && point.distance > ApolloServerRules.nametagDistance()) continue
            drawLines(graphics, mc, lines, point.x, point.y - (lines.size - 1) * LINE_HEIGHT / 2, true, true)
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

    private fun memberPosition(mc: Minecraft, member: Team.Member): Vec3? {
        val entity = mc.level?.getPlayerByUUID(member.player)
        if (entity != null) return Vec3(entity.x, entity.y + entity.bbHeight + 0.6, entity.z)
        val location = member.location ?: return null
        return Vec3(location.x, location.y + 2.4, location.z)
    }

    private fun blocked(mc: Minecraft, from: Vec3, to: Vec3): Boolean {
        val player = mc.player ?: return false
        val hit = mc.level?.clip(ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)) ?: return false
        return hit.type != HitResult.Type.MISS && hit.location.distanceToSqr(from) < from.distanceToSqr(to) - 0.25
    }

    private fun drawLines(graphics: Graphics, mc: Minecraft, lines: List<Component>, x: Int, y: Int, shadow: Boolean, background: Boolean) {
        val font = mc.font
        var top = y - lines.size * LINE_HEIGHT / 2
        for (line in lines) {
            val width = font.width(line)
            val left = x - width / 2
            if (background) graphics.fill(left - 2, top - 1, left + width + 2, top + LINE_HEIGHT - 1, 0x40000000)
            //? if >= 26.1 {
            graphics.text(font, line, left, top, -1, shadow)
            //?} else {
            /*graphics.drawString(font, line, left, top, -1, shadow)
            *///?}
            top += LINE_HEIGHT
        }
    }

    private fun drawMarker(graphics: Graphics, x: Int, y: Int, argb: Int) {
        val color = argb or 0xFF000000.toInt()
        // a downward arrow, 9 px wide, drawn as shrinking rows
        for (row in 0 until 5) {
            val half = 4 - row
            graphics.fill(x - half - 1, y + row - 1, x + half + 2, y + row, 0xC0000000.toInt())
            graphics.fill(x - half, y + row, x + half + 1, y + row + 1, color)
        }
    }

    private class Point(val x: Int, val y: Int, val distance: Double)

    /** The camera this frame: position, orientation and field of view, in GUI-scaled screen space. */
    private class View(val position: Vec3, yaw: Float, pitch: Float, fov: Double, private val width: Int, private val height: Int) {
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
            return Point(sx.toInt(), sy.toInt(), relative.length())
        }

        companion object {
            fun capture(mc: Minecraft): View? {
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
                //? if >= 26.1 {
                val fov = camera.fov.toDouble()
                //?} else {
                /*val fov = mc.options.fov().get().toDouble()
                *///?}
                val window = mc.window
                return View(position, yaw, pitch, fov, window.guiScaledWidth, window.guiScaledHeight)
            }
        }
    }
}
//?}
