package org.polyfrost.polyplus.client.apollo

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.client.render.vertex.BufferBuilder
import net.minecraft.client.render.vertex.DefaultVertexFormat
import net.minecraft.client.render.vertex.Tesselator
import net.minecraft.entity.Entity
import net.minecraft.resource.Identifier
import org.lwjgl.opengl.GL11
import kotlin.math.abs

// 1.8.9: draws Apollo borders like the vanilla world border (the same animated force-field texture), in the border's
// colour, fading in as the player gets near.
object ApolloBorderRenderer {
    private val FORCEFIELD = Identifier("textures/misc/forcefield.png")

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
