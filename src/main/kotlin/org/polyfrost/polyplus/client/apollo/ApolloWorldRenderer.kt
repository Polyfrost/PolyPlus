package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.client.resources.DefaultPlayerSkin
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.util.FormattedCharSequence
import net.minecraft.world.item.ItemDisplayContext
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomModelData
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Quaternionf
import org.joml.Vector3f
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Team
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

//? if >= 26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
//?} elif >= 1.21.11 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.item.ItemStackRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
*///?}

/**
 * Draws the Apollo pieces that live in the world (holograms, team markers, markers and X-ray ores) as billboards
 * through vanilla's text-in-world path, like nametags and text displays: holograms keep their world size and are
 * depth-tested unless the server says through walls; markers, team markers and ores show through walls, and markers and
 * team markers keep a readable size far away.
 */
object ApolloWorldRenderer {
    /** Vanilla's nametag scale: world units per text pixel. */
    const val TEXT_SCALE = 0.025f
    const val LINE_HEIGHT = 10
    private const val FULL_BRIGHT = 0xF000F0
    private const val HOLOGRAM_DISTANCE = 128.0
    private const val HOLOGRAM_BACKGROUND = 0x40000000
    /** Beyond this many blocks, markers and team markers stop shrinking with distance. */
    private const val FIXED_SIZE_DISTANCE = 8.0
    private const val TEAM_MARKER_SCALE = 1.5f
    private const val ORE_SCALE = 0.06f

    private class ParsedHologram(val message: Hologram.Display, val lines: List<FormattedCharSequence>, val widths: IntArray)

    private val holograms = ConcurrentHashMap<String, ParsedHologram>()
    private val items = ConcurrentHashMap<ApolloIcon.Item, ItemStack>()

    /** The camera this frame, for billboards and for what the crosshair is on. */
    internal class Frame(val camera: Vec3, val rotation: Quaternionf, private val forward: Vector3f, private val up: Vector3f, private val right: Vector3f, val partialTick: Float) {
        val eyeX get() = camera.x
        val eyeY get() = camera.y
        val eyeZ get() = camera.z

        /** How far ahead of the camera an offset from the eye is, and how far right and up of the crosshair. */
        fun depth(dx: Double, dy: Double, dz: Double) = dx * forward.x + dy * forward.y + dz * forward.z
        fun rightOf(dx: Double, dy: Double, dz: Double) = dx * right.x + dy * right.y + dz * right.z
        fun upOf(dx: Double, dy: Double, dz: Double) = dx * up.x + dy * up.y + dz * up.z
    }

    @PublishedApi
    internal lateinit var pose: PoseStack
    //? if >= 1.21.11 {
    private lateinit var collector: SubmitNodeCollector
    //?} else {
    /*private lateinit var buffers: MultiBufferSource
    *///?}

    fun initialize() {
        //? if >= 26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register { context ->
            pose = context.poseStack()
            collector = context.submitNodeCollector()
            render()
        }
        //?} elif >= 1.21.11 {
        /*WorldRenderEvents.AFTER_ENTITIES.register { context ->
            pose = context.matrices()
            collector = context.commandQueue()
            render()
        }
        *///?} else {
        /*WorldRenderEvents.AFTER_ENTITIES.register { context ->
            pose = context.matrixStack() ?: return@register
            buffers = context.consumers() ?: return@register
            render()
        }
        *///?}
    }

    private fun frame(): Frame {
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
        return Frame(
            position, rotation,
            rotation.transform(Vector3f(0f, 0f, -1f)), rotation.transform(Vector3f(0f, 1f, 0f)), rotation.transform(Vector3f(1f, 0f, 0f)),
            partialTick,
        )
    }

    private fun render() {
        val mc = Minecraft.getInstance()
        ApolloMarkerRenderer.clearHover()
        if (mc.level == null || ApolloOverlayRenderer.hudHidden(mc)) return
        val ores = ApolloStaffModEffects.ores()
        val showHolograms = PolyPlusConfig.apolloHolograms && ApolloOverlay.hologramCount() > 0
        val team = if (PolyPlusConfig.apolloTeamMarkers) ApolloOverlay.team() else emptyList()
        val showMarkers = PolyPlusConfig.apolloMarkers && ApolloMarkers.count() > 0
        if (!showHolograms && team.isEmpty() && !showMarkers && ores.isEmpty()) return
        val frame = frame()
        if (showHolograms) renderHolograms(mc, frame)
        if (team.isNotEmpty()) renderTeam(mc, frame, team)
        if (ores.isNotEmpty()) renderOres(mc, frame, ores)
        if (showMarkers) ApolloMarkerRenderer.renderWorld(frame)
    }

    private fun renderHolograms(mc: Minecraft, frame: Frame) {
        val shown = ApolloOverlay.holograms()
        if (holograms.size > shown.size) holograms.keys.retainAll(shown.mapTo(HashSet()) { it.id })
        for (message in shown) {
            if (!ApolloWorld.matches(message.location.world)) continue
            val dx = message.location.x - frame.camera.x
            val dy = message.location.y - frame.camera.y
            val dz = message.location.z - frame.camera.z
            if (dx * dx + dy * dy + dz * dz > HOLOGRAM_DISTANCE * HOLOGRAM_DISTANCE) continue
            val parsed = parsed(mc, message)
            val background = if (message.background) HOLOGRAM_BACKGROUND else 0
            billboard(frame, message.location.x, message.location.y, message.location.z, TEXT_SCALE) {
                // centred on the location, one armour-stand name apart like vanilla hologram stacks
                var top = -parsed.lines.size * LINE_HEIGHT / 2f
                for (i in parsed.lines.indices) {
                    text(parsed.lines[i], -parsed.widths[i] / 2f, top, -1, message.shadow, message.throughWalls, background)
                    top += LINE_HEIGHT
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

    private fun renderTeam(mc: Minecraft, frame: Frame, team: List<Team.Member>) {
        val self = mc.player?.uuid
        val arrow = Component.literal("\u25BC").visualOrderText
        val half = mc.font.width(arrow) / 2f
        for (member in team) {
            if (member.player == self) continue
            val position = memberPosition(mc, member, frame.partialTick) ?: continue
            val dx = position.x - frame.camera.x
            val dy = position.y - frame.camera.y
            val dz = position.z - frame.camera.z
            val scale = fixedSizeScale(dx, dy, dz) * TEAM_MARKER_SCALE
            // the arrow's tip on the spot above the head
            billboard(frame, position.x, position.y, position.z, scale) {
                text(arrow, -half, -mc.font.lineHeight + 1f, (member.markerArgb ?: -1) or 0xFF000000.toInt(), true, true, 0)
            }
        }
    }

    private fun memberPosition(mc: Minecraft, member: Team.Member, partialTick: Float): Vec3? {
        val entity = mc.level?.getPlayerByUUID(member.player)
        if (entity != null) return entity.getPosition(partialTick).add(0.0, entity.bbHeight + 0.6, 0.0)
        val location = member.location?.takeIf { ApolloWorld.matches(it.world) } ?: return null
        return Vec3(location.x, location.y + 2.4, location.z)
    }

    private fun renderOres(mc: Minecraft, frame: Frame, ores: List<ApolloStaffModEffects.Ore>) {
        val square = Component.literal("\u25A0").visualOrderText
        val half = mc.font.width(square) / 2f
        for (ore in ores) {
            billboard(frame, ore.x, ore.y, ore.z, ORE_SCALE) {
                text(square, -half, -4f, ore.argb, false, true, 0)
            }
        }
    }

    /** World units per text pixel that keep something the same size on screen beyond [FIXED_SIZE_DISTANCE]. */
    internal fun fixedSizeScale(dx: Double, dy: Double, dz: Double): Float {
        val distance = Math.sqrt(dx * dx + dy * dy + dz * dz)
        return TEXT_SCALE * maxOf(1.0, distance / FIXED_SIZE_DISTANCE).toFloat()
    }

    /** Runs [draw] in a camera-facing plane at the spot, in text pixels ([scale] world units each, y down), like nametags. */
    internal inline fun billboard(frame: Frame, x: Double, y: Double, z: Double, scale: Float, draw: () -> Unit) {
        pose.pushPose()
        pose.translate(x - frame.camera.x, y - frame.camera.y, z - frame.camera.z)
        //? if >= 26.3 {
        pose.rotate(frame.rotation)
        //?} else {
        /*pose.mulPose(frame.rotation)
        *///?}
        pose.scale(scale, -scale, scale)
        draw()
        pose.popPose()
    }

    internal inline fun nested(x: Float, y: Float, scale: Float, draw: () -> Unit) {
        pose.pushPose()
        pose.translate(x, y, 0f)
        pose.scale(scale, scale, scale)
        draw()
        pose.popPose()
    }

    internal fun width(text: String) = Minecraft.getInstance().font.width(text)

    internal fun text(text: String, x: Float, y: Float, color: Int, shadow: Boolean, seeThrough: Boolean, background: Int) =
        text(Component.literal(text).visualOrderText, x, y, color, shadow, seeThrough, background)

    internal fun text(text: FormattedCharSequence, x: Float, y: Float, color: Int, shadow: Boolean, seeThrough: Boolean, background: Int) {
        val mode = if (seeThrough) Font.DisplayMode.SEE_THROUGH else Font.DisplayMode.NORMAL
        //? if >= 1.21.11 {
        collector.submitText(pose, x, y, text, shadow, mode, FULL_BRIGHT, color, background, 0)
        //?} else {
        /*Minecraft.getInstance().font.drawInBatch(text, x, y, color, shadow, pose.last().pose(), buffers, mode, background, FULL_BRIGHT)
        *///?}
    }

    /** An item's GUI model, [size] text pixels across, centred on [x], [y]. Depth-tested, like items in the world. */
    internal fun item(icon: ApolloIcon.Item, x: Float, y: Float, size: Float): Boolean {
        val stack = item(icon) ?: return false
        val mc = Minecraft.getInstance()
        pose.pushPose()
        pose.translate(x, y, 0f)
        pose.scale(size, -size, size)
        //? if >= 1.21.11 {
        val state = ItemStackRenderState()
        mc.itemModelResolver.updateForTopItem(state, stack, ItemDisplayContext.GUI, mc.level, null, 0)
        state.submit(pose, collector, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0)
        //?} else {
        /*mc.itemRenderer.renderStatic(stack, ItemDisplayContext.GUI, FULL_BRIGHT, OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0)
        *///?}
        pose.popPose()
        return true
    }

    /** Apollo sends Bukkit material names ("ENDER_PEARL") or namespaced ids ("minecraft:ender_pearl"). */
    private fun item(icon: ApolloIcon.Item): ItemStack? = items.getOrPut(icon) {
        val name = icon.name.orEmpty()
        val id = Identifier.tryParse(if (':' in name) name.lowercase(Locale.ROOT) else "minecraft:" + name.lowercase(Locale.ROOT))
        val item = id?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }
        if (item == null || item == Items.AIR) return@getOrPut ItemStack.EMPTY
        ItemStack(item).apply {
            if (icon.customModelData == 0) return@apply
            //? if >= 1.21.4 {
            set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(listOf(icon.customModelData.toFloat()), emptyList(), emptyList(), emptyList()))
            //?} else {
            /*set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(icon.customModelData))
            *///?}
        }
    }.takeIf { !it.isEmpty }

    /** A player's face with its hat layer, [size] text pixels across from [x], [y], through walls. */
    internal fun head(uuid: UUID, x: Float, y: Float, size: Float) {
        val mc = Minecraft.getInstance()
        val skin = mc.connection?.getPlayerInfo(uuid)?.skin ?: DefaultPlayerSkin.get(uuid)
        //? if >= 1.21.11 {
        val texture = skin.body().texturePath()
        collector.submitCustomGeometry(pose, RenderTypes.textSeeThrough(texture)) { last, buffer ->
            face(last.pose(), buffer, x, y, size, 8f)
            face(last.pose(), buffer, x, y, size, 40f)
        }
        //?} else {
        /*val buffer = buffers.getBuffer(RenderType.textSeeThrough(skin.texture()))
        face(pose.last().pose(), buffer, x, y, size, 8f)
        face(pose.last().pose(), buffer, x, y, size, 40f)
        *///?}
    }

    // vertex order as vanilla's glyphs, so it faces the camera the same way text does
    private fun face(matrix: Matrix4f, buffer: VertexConsumer, x: Float, y: Float, size: Float, u: Float) {
        val u0 = u / 64f
        val u1 = (u + 8f) / 64f
        val v0 = 8f / 64f
        val v1 = 16f / 64f
        val scratch = Vector3f()
        vertex(buffer, matrix.transformPosition(x, y, 0f, scratch), u0, v0)
        vertex(buffer, matrix.transformPosition(x, y + size, 0f, scratch), u0, v1)
        vertex(buffer, matrix.transformPosition(x + size, y + size, 0f, scratch), u1, v1)
        vertex(buffer, matrix.transformPosition(x + size, y, 0f, scratch), u1, v0)
    }

    private fun vertex(buffer: VertexConsumer, position: Vector3f, u: Float, v: Float) {
        buffer.addVertex(position.x, position.y, position.z).setColor(-1).setUv(u, v).setLight(FULL_BRIGHT)
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.render.Camera
import net.minecraft.client.resource.model.ModelTransformations
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.client.render.platform.Lighting
import net.minecraft.client.resource.skin.DefaultSkinUtils
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.resource.Identifier
import org.lwjgl.opengl.GL11
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Team
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// 1.8.9: the Apollo pieces that live in the world (holograms, team markers, markers and X-ray ores) as billboards
// drawn like vanilla's nametags, like the newer versions. Called after the world border, like Apollo borders.
object ApolloWorldRenderer {
    const val TEXT_SCALE = 0.025f
    const val LINE_HEIGHT = 10
    private const val HOLOGRAM_DISTANCE = 128.0
    private const val HOLOGRAM_BACKGROUND = 0x40000000
    private const val FIXED_SIZE_DISTANCE = 8.0
    private const val TEAM_MARKER_SCALE = 1.5f
    private const val ORE_SCALE = 0.06f

    private class ParsedHologram(val message: Hologram.Display, val lines: List<String>, val widths: IntArray)

    private val holograms = ConcurrentHashMap<String, ParsedHologram>()
    private val items = ConcurrentHashMap<ApolloIcon.Item, Any>()

    // The camera this frame: the GL origin (the camera entity's interpolated feet), the eye, and the view angles.
    internal class Frame(
        val originX: Double, val originY: Double, val originZ: Double,
        val eyeX: Double, val eyeY: Double, val eyeZ: Double,
        val yaw: Float, val pitch: Float, val partialTick: Float,
    ) {
        private val fx: Double
        private val fy: Double
        private val fz: Double
        private val rx: Double
        private val rz: Double
        private val ux: Double
        private val uy: Double
        private val uz: Double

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

        fun depth(dx: Double, dy: Double, dz: Double) = dx * fx + dy * fy + dz * fz
        fun rightOf(dx: Double, dy: Double, dz: Double) = dx * rx + dz * rz
        fun upOf(dx: Double, dy: Double, dz: Double) = dx * ux + dy * uy + dz * uz
    }

    fun initialize() {
    }

    @JvmStatic
    fun render(tickDelta: Float) {
        val mc = Minecraft.getInstance()
        ApolloMarkerRenderer.clearHover()
        if (mc.world == null || ApolloOverlayRenderer.hudHidden(mc)) return
        val ores = ApolloStaffModEffects.ores()
        val showHolograms = PolyPlusConfig.apolloHolograms && ApolloOverlay.hologramCount() > 0
        val team = if (PolyPlusConfig.apolloTeamMarkers) ApolloOverlay.team() else emptyList()
        val showMarkers = PolyPlusConfig.apolloMarkers && ApolloMarkers.count() > 0
        if (!showHolograms && team.isEmpty() && !showMarkers && ores.isEmpty()) return
        val dispatcher = mc.entityRenderDispatcher
        val offset = Camera.offset()
        val front = mc.options.perspective == 2
        val frame = Frame(
            dispatcher.cameraX, dispatcher.cameraY, dispatcher.cameraZ,
            dispatcher.cameraX + offset.x, dispatcher.cameraY + offset.y, dispatcher.cameraZ + offset.z,
            dispatcher.cameraYaw, if (front) -dispatcher.cameraPitch else dispatcher.cameraPitch, tickDelta,
        )
        GlStateManager.disableLighting()
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.enableTexture()
        GL11.glNormal3f(0f, 1f, 0f)
        if (showHolograms) renderHolograms(mc, frame)
        if (team.isNotEmpty()) renderTeam(mc, frame, team)
        if (ores.isNotEmpty()) renderOres(mc, frame, ores)
        if (showMarkers) ApolloMarkerRenderer.renderWorld(frame)
        GlStateManager.enableDepthTest()
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.color4f(1f, 1f, 1f, 1f)
    }

    private fun renderHolograms(mc: Minecraft, frame: Frame) {
        val shown = ApolloOverlay.holograms()
        if (holograms.size > shown.size) holograms.keys.retainAll(shown.mapTo(HashSet()) { it.id })
        for (message in shown) {
            if (!ApolloWorld.matches(message.location.world)) continue
            val dx = message.location.x - frame.eyeX
            val dy = message.location.y - frame.eyeY
            val dz = message.location.z - frame.eyeZ
            if (dx * dx + dy * dy + dz * dz > HOLOGRAM_DISTANCE * HOLOGRAM_DISTANCE) continue
            val parsed = parsed(mc, message)
            val background = if (message.background) HOLOGRAM_BACKGROUND else 0
            billboard(frame, message.location.x, message.location.y, message.location.z, TEXT_SCALE) {
                // centred on the location, one armour-stand name apart like vanilla hologram stacks
                var top = -parsed.lines.size * LINE_HEIGHT / 2f
                for (i in parsed.lines.indices) {
                    text(parsed.lines[i], -parsed.widths[i] / 2f, top, -1, message.shadow, message.throughWalls, background)
                    top += LINE_HEIGHT
                }
            }
        }
    }

    private fun parsed(mc: Minecraft, message: Hologram.Display): ParsedHologram {
        holograms[message.id]?.takeIf { it.message === message }?.let { return it }
        val lines = message.linesJson.map(ApolloOverlayRenderer::parse)
        val parsed = ParsedHologram(message, lines, IntArray(lines.size) { mc.textRenderer.getWidth(lines[it]) })
        holograms[message.id] = parsed
        return parsed
    }

    private fun renderTeam(mc: Minecraft, frame: Frame, team: List<Team.Member>) {
        val self = mc.player?.uuid
        val arrow = "\u25BC"
        val half = width(arrow) / 2f
        for (member in team) {
            if (member.player == self) continue
            val position = memberPosition(mc, member, frame.partialTick) ?: continue
            val scale = fixedSizeScale(position[0] - frame.eyeX, position[1] - frame.eyeY, position[2] - frame.eyeZ) * TEAM_MARKER_SCALE
            // the arrow's tip on the spot above the head
            billboard(frame, position[0], position[1], position[2], scale) {
                text(arrow, -half, -mc.textRenderer.fontHeight + 1f, (member.markerArgb ?: -1) or 0xFF000000.toInt(), true, true, 0)
            }
        }
    }

    private fun memberPosition(mc: Minecraft, member: Team.Member, tickDelta: Float): DoubleArray? {
        val entity = mc.world?.getPlayer(member.player)
        if (entity != null) {
            return doubleArrayOf(lerp(entity.lastX, entity.x, tickDelta), lerp(entity.lastY, entity.y, tickDelta) + entity.height + 0.6,
                lerp(entity.lastZ, entity.z, tickDelta))
        }
        val location = member.location?.takeIf { ApolloWorld.matches(it.world) } ?: return null
        return doubleArrayOf(location.x, location.y + 2.4, location.z)
    }

    private fun lerp(from: Double, to: Double, delta: Float) = from + (to - from) * delta

    private fun renderOres(mc: Minecraft, frame: Frame, ores: List<ApolloStaffModEffects.Ore>) {
        val square = "\u25A0"
        val half = width(square) / 2f
        for (ore in ores) {
            billboard(frame, ore.x, ore.y, ore.z, ORE_SCALE) {
                text(square, -half, -4f, ore.argb, false, true, 0)
            }
        }
    }

    internal fun fixedSizeScale(dx: Double, dy: Double, dz: Double): Float {
        val distance = sqrt(dx * dx + dy * dy + dz * dz)
        return TEXT_SCALE * maxOf(1.0, distance / FIXED_SIZE_DISTANCE).toFloat()
    }

    // Runs draw in a camera-facing plane at the spot, in text pixels (scale world units each, y down), like nametags.
    internal inline fun billboard(frame: Frame, x: Double, y: Double, z: Double, scale: Float, draw: () -> Unit) {
        GlStateManager.pushMatrix()
        GlStateManager.translated(x - frame.originX, y - frame.originY, z - frame.originZ)
        GlStateManager.rotatef(-frame.yaw, 0f, 1f, 0f)
        GlStateManager.rotatef(frame.pitch, 1f, 0f, 0f)
        GlStateManager.scalef(-scale, -scale, scale)
        draw()
        GlStateManager.popMatrix()
    }

    internal inline fun nested(x: Float, y: Float, scale: Float, draw: () -> Unit) {
        GlStateManager.pushMatrix()
        GlStateManager.translatef(x, y, 0f)
        GlStateManager.scalef(scale, scale, scale)
        draw()
        GlStateManager.popMatrix()
    }

    internal fun width(text: String) = Minecraft.getInstance().textRenderer.getWidth(text)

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
        Minecraft.getInstance().textRenderer.draw(text, x, y, color, shadow)
        if (seeThrough) {
            GlStateManager.enableDepthTest()
            GlStateManager.depthMask(true)
        }
    }

    // An item's GUI model, size text pixels across, centred on x, y. Depth-tested, like items in the world.
    internal fun item(icon: ApolloIcon.Item, x: Float, y: Float, size: Float): Boolean {
        val stack = item(icon) ?: return false
        GlStateManager.pushMatrix()
        GlStateManager.translatef(x, y, 0f)
        // the billboard's z points away from the camera; the model's front faces +z
        GlStateManager.scalef(size, -size, -size)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        Lighting.turnOn()
        Minecraft.getInstance().itemRenderer.renderItemInHand(stack, ModelTransformations.Type.GUI)
        Lighting.turnOff()
        GlStateManager.disableLighting()
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.popMatrix()
        return true
    }

    // Apollo sends Bukkit material names ("ENDER_PEARL") or namespaced ids ("minecraft:ender_pearl"). Newer servers name
    // flattened items 1.8.9 doesn't have ("minecraft:red_bed"); shorter endings of the name ("bed") find the base item.
    private fun item(icon: ApolloIcon.Item): ItemStack? = (items.getOrPut(icon) {
        val name = icon.name.orEmpty()
        val id = if (':' in name) name.lowercase(Locale.ROOT) else "minecraft:" + name.lowercase(Locale.ROOT)
        val namespace = id.substringBefore(':')
        val parts = id.substringAfter(':').split('_')
        parts.indices.asSequence()
            .mapNotNull { Item.REGISTRY.get(Identifier(namespace + ":" + parts.drop(it).joinToString("_"))) }
            .firstOrNull().let { it ?: Item.byId(icon.id) }?.let { ItemStack(it, 1, icon.customModelData) } ?: Unit
    } as? ItemStack)

    // A player's face with its hat layer, size text pixels across from x, y, through walls.
    internal fun head(uuid: UUID, x: Float, y: Float, size: Float) {
        val mc = Minecraft.getInstance()
        val skin = mc.networkHandler?.getOnlinePlayer(uuid)?.skinTexture ?: DefaultSkinUtils.getDefaultSkin(uuid)
        mc.textureManager.bind(skin)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        GlStateManager.disableDepthTest()
        GlStateManager.pushMatrix()
        GlStateManager.translatef(x, y, 0f)
        GlStateManager.scalef(size / 8f, size / 8f, 1f)
        GuiElement.drawTexture(0, 0, 8f, 8f, 8, 8, 8, 8, 64f, 64f)
        GuiElement.drawTexture(0, 0, 40f, 8f, 8, 8, 8, 8, 64f, 64f)
        GlStateManager.popMatrix()
        GlStateManager.enableDepthTest()
    }
}
*///?}
