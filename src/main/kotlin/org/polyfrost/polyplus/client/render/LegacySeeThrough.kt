package org.polyfrost.polyplus.client.render

//? if = 1.8.9 {
/*import com.mojang.blaze3d.platform.GlStateManager
import net.minecraft.client.Minecraft
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.world.entity.LivingEntity
import org.joml.Matrix4f
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.nameplate.render.LegacyCeraShaders
import org.slf4j.LoggerFactory

// Argentum batches entities and draws them last, so wait until after that to draw translucent cosmetics
object LegacySeeThrough {
    private class Pending(val entity: LivingEntity, val matrix: Matrix4f, val draw: Runnable)

    private val LOGGER = LoggerFactory.getLogger("${PolyPlusConstants.ID}/cosmetics")
    private val pending = ArrayList<Pending>()
    private val buffer = BufferUtils.createFloatBuffer(16)
    private var collecting = false

    fun draw(entity: LivingEntity?, draw: Runnable) {
        if (!collecting || entity == null) return draw.run()
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, buffer)
        pending += Pending(entity, Matrix4f(buffer), draw)
    }

    @JvmStatic
    fun beginEntities() {
        collecting = !LegacyCeraShaders.shadowPass()
    }

    @JvmStatic
    fun endEntities(tickDelta: Float) {
        collecting = false
        if (pending.isEmpty()) return
        val dispatcher = Minecraft.getInstance().entityRenderDispatcher
        pending.sortBy { it.matrix.m32() }
        GlStateManager.enableRescaleNormal()
        GlStateManager.enableAlphaTest()
        for (entry in pending) {
            val renderer = dispatcher.getRenderer<LivingEntity>(entry.entity) as LivingEntityRenderer<LivingEntity>
            GlStateManager.pushMatrix()
            GlStateManager.loadIdentity()
            GlStateManager.multMatrix(entry.matrix.get(buffer))
            val tinted = renderer.setupOverlayColor(entry.entity, tickDelta, true)
            try {
                entry.draw.run()
            } catch (ex: RuntimeException) {
                LOGGER.error("Couldn't draw a see-through cosmetic", ex)
            }
            if (tinted) renderer.tearDownOverlayColor()
            GlStateManager.popMatrix()
        }
        GlStateManager.disableRescaleNormal()
        pending.clear()
    }
}
*///?}
