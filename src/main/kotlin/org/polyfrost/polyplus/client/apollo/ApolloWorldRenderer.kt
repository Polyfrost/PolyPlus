package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.network.chat.Component
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Team
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.sqrt

//? if >= 26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector as TextTarget
//?} elif >= 1.21.11 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector as TextTarget
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.MultiBufferSource as TextTarget
*///?}

/**
 * Draws the Apollo pieces that live in the world (holograms, team markers and X-ray ores) as billboards through
 * vanilla's text-in-world path, like nametags and text displays, sized and placed like Lunar's: holograms keep their
 * world size and are depth-tested unless the server says through walls; team markers and ores show through walls.
 */
object ApolloWorldRenderer {
    private const val FULL_BRIGHT = 0xF000F0
    private const val HOLOGRAM_BACKGROUND = 0x40000000

    // with pullIn, billboards past this are pulled in and shrunk alike: they look the same but stay inside the far
    // plane at low render distances. Only for ones drawn through walls, since pulling in skips the depth test's walls.
    @PublishedApi
    internal const val DRAW_DISTANCE = 32.0
    private const val ORE_SCALE = 0.06f
    private const val TEAM_MARKER_HEIGHT = 3.0
    private const val UNLOADED_TEXT = 0x78FFFFFF
    private const val LOOKING_AT = 0.99

    private class ParsedHologram(val message: Hologram.Display, val lines: List<FormattedCharSequence>, val widths: IntArray)

    private val holograms = ConcurrentHashMap<String, ParsedHologram>()

    /** The camera this frame, for billboards and for what the crosshair is on, and what to draw them with. */
    internal class Frame(
        val camera: Vec3,
        val rotation: Quaternionf,
        private val forward: Vector3f,
        val partialTick: Float,
        val pose: PoseStack,
        val target: TextTarget,
    ) {
        /** How far ahead of the camera an offset from the eye is. */
        fun depth(dx: Double, dy: Double, dz: Double) = dx * forward.x + dy * forward.y + dz * forward.z
    }

    fun initialize() {
        // 1.21.11: vanilla flushes entity submissions once, before AFTER_ENTITIES; later ones would wait for the hand pass
        //? if >= 26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            render(context.poseStack(), context.submitNodeCollector())
        }
        //?} elif >= 1.21.11 {
        /*WorldRenderEvents.BEFORE_ENTITIES.register { context ->
            render(context.matrices(), context.commandQueue())
        }
        *///?} else {
        /*WorldRenderEvents.AFTER_ENTITIES.register { context ->
            render(context.matrixStack() ?: return@register, context.consumers() ?: return@register)
        }
        *///?}
    }

    private fun frame(pose: PoseStack, target: TextTarget): Frame {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        val camera = mc.gameRenderer.mainCamera()
        //?} else {
        /*val camera = mc.gameRenderer.mainCamera
        *///?}
        //? if >= 1.21.11 {
        val position = camera.position()
        //?} else {
        /*val position = camera.getPosition()
        *///?}
        //? if >= 1.21.4 {
        val partialTick = mc.deltaTracker.getGameTimeDeltaPartialTick(true)
        //?} else {
        /*val partialTick = mc.timer.getGameTimeDeltaPartialTick(true)
        *///?}
        val rotation = Quaternionf(camera.rotation())
        return Frame(position, rotation, rotation.transform(Vector3f(0f, 0f, -1f)), partialTick, pose, target)
    }

    private fun render(pose: PoseStack, target: TextTarget) {
        val mc = Minecraft.getInstance()
        if (mc.level == null || ApolloOverlayRenderer.hudHidden(mc)) return
        val ores = ApolloStaffModEffects.ores()
        val showHolograms = PolyPlusConfig.apolloHolograms && ApolloOverlay.hologramCount() > 0
        val team = if (PolyPlusConfig.apolloTeamMarkers) ApolloOverlay.team() else emptyList()
        if (!showHolograms && team.isEmpty() && ores.isEmpty()) return
        val frame = frame(pose, target)
        if (showHolograms) renderHolograms(mc, frame)
        if (team.isNotEmpty()) renderTeam(mc, frame, team)
        if (ores.isNotEmpty()) renderOres(mc, frame, ores)
    }

    private fun renderHolograms(mc: Minecraft, frame: Frame) {
        val shown = ApolloOverlay.holograms()
        if (holograms.size > shown.size) holograms.keys.retainAll(shown.mapTo(HashSet()) { it.id })
        for (message in shown) {
            val parsed = parsed(mc, message)
            val background = if (message.background) HOLOGRAM_BACKGROUND else 0
            val location = message.location
            for (i in parsed.lines.indices) {
                val y = location.y + ApolloOverlay.hologramLineY(i, parsed.lines.size)
                billboard(frame, location.x, y, location.z, ApolloOverlay.HOLOGRAM_SCALE, message.throughWalls) {
                    text(frame, parsed.lines[i], -parsed.widths[i] / 2f, 0f, -1, message.shadow, message.throughWalls, background)
                }
            }
        }
    }

    private fun parsed(mc: Minecraft, message: Hologram.Display): ParsedHologram {
        holograms[message.id]?.takeIf { it.message === message }?.let { return it }
        val lines = message.linesJson.map { ApolloOverlayRenderer.parse(it).visualOrderText }
        val parsed = ParsedHologram(message, lines, IntArray(lines.size) { mc.font.width(lines[it]) })
        holograms[message.id] = parsed
        return parsed
    }

    private fun teamMarkerArgb(serverArgb: Int?): Int {
        val rgb = if (PolyPlusConfig.apolloTeamMarkerCustomColor) PolyPlusConfig.apolloTeamMarkerColor.argb else serverArgb ?: -1
        val alpha = (PolyPlusConfig.apolloTeamMarkerOpacity.coerceIn(10f, 100f) * 2.55f).toInt()
        return (rgb and 0xFFFFFF) or (alpha shl 24)
    }

    private fun renderTeam(mc: Minecraft, frame: Frame, team: List<Team.Member>) {
        val self = mc.player?.uuid
        val now = System.currentTimeMillis()
        for (member in team) {
            if (member.player == self) continue
            val entity = mc.level?.getPlayerByUUID(member.player)
            val feet = entity?.getPosition(frame.partialTick)
                ?: ApolloOverlay.memberLocation(member.player, now)?.takeIf { ApolloWorld.matches(it.world) }?.let { Vec3(it.x, it.y, it.z) }
                ?: continue
            val dx = feet.x - frame.camera.x
            val dy = feet.y - frame.camera.y
            val dz = feet.z - frame.camera.z
            val distance = sqrt(dx * dx + dy * dy + dz * dz)
            val color = teamMarkerArgb(member.markerArgb)
            billboard(frame, feet.x, feet.y + TEAM_MARKER_HEIGHT, feet.z, ApolloOverlay.teamScale(distance) * (PolyPlusConfig.apolloTeamMarkerSize / 100f), true) {
                arrow(color)
            val color = (member.markerArgb ?: -1) and 0xFFFFFF or TEAM_MARKER_ALPHA
            billboard(frame, feet.x, feet.y + TEAM_MARKER_HEIGHT, feet.z, ApolloOverlay.teamScale(distance), true) {
                arrow(frame, color)
                if (entity == null) {
                    val label = "(${distance.toInt()}m)"
                    text(frame, label, -width(label) / 2f, 10f, UNLOADED_TEXT, true, true, 0)
                    val above = dy + TEAM_MARKER_HEIGHT
                    val looked = frame.depth(dx, above, dz) > LOOKING_AT * sqrt(dx * dx + above * above + dz * dz)
                    val name = member.nameJson?.takeIf { looked }?.let(ApolloOverlayRenderer::parse)
                    if (name != null) text(frame, name.visualOrderText, -mc.font.width(name) / 2f, 20f, UNLOADED_TEXT, true, true, 0)
                }
            }
        }
    }

    /** Lunar's team marker: a chevron of two bars, in its own pixels. */
    private fun arrow(frame: Frame, argb: Int) {
        val pose = frame.pose
        pose.pushPose()
        pose.scale(0.5f, 0.5f, 1f)
        rotate(pose, 45f)
        pose.translate(12f, 0f, 0f)
        rotate(pose, -90f)
        rect(frame, -6f, -12f, 6f, -8f, argb)
        rotate(pose, -90f)
        pose.translate(15f, 6f, 0f)
        rect(frame, -3f, -12f, 5f, -8f, argb)
        pose.popPose()
    }

    private fun rotate(pose: PoseStack, degrees: Float) {
        val rotation = Quaternionf().rotateZ(Math.toRadians(degrees.toDouble()).toFloat())
        //? if >= 26.3 {
        pose.rotate(rotation)
        //?} else {
        /*pose.mulPose(rotation)
        *///?}
    }

    // vanilla gives text a background from (x - 1, y - 1) to (x + width + 1, y + 9), even with no text; stretched over
    // the rectangle, it draws a see-through coloured quad on every version without a render type of its own
    private fun rect(frame: Frame, x0: Float, y0: Float, x1: Float, y1: Float, argb: Int) {
        val pose = frame.pose
        val sx = (x1 - x0) / 2f
        val sy = (y1 - y0) / 10f
        pose.pushPose()
        pose.translate(x0 + sx, y0 + sy, 0f)
        pose.scale(sx, sy, 1f)
        text(frame, FormattedCharSequence.EMPTY, 0f, 0f, 0, false, true, argb)
        pose.popPose()
    }

    private fun renderOres(mc: Minecraft, frame: Frame, ores: List<ApolloStaffModEffects.Ore>) {
        val square = Component.literal("\u25A0").visualOrderText
        val half = mc.font.width(square) / 2f
        for (ore in ores) {
            billboard(frame, ore.x, ore.y, ore.z, ORE_SCALE, true) {
                text(frame, square, -half, -4f, ore.argb, false, true, 0)
            }
        }
    }

    /** Runs [draw] in a camera-facing plane at the spot, in text pixels ([scale] world units each, y down), like nametags. */
    internal inline fun billboard(frame: Frame, x: Double, y: Double, z: Double, scale: Float, pullIn: Boolean, draw: () -> Unit) {
        val dx = x - frame.camera.x
        val dy = y - frame.camera.y
        val dz = z - frame.camera.z
        val pull = if (pullIn) minOf(1.0, DRAW_DISTANCE / Math.sqrt(dx * dx + dy * dy + dz * dz)) else 1.0
        val pose = frame.pose
        pose.pushPose()
        pose.translate(dx * pull, dy * pull, dz * pull)
        //? if >= 26.3 {
        pose.rotate(frame.rotation)
        //?} else {
        /*pose.mulPose(frame.rotation)
        *///?}
        val size = scale * pull.toFloat()
        pose.scale(size, -size, size)
        draw()
        pose.popPose()
    }

    internal fun width(text: String) = Minecraft.getInstance().font.width(text)

    internal fun text(frame: Frame, text: String, x: Float, y: Float, color: Int, shadow: Boolean, seeThrough: Boolean, background: Int) =
        text(frame, Component.literal(text).visualOrderText, x, y, color, shadow, seeThrough, background)

    internal fun text(frame: Frame, text: FormattedCharSequence, x: Float, y: Float, color: Int, shadow: Boolean, seeThrough: Boolean, background: Int) {
        val mode = if (seeThrough) Font.DisplayMode.SEE_THROUGH else Font.DisplayMode.NORMAL
        //? if >= 1.21.11 {
        frame.target.submitText(frame.pose, x, y, text, shadow, mode, FULL_BRIGHT, color, background, 0)
        //?} else {
        /*Minecraft.getInstance().font.drawInBatch(text, x, y, color, shadow, frame.pose.last().pose(), frame.target, mode, background, FULL_BRIGHT)
        *///?}
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.Camera
import com.mojang.blaze3d.platform.GlStateManager
import org.lwjgl.opengl.GL11
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Team
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// 1.8.9: the Apollo pieces that live in the world (holograms, team markers and X-ray ores) as billboards drawn like
// vanilla's nametags, like the newer versions. Called after the world border, like Apollo borders.
object ApolloWorldRenderer {
    const val LINE_HEIGHT = 10
    private const val HOLOGRAM_BACKGROUND = 0x40000000

    // with pullIn, billboards past this are pulled in and shrunk alike: they look the same but stay inside the far
    // plane at low render distances. Only for ones drawn through walls, since pulling in skips the depth test's walls.
    @PublishedApi
    internal const val DRAW_DISTANCE = 32.0
    private const val ORE_SCALE = 0.06f
    private const val TEAM_MARKER_HEIGHT = 3.0
    private const val UNLOADED_TEXT = 0x78FFFFFF
    private const val LOOKING_AT = 0.99

    private class ParsedHologram(val message: Hologram.Display, val lines: List<String>, val widths: IntArray)

    private val holograms = ConcurrentHashMap<String, ParsedHologram>()

    // The camera this frame: the GL origin (the camera entity's interpolated feet), the eye, and the view angles.
    internal class Frame(
        val originX: Double, val originY: Double, val originZ: Double,
        val eyeX: Double, val eyeY: Double, val eyeZ: Double,
        val yaw: Float, val pitch: Float, val partialTick: Float,
    ) {
        private val fx: Double
        private val fy: Double
        private val fz: Double

        init {
            val yr = Math.toRadians(yaw.toDouble())
            val pr = Math.toRadians(pitch.toDouble())
            fx = -sin(yr) * cos(pr)
            fy = -sin(pr)
            fz = cos(yr) * cos(pr)
        }

        fun depth(dx: Double, dy: Double, dz: Double) = dx * fx + dy * fy + dz * fz
    }

    fun initialize() {
    }

    @JvmStatic
    fun render(tickDelta: Float) {
        val mc = Minecraft.getInstance()
        if (mc.level == null || ApolloOverlayRenderer.hudHidden(mc)) return
        val ores = ApolloStaffModEffects.ores()
        val showHolograms = PolyPlusConfig.apolloHolograms && ApolloOverlay.hologramCount() > 0
        val team = if (PolyPlusConfig.apolloTeamMarkers) ApolloOverlay.team() else emptyList()
        if (!showHolograms && team.isEmpty() && ores.isEmpty()) return
        val dispatcher = mc.entityRenderDispatcher
        val offset = Camera.offset()
        val front = mc.options.perspective == 2
        val frame = Frame(
            dispatcher.cameraX, dispatcher.cameraY, dispatcher.cameraZ,
            dispatcher.cameraX + offset.x, dispatcher.cameraY + offset.y, dispatcher.cameraZ + offset.z,
            dispatcher.cameraYaw, if (front) -dispatcher.cameraPitch else dispatcher.cameraPitch, tickDelta,
        )
        GlStateManager.disableLighting()
        // pulled-in overlays sit at 32 blocks, where fog fully covers them at two-chunk render distance
        val fog = GL11.glIsEnabled(GL11.GL_FOG)
        GlStateManager.disableFog()
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.enableTexture()
        GL11.glNormal3f(0f, 1f, 0f)
        if (showHolograms) renderHolograms(mc, frame)
        if (team.isNotEmpty()) renderTeam(mc, frame, team)
        if (ores.isNotEmpty()) renderOres(mc, frame, ores)
        GlStateManager.enableDepthTest()
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        if (fog) GlStateManager.enableFog()
    }

    private fun renderHolograms(mc: Minecraft, frame: Frame) {
        val shown = ApolloOverlay.holograms()
        if (holograms.size > shown.size) holograms.keys.retainAll(shown.mapTo(HashSet()) { it.id })
        for (message in shown) {
            val parsed = parsed(mc, message)
            val background = if (message.background) HOLOGRAM_BACKGROUND else 0
            val location = message.location
            for (i in parsed.lines.indices) {
                val y = location.y + ApolloOverlay.hologramLineY(i, parsed.lines.size)
                billboard(frame, location.x, y, location.z, ApolloOverlay.HOLOGRAM_SCALE, message.throughWalls) {
                    text(parsed.lines[i], -parsed.widths[i] / 2f, 0f, -1, message.shadow, message.throughWalls, background)
                }
            }
        }
    }

    private fun parsed(mc: Minecraft, message: Hologram.Display): ParsedHologram {
        holograms[message.id]?.takeIf { it.message === message }?.let { return it }
        val lines = message.linesJson.map(ApolloOverlayRenderer::parse)
        val parsed = ParsedHologram(message, lines, IntArray(lines.size) { mc.font.width(lines[it]) })
        holograms[message.id] = parsed
        return parsed
    }

    private fun teamMarkerArgb(serverArgb: Int?): Int {
        val rgb = if (PolyPlusConfig.apolloTeamMarkerCustomColor) PolyPlusConfig.apolloTeamMarkerColor.argb else serverArgb ?: -1
        val alpha = (PolyPlusConfig.apolloTeamMarkerOpacity.coerceIn(10f, 100f) * 2.55f).toInt()
        return (rgb and 0xFFFFFF) or (alpha shl 24)
    }

    private fun renderTeam(mc: Minecraft, frame: Frame, team: List<Team.Member>) {
        val self = mc.player?.uuid
        val now = System.currentTimeMillis()
        for (member in team) {
            if (member.player == self) continue
            val entity = mc.level?.getPlayer(member.player)
            val feet = if (entity != null) {
                doubleArrayOf(lerp(entity.lastX, entity.x, frame.partialTick), lerp(entity.lastY, entity.y, frame.partialTick), lerp(entity.lastZ, entity.z, frame.partialTick))
            } else {
                val location = ApolloOverlay.memberLocation(member.player, now)?.takeIf { ApolloWorld.matches(it.world) } ?: continue
                doubleArrayOf(location.x, location.y, location.z)
            }
            val dx = feet[0] - frame.eyeX
            val dy = feet[1] - frame.eyeY
            val dz = feet[2] - frame.eyeZ
            val distance = sqrt(dx * dx + dy * dy + dz * dz)
            val color = teamMarkerArgb(member.markerArgb)
            billboard(frame, feet[0], feet[1] + TEAM_MARKER_HEIGHT, feet[2], ApolloOverlay.teamScale(distance) * (PolyPlusConfig.apolloTeamMarkerSize / 100f), true) {
                arrow(color)
                if (entity == null) {
                    val label = "(${distance.toInt()}m)"
                    text(label, -width(label) / 2f, 10f, UNLOADED_TEXT, true, true, 0)
                    val above = dy + TEAM_MARKER_HEIGHT
                    val looked = frame.depth(dx, above, dz) > LOOKING_AT * sqrt(dx * dx + above * above + dz * dz)
                    val name = member.nameJson?.takeIf { looked }?.let(ApolloOverlayRenderer::parse)
                    if (name != null) text(name, -width(name) / 2f, 20f, UNLOADED_TEXT, true, true, 0)
                }
            }
        }
    }

    private fun arrow(argb: Int) {
        GlStateManager.disableDepthTest()
        GlStateManager.depthMask(false)
        GlStateManager.pushMatrix()
        GlStateManager.scalef(0.5f, 0.5f, 1f)
        GlStateManager.rotatef(45f, 0f, 0f, 1f)
        GlStateManager.translatef(12f, 0f, 0f)
        GlStateManager.rotatef(90f, 0f, 0f, -1f)
        GuiElement.fill(-6, -12, 6, -8, argb)
        GlStateManager.rotatef(90f, 0f, 0f, -1f)
        GlStateManager.translatef(15f, 6f, 0f)
        GuiElement.fill(-3, -12, 5, -8, argb)
        GlStateManager.popMatrix()
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.enableDepthTest()
        GlStateManager.depthMask(true)
    }

    private fun lerp(from: Double, to: Double, delta: Float) = from + (to - from) * delta

    private fun renderOres(mc: Minecraft, frame: Frame, ores: List<ApolloStaffModEffects.Ore>) {
        val square = "\u25A0"
        val half = width(square) / 2f
        for (ore in ores) {
            billboard(frame, ore.x, ore.y, ore.z, ORE_SCALE, true) {
                text(square, -half, -4f, ore.argb, false, true, 0)
            }
        }
    }

    // Runs draw in a camera-facing plane at the spot, in text pixels (scale world units each, y down), like nametags.
    internal inline fun billboard(frame: Frame, x: Double, y: Double, z: Double, scale: Float, pullIn: Boolean, draw: () -> Unit) {
        val dx = x - frame.eyeX
        val dy = y - frame.eyeY
        val dz = z - frame.eyeZ
        val pull = if (pullIn) minOf(1.0, DRAW_DISTANCE / sqrt(dx * dx + dy * dy + dz * dz)) else 1.0
        val size = scale * pull.toFloat()
        GlStateManager.pushMatrix()
        GlStateManager.translated(frame.eyeX + dx * pull - frame.originX, frame.eyeY + dy * pull - frame.originY, frame.eyeZ + dz * pull - frame.originZ)
        GlStateManager.rotatef(-frame.yaw, 0f, 1f, 0f)
        GlStateManager.rotatef(frame.pitch, 1f, 0f, 0f)
        GlStateManager.scalef(-size, -size, size)
        draw()
        GlStateManager.popMatrix()
    }

    internal fun width(text: String) = Minecraft.getInstance().font.width(text)

    internal fun text(text: String, x: Float, y: Float, color: Int, shadow: Boolean, seeThrough: Boolean, background: Int) {
        if (seeThrough) {
            GlStateManager.disableDepthTest()
            GlStateManager.depthMask(false)
        }
        if (background != 0) {
            val left = (x - 1).toInt()
            val top = (y - 1).toInt()
            GuiElement.fill(left, top, left + width(text) + 2, top + LINE_HEIGHT - 1, background)
            // fill leaves blending off
            GlStateManager.enableBlend()
            GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        }
        Minecraft.getInstance().font.draw(text, x, y, color, shadow)
        if (seeThrough) {
            GlStateManager.enableDepthTest()
            GlStateManager.depthMask(true)
        }
    }
}
*///?}
