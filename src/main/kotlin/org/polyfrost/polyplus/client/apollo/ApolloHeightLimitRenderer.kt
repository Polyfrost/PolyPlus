package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.Identifier
import net.minecraft.world.phys.Vec3
import org.joml.Matrix4f
import org.joml.Vector3f
import kotlin.math.floor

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
 * Draws the [ApolloHeightLimits] limit as a plane of the world border's force-field texture, in the HUD counter's
 * colour (emissive, so the world's lighting doesn't darken it), over the blocks around the player once
 * they're close to it. It sits on top of the last buildable block and fades out away from the player.
 */
object ApolloHeightLimitRenderer {
    private val TEXTURE = Identifier.withDefaultNamespace("textures/misc/forcefield.png")
    private const val FULL_BRIGHT = 0xF000F0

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
            val plane = plane() ?: return@register
            emit(pose.last(), buffers.getBuffer(RenderType.entityTranslucentEmissive(TEXTURE)), plane)
        }
        *///?}
    }

    private class Plane(val camera: Vec3, val y: Double, val rgb: Int, val alpha: Float)

    private fun plane(): Plane? {
        val player = Minecraft.getInstance().player ?: return null
        val (limit, blocks) = ApolloHeightLimits.shown(player.y) ?: return null
        val frame = ApolloBeamRenderer.frame() ?: return null
        val rgb = ApolloHeightLimits.argb(blocks) and 0xFFFFFF
        return Plane(frame.camera, ApolloHeightLimits.planeY(limit.limit), rgb, ApolloHeightLimits.planeAlpha(blocks))
    }

    //? if >= 1.21.10 {
    private fun submit(pose: PoseStack, collector: SubmitNodeCollector) {
        val plane = plane() ?: return
        //? if >= 1.21.11 {
        val renderType = RenderTypes.entityTranslucentEmissive(TEXTURE)
        //?} else {
        /*val renderType = RenderType.entityTranslucentEmissive(TEXTURE)
        *///?}
        collector.submitCustomGeometry(pose, renderType) { basePose, buffer -> emit(basePose, buffer, plane) }
    }
    //?}

    // one quad per block, each showing a quarter of the texture so it tiles like the world border's (two blocks a repeat)
    private fun emit(pose: PoseStack.Pose, buffer: VertexConsumer, plane: Plane) {
        val matrix = pose.pose()
        val scratch = Vector3f()
        val centerX = floor(plane.camera.x).toInt()
        val centerZ = floor(plane.camera.z).toInt()
        val y = (plane.y - plane.camera.y).toFloat()
        val radius = ApolloHeightLimits.PLANE_RADIUS
        for (bx in centerX - radius..centerX + radius) {
            for (bz in centerZ - radius..centerZ + radius) {
                val u = Math.floorMod(bx, 2) * 0.5f
                val v = Math.floorMod(bz, 2) * 0.5f
                // both windings, so it shows from below (where the player is) whatever the render type culls
                vertex(buffer, matrix, scratch, plane, bx, bz, y, u, v)
                vertex(buffer, matrix, scratch, plane, bx, bz + 1, y, u, v + 0.5f)
                vertex(buffer, matrix, scratch, plane, bx + 1, bz + 1, y, u + 0.5f, v + 0.5f)
                vertex(buffer, matrix, scratch, plane, bx + 1, bz, y, u + 0.5f, v)
                vertex(buffer, matrix, scratch, plane, bx + 1, bz, y, u + 0.5f, v)
                vertex(buffer, matrix, scratch, plane, bx + 1, bz + 1, y, u + 0.5f, v + 0.5f)
                vertex(buffer, matrix, scratch, plane, bx, bz + 1, y, u, v + 0.5f)
                vertex(buffer, matrix, scratch, plane, bx, bz, y, u, v)
            }
        }
    }

    private fun vertex(
        buffer: VertexConsumer,
        matrix: Matrix4f,
        scratch: Vector3f,
        plane: Plane,
        x: Int,
        z: Int,
        y: Float,
        u: Float,
        v: Float,
    ) {
        val dx = x - plane.camera.x
        val dz = z - plane.camera.z
        val alpha = (plane.alpha * ApolloHeightLimits.planeFade(dx, dz) * 255).toInt().coerceIn(0, 255)
        val position = matrix.transformPosition(dx.toFloat(), y, dz.toFloat(), scratch)
        buffer.addVertex(
            position.x, position.y, position.z, (alpha shl 24) or plane.rgb, u, v,
            OverlayTexture.NO_OVERLAY, FULL_BRIGHT, 0f, 1f, 0f,
        )
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import net.minecraft.entity.Entity
import net.minecraft.resource.Identifier
import org.lwjgl.opengl.GL11
import kotlin.math.floor

// 1.8.9: draws the ApolloHeightLimits limit as a plane of the world border's force-field texture around the player once
// they're close to it, in the HUD counter's colour, fading out away from them. Called after the world border.
object ApolloHeightLimitRenderer {
    private val TEXTURE = Identifier("textures/misc/forcefield.png")

    fun initialize() {
    }

    @JvmStatic
    fun render(camera: Entity, tickDelta: Float) {
        val (limit, blocks) = ApolloHeightLimits.shown(camera.y) ?: return
        val mc = Minecraft.getInstance()
        val dispatcher = mc.entityRenderDispatcher
        val argb = ApolloHeightLimits.argb(blocks)
        val r = (argb shr 16 and 0xFF) / 255f
        val g = (argb shr 8 and 0xFF) / 255f
        val b = (argb and 0xFF) / 255f
        val alpha = ApolloHeightLimits.planeAlpha(blocks)
        val y = ApolloHeightLimits.planeY(limit.limit) - dispatcher.cameraY
        val centerX = floor(dispatcher.cameraX).toInt()
        val centerZ = floor(dispatcher.cameraZ).toInt()
        val radius = ApolloHeightLimits.PLANE_RADIUS
        mc.textureManager.bind(TEXTURE)
        GlStateManager.enableBlend()
        GlStateManager.blendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO)
        GlStateManager.depthMask(false)
        GlStateManager.disableCull()
        GlStateManager.disableLighting()
        GlStateManager.disableAlphaTest()
        GlStateManager.shadeModel(GL11.GL_SMOOTH)
        val tesselator = Tesselator.getInstance()
        val buffer = tesselator.buffer
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormat.POSITION_TEX_COLOR)
        fun corner(x: Int, z: Int, u: Double, v: Double) {
            val dx = x - dispatcher.cameraX
            val dz = z - dispatcher.cameraZ
            val a = alpha * ApolloHeightLimits.planeFade(dx, dz)
            buffer.vertex(dx, y, dz).texture(u, v).color(r, g, b, a).nextVertex()
        }
        for (bx in centerX - radius..centerX + radius) {
            for (bz in centerZ - radius..centerZ + radius) {
                val u = Math.floorMod(bx, 2) * 0.5
                val v = Math.floorMod(bz, 2) * 0.5
                corner(bx, bz, u, v)
                corner(bx, bz + 1, u, v + 0.5)
                corner(bx + 1, bz + 1, u + 0.5, v + 0.5)
                corner(bx + 1, bz, u + 0.5, v)
            }
        }
        tesselator.end()
        GlStateManager.shadeModel(GL11.GL_FLAT)
        GlStateManager.enableAlphaTest()
        GlStateManager.enableCull()
        GlStateManager.depthMask(true)
        GlStateManager.disableBlend()
        GlStateManager.color4f(1f, 1f, 1f, 1f)
    }
}
*///?}
