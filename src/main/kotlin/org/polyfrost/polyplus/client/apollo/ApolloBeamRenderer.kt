package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.PoseStack
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.blockentity.BeaconRenderer
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

//? if >= 26.1 {
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
//?} elif >= 1.21.10 {
/*import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents
import net.minecraft.client.renderer.SubmitNodeCollector
*///?} else {
/*import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents
import net.minecraft.client.renderer.MultiBufferSource
*///?}

/**
 * Draws [ApolloBeams] with vanilla's own beacon beam (so it renders wherever vanilla does, Vulkan included): from the
 * block up, in the beam's colour, animated with the game time like a beacon's.
 */
object ApolloBeamRenderer {
    /** Matches Lunar Client. */
    private const val HEIGHT = 1024
    private const val SOLID_RADIUS = 0.2f
    private const val GLOW_RADIUS = 0.25f

    fun initialize() {
        // 1.21.11: vanilla flushes entity submissions once, before AFTER_ENTITIES; later ones would wait for the hand pass
        //? if >= 26.1 {
        LevelRenderEvents.COLLECT_SUBMITS.register { context -> submit(context.poseStack(), context.submitNodeCollector()) }
        //?} elif >= 1.21.10 {
        /*WorldRenderEvents.BEFORE_ENTITIES.register { context -> submit(context.matrices(), context.commandQueue()) }
        *///?} else {
        /*WorldRenderEvents.AFTER_ENTITIES.register { context ->
            val pose = context.matrixStack() ?: return@register
            val buffers = context.consumers() ?: return@register
            render(pose, buffers)
        }
        *///?}
    }

    internal class Frame(val camera: Vec3, val gameTime: Long, val partialTick: Float, val range: Double)

    internal fun frame(): Frame? {
        val mc = Minecraft.getInstance()
        val level = mc.level ?: return null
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
        return Frame(position, level.gameTime, partialTick, mc.options.renderDistance().get() * 16.0)
    }

    /** The beams close enough to draw, each with its offset from the camera. */
    private inline fun forEachBeam(frame: Frame, draw: (ApolloBeams.Shown, Double, Double, Double) -> Unit) {
        for (beam in ApolloBeams.shown()) {
            val dx = beam.x - frame.camera.x
            val dz = beam.z - frame.camera.z
            if (abs(dx) > frame.range || abs(dz) > frame.range) continue
            draw(beam, dx, beam.y - frame.camera.y, dz)
        }
    }

    //? if >= 1.21.10 {
    private fun submit(pose: PoseStack, collector: SubmitNodeCollector) {
        val frame = frame() ?: return
        // the same animation time a beacon's render state carries
        val animation = Math.floorMod(frame.gameTime, 40).toFloat() + frame.partialTick
        forEachBeam(frame) { beam, x, y, z ->
            pose.pushPose()
            pose.translate(x, y, z)
            BeaconRenderer.submitBeaconBeam(pose, collector, BeaconRenderer.BEAM_LOCATION, 1f, animation, 0, HEIGHT, beam.argb, SOLID_RADIUS, GLOW_RADIUS)
            pose.popPose()
        }
    }
    //?} else {
    /*private fun render(pose: PoseStack, buffers: MultiBufferSource) {
        val frame = frame() ?: return
        forEachBeam(frame) { beam, x, y, z ->
            pose.pushPose()
            pose.translate(x, y, z)
            BeaconRenderer.renderBeaconBeam(pose, buffers, BeaconRenderer.BEAM_LOCATION, frame.partialTick, 1f, frame.gameTime, 0, HEIGHT, beam.argb, SOLID_RADIUS, GLOW_RADIUS)
            pose.popPose()
        }
    }
    *///?}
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
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// 1.8.9: draws ApolloBeams like vanilla 1.8.9 beacon beams (a turning inner beam and a faint outer glow, with the beacon
// texture scrolling up), from the block to the top of the world. Called after the world border, like Apollo borders.
object ApolloBeamRenderer {
    private val BEAM = Identifier.fromNamespaceAndPath("textures/entity/beacon_beam.png")
    /** Matches Lunar Client. */
    private const val TOP = 255

    fun initialize() {
    }

    @JvmStatic
    fun render(camera: Entity, tickDelta: Float) {
        val beams = ApolloBeams.shown()
        if (beams.isEmpty()) return
        val mc = Minecraft.getInstance()
        val world = mc.level ?: return
        val dispatcher = mc.entityRenderDispatcher
        val range = mc.options.viewDistance * 16.0
        val time = world.gameTime + tickDelta.toDouble()
        val scroll = -time * 0.2 - floor(-time * 0.1)
        mc.textureManager.bind(BEAM)
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT.toFloat())
        GL11.glTexParameterf(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT.toFloat())
        GlStateManager.disableLighting()
        GlStateManager.disableCull()
        GlStateManager.enableBlend()
        GlStateManager.enableTexture()
        val tesselator = Tesselator.getInstance()
        val buffer = tesselator.buffer
        for (beam in beams) {
            val x = beam.x - dispatcher.cameraX
            val z = beam.z - dispatcher.cameraZ
            if (abs(x) > range || abs(z) > range) continue
            val bottom = beam.y - dispatcher.cameraY
            val top = TOP - dispatcher.cameraY
            if (top <= bottom) continue
            val r = (beam.argb shr 16 and 0xFF) / 255f
            val g = (beam.argb shr 8 and 0xFF) / 255f
            val b = (beam.argb and 0xFF) / 255f
            val length = top - bottom
            // inner beam: turning, added on top of what's behind it
            GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO)
            GlStateManager.depthMask(true)
            GlStateManager.color4f(r, g, b, 1f)
            val angle = time * 0.025 * -1.5
            val radius = 0.2
            val v1 = -1.0 + scroll
            val v2 = length * (0.5 / radius) + v1
            val corners = doubleArrayOf(2.356194490192345, 0.7853981633974483, 3.9269908169872414, 5.497787143782138).map {
                doubleArrayOf(x + 0.5 + cos(angle + it) * radius, z + 0.5 + sin(angle + it) * radius)
            }
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX)
            side(buffer, corners[0], corners[1], bottom, top, v1, v2)
            side(buffer, corners[3], corners[2], bottom, top, v1, v2)
            side(buffer, corners[1], corners[3], bottom, top, v1, v2)
            side(buffer, corners[2], corners[0], bottom, top, v1, v2)
            tesselator.end()
            // outer glow: a still, faint square around it
            GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
            GlStateManager.depthMask(false)
            GlStateManager.color4f(r, g, b, 0.125f)
            val glowV2 = length + v1
            val a = doubleArrayOf(x + 0.2, z + 0.2)
            val c = doubleArrayOf(x + 0.8, z + 0.2)
            val d = doubleArrayOf(x + 0.2, z + 0.8)
            val e = doubleArrayOf(x + 0.8, z + 0.8)
            buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX)
            side(buffer, a, c, bottom, top, v1, glowV2)
            side(buffer, e, d, bottom, top, v1, glowV2)
            side(buffer, c, e, bottom, top, v1, glowV2)
            side(buffer, d, a, bottom, top, v1, glowV2)
            tesselator.end()
        }
        GlStateManager.depthMask(true)
        GlStateManager.color4f(1f, 1f, 1f, 1f)
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.disableBlend()
        GlStateManager.enableCull()
    }

    // one face of the beam, between two corners (x, z), from bottom to top
    private fun side(buffer: BufferBuilder, from: DoubleArray, to: DoubleArray, bottom: Double, top: Double, v1: Double, v2: Double) {
        buffer.vertex(from[0], top, from[1]).texture(1.0, v2).nextVertex()
        buffer.vertex(from[0], bottom, from[1]).texture(1.0, v1).nextVertex()
        buffer.vertex(to[0], bottom, to[1]).texture(0.0, v1).nextVertex()
        buffer.vertex(to[0], top, to[1]).texture(0.0, v2).nextVertex()
    }
}
*///?}
