package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Vector3f
import org.polyfrost.polyplus.client.PolyPlusConfig
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.pow

//? if >= 26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
//?} elif >= 1.21.11 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.rendertype.RenderTypes
*///?} elif >= 1.21.10 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.SubmitNodeCollector
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.MultiBufferSource
import net.minecraft.client.renderer.RenderType
*///?}

/**
 * Draws [ApolloBorders] like Lunar Client and the vanilla world border: the scrolling force-field texture in the
 * border's colour, fading in as the camera gets within render distance of a wall.
 */
object ApolloBorderRenderer {
    private val TEXTURE = Identifier.withDefaultNamespace("textures/misc/forcefield.png")
    private const val FULL_BRIGHT = 0xF000F0

    // fog distance is interpolated per vertex, so a wall is split into tiles small enough to fog like the terrain
    private const val TILE = 16.0

    fun initialize() {
        //? if >= 26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register { context -> submit(context.poseStack(), context.submitNodeCollector()) }
        //?} elif >= 1.21.10 {
        /*WorldRenderEvents.BEFORE_ENTITIES.register { context -> submit(context.matrices(), context.commandQueue()) }
        *///?} else {
        /*WorldRenderEvents.AFTER_ENTITIES.register { context ->
            val pose = context.matrixStack() ?: return@register
            val buffers = context.consumers() ?: return@register
            val walls = walls() ?: return@register
            emit(pose.last(), buffers.getBuffer(RenderType.eyes(TEXTURE)), walls)
        }
        *///?}
    }

    /** [alpha] and [rgb] for the `eyes` render type, which blends additively (ignoring alpha) on 1.21.1. */
    internal fun eyesColor(alpha: Int, rgb: Int): Int {
        //? if <= 1.21.1 {
        /*fun scale(shift: Int) = ((rgb shr shift and 0xFF) * alpha / 255) shl shift
        return (alpha shl 24) or scale(16) or scale(8) or scale(0)
        *///?} else {
        return (alpha shl 24) or (rgb and 0xFFFFFF)
        //?}
    }

    private class Border(val bounds: DoubleArray, val color: Int)

    private class Walls(val camera: Vec3, val range: Double, val scroll: Float, val borders: List<Border>)

    private fun walls(): Walls? {
        if (!PolyPlusConfig.apolloEnabled) return null
        val shown = ApolloBorders.shown()
        if (shown.isEmpty()) return null
        val frame = ApolloBeamRenderer.frame() ?: return null
        val now = System.currentTimeMillis()
        val borders = shown.mapNotNull { border ->
            val bounds = border.bounds(now)
            val (minX, minZ, maxX, maxZ) = bounds
            val distance = minOf(
                abs(frame.camera.x - minX), abs(frame.camera.x - maxX),
                abs(frame.camera.z - minZ), abs(frame.camera.z - maxZ),
            )
            if (distance > frame.range) return@mapNotNull null
            val alpha = ((1.0 - distance / frame.range).pow(4.0) * 255).toInt().coerceIn(0, 255)
            if (alpha == 0) null else Border(bounds, eyesColor(alpha, border.display.argb))
        }
        if (borders.isEmpty()) return null
        return Walls(frame.camera, frame.range, (now % 3000L) / 3000f, borders)
    }

    //? if >= 1.21.10 {
    private fun submit(pose: PoseStack, collector: SubmitNodeCollector) {
        val walls = walls() ?: return
        //? if >= 1.21.11 {
        val renderType = RenderTypes.eyes(TEXTURE)
        //?} else {
        /*val renderType = RenderType.eyes(TEXTURE)
        *///?}
        collector.submitCustomGeometry(pose, renderType) { basePose, buffer -> emit(basePose, buffer, walls) }
    }
    //?}

    private fun emit(pose: PoseStack.Pose, buffer: VertexConsumer, walls: Walls) {
        val matrix = pose.pose()
        val scratch = Vector3f()
        val camera = walls.camera
        val range = walls.range
        val bottom = floor(camera.y - range)
        val top = camera.y + range
        for (border in walls.borders) {
            val (minX, minZ, maxX, maxZ) = border.bounds
            val z1 = maxOf(minZ, camera.z - range)
            val z2 = minOf(maxZ, camera.z + range)
            val x1 = maxOf(minX, camera.x - range)
            val x2 = minOf(maxX, camera.x + range)
            for (x in doubleArrayOf(minX, maxX)) {
                if (z2 > z1 && abs(camera.x - x) <= range) {
                    wall(z1, z2, bottom, top, camera.x > x) { along, y, u, v ->
                        vertex(buffer, matrix, scratch, walls, border.color, x, y, along, u, v)
                    }
                }
            }
            for (z in doubleArrayOf(minZ, maxZ)) {
                if (x2 > x1 && abs(camera.z - z) <= range) {
                    wall(x1, x2, bottom, top, camera.z < z) { along, y, u, v ->
                        vertex(buffer, matrix, scratch, walls, border.color, along, y, z, u, v)
                    }
                }
            }
        }
    }

    /**
     * Tiles of one wall running from [from] to [to] along it, wound to face the camera ([front]) as the render type culls.
     * UVs are in blocks from the tile's last whole texture repeat (two blocks), so they stay small for float precision.
     */
    private inline fun wall(
        from: Double,
        to: Double,
        bottom: Double,
        top: Double,
        front: Boolean,
        corner: (along: Double, y: Double, u: Double, v: Double) -> Unit,
    ) {
        var a1 = from
        while (a1 < to) {
            val a2 = minOf(a1 + TILE, to)
            val uBase = floor(a1 / 2) * 2
            var y1 = bottom
            while (y1 < top) {
                val y2 = minOf(y1 + TILE, top)
                val vBase = floor(y1 / 2) * 2
                val start = if (front) a1 else a2
                val end = if (front) a2 else a1
                corner(start, y2, start - uBase, y2 - vBase)
                corner(end, y2, end - uBase, y2 - vBase)
                corner(end, y1, end - uBase, y1 - vBase)
                corner(start, y1, start - uBase, y1 - vBase)
                y1 = y2
            }
            a1 = a2
        }
    }

    private fun vertex(
        buffer: VertexConsumer,
        matrix: Matrix4f,
        scratch: Vector3f,
        walls: Walls,
        color: Int,
        x: Double,
        y: Double,
        z: Double,
        u: Double,
        v: Double,
    ) {
        val camera = walls.camera
        val position = matrix.transformPosition((x - camera.x).toFloat(), (y - camera.y).toFloat(), (z - camera.z).toFloat(), scratch)
        buffer.addVertex(
            position.x, position.y, position.z, color,
            (u * 0.5).toFloat() + walls.scroll, walls.scroll + (v * 0.5).toFloat(),
            OverlayTexture.NO_OVERLAY, FULL_BRIGHT, 0f, 1f, 0f,
        )
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.vertex.BufferBuilder
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import net.minecraft.world.entity.Entity
import net.minecraft.resources.Identifier
import org.lwjgl.opengl.GL11
import kotlin.math.abs

// 1.8.9: draws Apollo borders like the vanilla world border (the same animated force-field texture), in the border's
// colour, fading in as the player gets near.
object ApolloBorderRenderer {
    private val FORCEFIELD = Identifier.fromNamespaceAndPath("textures/misc/forcefield.png")

    fun initialize() {
    }

    // No apolloEnabled check: these borders still block movement when it is off, so hiding them would leave invisible walls.
    @JvmStatic
    fun render(camera: Entity, tickDelta: Float) {
        val borders = ApolloBorders.shown()
        if (borders.isEmpty()) return
        val mc = Minecraft.getInstance()
        val dispatcher = mc.entityRenderDispatcher
        val cx = dispatcher.cameraX
        val cy = dispatcher.cameraY
        val cz = dispatcher.cameraZ
        val range = mc.options.viewDistance * 16.0
        val now = System.currentTimeMillis()
        val tesselator = Tesselator.getInstance()
        val buffer = tesselator.buffer
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO)
        mc.textureManager.bind(FORCEFIELD)
        GlStateManager.depthMask(false)
        GlStateManager.pushMatrix()
        GlStateManager.polygonOffset(-3.0f, -3.0f)
        GlStateManager.enablePolygonOffset()
        GlStateManager.alphaFunc(GL11.GL_GREATER, 0.1f)
        GlStateManager.enableAlphaTest()
        GlStateManager.disableCull()
        val scroll = (Minecraft.getTime() % 3000L) / 3000.0
        for (shown in borders) {
            val (minX, minZ, maxX, maxZ) = shown.bounds(now)
            val distance = minOf(
                abs(camera.x - minX), abs(camera.x - maxX),
                abs(camera.z - minZ), abs(camera.z - maxZ),
            )
            if (distance > range) continue
            val fade = Math.pow(1.0 - distance / range, 4.0).toFloat()
            val argb = shown.display.argb
            GlStateManager.color4f((argb shr 16 and 0xFF) / 255f, (argb shr 8 and 0xFF) / 255f, (argb and 0xFF) / 255f, fade)
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX)
            buffer.offset(-cx, -cy, -cz)
            val bottom = maxOf(0.0, cy - range)
            val top = minOf(256.0, cy + range)
            wallX(buffer, minX, maxOf(minZ, cz - range), minOf(maxZ, cz + range), bottom, top, scroll)
            wallX(buffer, maxX, maxOf(minZ, cz - range), minOf(maxZ, cz + range), bottom, top, scroll)
            wallZ(buffer, minZ, maxOf(minX, cx - range), minOf(maxX, cx + range), bottom, top, scroll)
            wallZ(buffer, maxZ, maxOf(minX, cx - range), minOf(maxX, cx + range), bottom, top, scroll)
            tesselator.end()
            buffer.offset(0.0, 0.0, 0.0)
        }
        GlStateManager.enableCull()
        GlStateManager.disableAlphaTest()
        GlStateManager.polygonOffset(0.0f, 0.0f)
        GlStateManager.disablePolygonOffset()
        GlStateManager.enableAlphaTest()
        GlStateManager.disableBlend()
        GlStateManager.popMatrix()
        GlStateManager.depthMask(true)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
    }

    private fun wallX(buffer: BufferBuilder, x: Double, z1: Double, z2: Double, y1: Double, y2: Double, scroll: Double) {
        if (z2 <= z1) return
        buffer.vertex(x, y2, z1).texture(z1 * 0.5 + scroll, scroll + y2 * 0.5).nextVertex()
        buffer.vertex(x, y2, z2).texture(z2 * 0.5 + scroll, scroll + y2 * 0.5).nextVertex()
        buffer.vertex(x, y1, z2).texture(z2 * 0.5 + scroll, scroll + y1 * 0.5).nextVertex()
        buffer.vertex(x, y1, z1).texture(z1 * 0.5 + scroll, scroll + y1 * 0.5).nextVertex()
    }

    private fun wallZ(buffer: BufferBuilder, z: Double, x1: Double, x2: Double, y1: Double, y2: Double, scroll: Double) {
        if (x2 <= x1) return
        buffer.vertex(x1, y2, z).texture(x1 * 0.5 + scroll, scroll + y2 * 0.5).nextVertex()
        buffer.vertex(x2, y2, z).texture(x2 * 0.5 + scroll, scroll + y2 * 0.5).nextVertex()
        buffer.vertex(x2, y1, z).texture(x2 * 0.5 + scroll, scroll + y1 * 0.5).nextVertex()
        buffer.vertex(x1, y1, z).texture(x1 * 0.5 + scroll, scroll + y1 * 0.5).nextVertex()
    }
}
*///?}
