package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentSerialization
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.ClipContext
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.scores.Team as ScoreboardTeam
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
import org.polyfrost.polyplus.mixin.client.apollo.ApolloGameRendererInvoker
*///?}

/**
 * Draws Apollo holograms and team markers on the HUD at the screen position of their world location: holograms as
 * text lines, team markers as a small arrow in the member's colour above their head.
 */
object ApolloOverlayRenderer {
    private const val MAX_DISTANCE = 128.0
    private const val LINE_HEIGHT = 10
    private const val SNEAKING_TAG_DISTANCE = 32.0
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
            val target = memberPosition(mc, member, view.partialTick) ?: continue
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
        // server overrides render in world like vanilla nametags; only the staff mod's tags are HUD text
        if (!staff) return
        val level = mc.level ?: return
        val self = mc.player
        val firstPerson = mc.options.cameraType.isFirstPerson
        for (player in level.players()) {
            if (player == mc.player && firstPerson) continue
            val override = ApolloNametags.override(player.uuid)
            if (override == null && !staff) continue
            if (override?.visibility == Nametag.Visibility.HIDDEN && !staff) continue
            val forced = staff || override?.visibility == Nametag.Visibility.SHOWN
            if (!staff && self != null && player.isInvisibleTo(self)) continue
            if (!forced && hiddenByTeam(mc, player)) continue
            if (!staff && player.isDiscrete && self?.hasLineOfSight(player) != true) continue
            val lines = override?.linesJson?.takeIf { it.isNotEmpty() }?.map(::parse) ?: listOf(player.displayName ?: continue)
            val point = view.project(player.getPosition(view.partialTick).add(0.0, player.bbHeight + 0.5, 0.0)) ?: continue
            if (!staff && point.distance > ApolloServerRules.nametagDistance()) continue
            if (!staff && player.isDiscrete && point.distance > SNEAKING_TAG_DISTANCE) continue
            drawLines(graphics, mc, lines, point.x, point.y - (lines.size - 1) * LINE_HEIGHT / 2, true, true)
        }
    }

    /** Vanilla's scoreboard team rule for nametags. */
    private fun hiddenByTeam(mc: Minecraft, player: Player): Boolean {
        if (player == mc.player) return false
        val team = player.team ?: return false
        val own = mc.player?.team
        return when (team.nameTagVisibility) {
            ScoreboardTeam.Visibility.NEVER -> true
            ScoreboardTeam.Visibility.HIDE_FOR_OTHER_TEAMS -> own != null && !team.isAlliedTo(own)
            ScoreboardTeam.Visibility.HIDE_FOR_OWN_TEAM -> own != null && team.isAlliedTo(own)
            else -> false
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

    private fun memberPosition(mc: Minecraft, member: Team.Member, partialTick: Float): Vec3? {
        val entity = mc.level?.getPlayerByUUID(member.player)
        if (entity != null) return entity.getPosition(partialTick).add(0.0, entity.bbHeight + 0.6, 0.0)
        val location = member.location?.takeIf { ApolloWorld.matches(it.world) } ?: return null
        return Vec3(location.x, location.y + 2.4, location.z)
    }

    internal fun blocked(mc: Minecraft, from: Vec3, to: Vec3): Boolean {
        val player = mc.player ?: return false
        val hit = mc.level?.clip(ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, player)) ?: return false
        return hit.type != HitResult.Type.MISS && hit.location.distanceToSqr(from) < from.distanceToSqr(to) - 0.25
    }

    internal fun drawLines(graphics: Graphics, mc: Minecraft, lines: List<Component>, x: Int, y: Int, shadow: Boolean, background: Boolean) {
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
        val outline = 0xC0000000.toInt()
        // a downward arrow, 9 px wide, drawn as shrinking rows with a 1 px outline
        graphics.fill(x - 4, y - 1, x + 5, y, outline)
        for (row in 0 until 5) {
            val half = 4 - row
            graphics.fill(x - half - 1, y + row, x + half + 2, y + row + 1, outline)
            graphics.fill(x - half, y + row, x + half + 1, y + row + 1, color)
        }
        graphics.fill(x, y + 5, x + 1, y + 6, outline)
    }

    internal class Point(val x: Int, val y: Int, val distance: Double)

    /** The camera this frame: position, orientation and field of view, in GUI-scaled screen space. */
    internal class View(val position: Vec3, val partialTick: Float, yaw: Float, pitch: Float, fov: Double, private val width: Int, private val height: Int) {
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
import net.minecraft.entity.living.player.PlayerEntity
import net.minecraft.scoreboard.team.AbstractTeam
import net.minecraft.text.Text
import net.minecraft.util.math.Vec3d
import org.polyfrost.polyplus.mixin.client.apollo.ApolloGameRendererInvoker
import org.polyfrost.polyplus.server.TextComponents
import org.polyfrost.polyplus.server.apollo.Nametag
import org.polyfrost.polyplus.server.apollo.StaffMod
import org.polyfrost.polyplus.server.apollo.Team
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

// 1.8.9: draws Apollo holograms, X-ray markers, nametags and team markers on the HUD at the screen position of their
// world location, like the newer versions.
object ApolloOverlayRenderer {
    private const val MAX_DISTANCE = 128.0
    private const val LINE_HEIGHT = 10
    private const val SNEAKING_TAG_DISTANCE = 32.0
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
        val holograms = ApolloOverlay.holograms()
        val team = ApolloOverlay.team()
        val staffNametags = ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)
        val ores = ApolloStaffModEffects.ores()
        if (holograms.isEmpty() && team.isEmpty() && ores.isEmpty() && !ApolloNametags.active && !staffNametags) return
        val mc = Minecraft.getInstance()
        if (mc.world == null || hudHidden(mc)) return
        val view = View.capture(mc, tickDelta) ?: return
        for (message in holograms) {
            if (!ApolloWorld.matches(message.location.world)) continue
            val point = view.project(message.location.x, message.location.y, message.location.z) ?: continue
            if (point.distance > MAX_DISTANCE) continue
            if (!message.throughWalls && blocked(mc, view, message.location.x, message.location.y, message.location.z)) continue
            drawLines(mc, message.linesJson.map(::parse), point.x, point.y, message.shadow, message.background)
        }
        // X-ray: a small square in the ore's colour, through walls
        for (ore in ores) {
            val point = view.project(ore.x, ore.y, ore.z) ?: continue
            GuiElement.fill(point.x - 3, point.y - 3, point.x + 3, point.y + 3, 0xA0000000.toInt())
            GuiElement.fill(point.x - 2, point.y - 2, point.x + 2, point.y + 2, ore.argb)
        }
        drawNametags(mc, view, tickDelta)
        val self = mc.player?.uuid
        for (member in team) {
            if (member.player == self) continue
            val target = memberPosition(mc, member, tickDelta) ?: continue
            val point = view.project(target[0], target[1], target[2]) ?: continue
            drawMarker(point.x, point.y, member.markerArgb ?: -1)
        }
    }

    // Nametags PolyPlus draws instead of vanilla: the server's replacement lines (or the player's name when it only
    // forced visibility), and with the staff Nametags mod every player's name, through walls and at any distance.
    private fun drawNametags(mc: Minecraft, view: View, tickDelta: Float) {
        val staff = ApolloStaffMods.isEnabled(StaffMod.Mod.NAMETAGS)
        // server overrides render in world like vanilla nametags; only the staff mod's tags are HUD text
        if (!staff) return
        val world = mc.world ?: return
        val self = mc.player
        val firstPerson = mc.options.perspective == 0
        for (player in world.players.toList()) {
            if (player == mc.player && firstPerson) continue
            val override = ApolloNametags.override(player.uuid)
            if (override == null && !staff) continue
            if (override?.visibility == Nametag.Visibility.HIDDEN && !staff) continue
            val forced = staff || override?.visibility == Nametag.Visibility.SHOWN
            if (!staff && self != null && player.isInvisibleTo(self)) continue
            if (!forced && hiddenByTeam(mc, player)) continue
            if (!staff && player.isSneaking && self?.canSee(player) != true) continue
            val lines = override?.linesJson?.takeIf { it.isNotEmpty() }?.map(::parse) ?: listOf(player.displayName.formattedString)
            val point = view.project(lerp(player.lastX, player.x, tickDelta), lerp(player.lastY, player.y, tickDelta) + player.height + 0.5,
                lerp(player.lastZ, player.z, tickDelta)) ?: continue
            if (!staff && point.distance > ApolloServerRules.nametagDistance()) continue
            if (!staff && player.isSneaking && point.distance > SNEAKING_TAG_DISTANCE) continue
            drawLines(mc, lines, point.x, point.y - (lines.size - 1) * LINE_HEIGHT / 2, true, true)
        }
    }

    // Vanilla's scoreboard team rule for nametags.
    private fun hiddenByTeam(mc: Minecraft, player: PlayerEntity): Boolean {
        if (player == mc.player) return false
        val team = player.scoreboardTeam ?: return false
        val own = mc.player?.scoreboardTeam
        return when (team.nameTagVisibility) {
            AbstractTeam.Visibility.NEVER -> true
            AbstractTeam.Visibility.HIDE_FOR_OTHER_TEAMS -> own != null && !team.isAlliedTo(own)
            AbstractTeam.Visibility.HIDE_FOR_OWN_TEAM -> own != null && team.isAlliedTo(own)
            else -> false
        }
    }

    // F1: the vanilla HUD is hidden, so the Apollo HUD pieces are too.
    fun hudHidden(mc: Minecraft): Boolean = mc.options.hideGui

    private fun memberPosition(mc: Minecraft, member: Team.Member, tickDelta: Float): DoubleArray? {
        val entity = mc.world?.getPlayer(member.player)
        if (entity != null) {
            return doubleArrayOf(lerp(entity.lastX, entity.x, tickDelta), lerp(entity.lastY, entity.y, tickDelta) + entity.height + 0.6,
                lerp(entity.lastZ, entity.z, tickDelta))
        }
        val location = member.location?.takeIf { ApolloWorld.matches(it.world) } ?: return null
        return doubleArrayOf(location.x, location.y + 2.4, location.z)
    }

    internal fun blocked(mc: Minecraft, view: View, x: Double, y: Double, z: Double): Boolean {
        val world = mc.world ?: return false
        val hit = world.rayTrace(Vec3d(view.x, view.y, view.z), Vec3d(x, y, z), false, true, false) ?: return false
        val pos = hit.facePos ?: return false
        val dx = pos.x - view.x
        val dy = pos.y - view.y
        val dz = pos.z - view.z
        val tx = x - view.x
        val ty = y - view.y
        val tz = z - view.z
        return dx * dx + dy * dy + dz * dz < tx * tx + ty * ty + tz * tz - 0.25
    }

    internal fun drawLines(mc: Minecraft, lines: List<String>, x: Int, y: Int, shadow: Boolean, background: Boolean) {
        val font = mc.textRenderer
        var top = y - lines.size * LINE_HEIGHT / 2
        for (line in lines) {
            val width = font.getWidth(line)
            val left = x - width / 2
            if (background) GuiElement.fill(left - 2, top - 1, left + width + 2, top + LINE_HEIGHT - 1, 0x40000000)
            if (shadow) font.drawWithShadow(line, left.toFloat(), top.toFloat(), -1) else font.draw(line, left, top, -1)
            top += LINE_HEIGHT
        }
    }

    private fun drawMarker(x: Int, y: Int, argb: Int) {
        val color = argb or 0xFF000000.toInt()
        val outline = 0xC0000000.toInt()
        // a downward arrow, 9 px wide, drawn as shrinking rows with a 1 px outline
        GuiElement.fill(x - 4, y - 1, x + 5, y, outline)
        for (row in 0 until 5) {
            val half = 4 - row
            GuiElement.fill(x - half - 1, y + row, x + half + 2, y + row + 1, outline)
            GuiElement.fill(x - half, y + row, x + half + 1, y + row + 1, color)
        }
        GuiElement.fill(x, y + 5, x + 1, y + 6, outline)
    }

    private fun lerp(from: Double, to: Double, delta: Float) = from + (to - from) * delta

    internal class Point(val x: Int, val y: Int, val distance: Double)

    // The camera this frame: position, orientation and field of view, in GUI-scaled screen space.
    internal class View(val x: Double, val y: Double, val z: Double, yaw: Float, pitch: Float, fov: Double, private val width: Int, private val height: Int) {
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
            return Point(sx.toInt(), sy.toInt(), sqrt(dx * dx + dy * dy + dz * dz))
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
