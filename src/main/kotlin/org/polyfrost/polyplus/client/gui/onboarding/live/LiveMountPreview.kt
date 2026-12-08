package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.blaze3d.pipeline.RenderTarget
//?} else {
/*import net.minecraft.client.render.pipeline.RenderTarget
*///?}
//? if >= 1.21.5 {
import com.mojang.blaze3d.systems.RenderSystem
//?} else {
/*import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL30
import org.polyfrost.compose.minecraft.render.RenderTargetFbo
*///?}
import org.polyfrost.compose.render.RenderContext
import org.polyfrost.compose.minecraft.render.OffscreenTarget
import org.polyfrost.compose.minecraft.render.TextureRenderer

/** Fade the visible horse once, including its tack. The terrain and horse share a depth buffer. */
internal class LiveMountBackdrop : AutoCloseable {
    private var terrain: OffscreenTarget? = null
    private var graded: RenderTarget? = null
    var opacity = 1f

    fun beginFrame() { graded = null }

    fun capture(scene: RenderTarget): RenderTarget? {
        val buffer = terrain ?: OffscreenTarget().also { terrain = it }
        if (!buffer.resolve(scene.width, scene.height)) return null
        val copy = buffer.target ?: return null
        //? if >= 1.21.5 {
        val from = scene.colorTexture ?: return null
        val to = copy.colorTexture ?: return null
        RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(from, to, 0, 0, 0, 0, 0, scene.width, scene.height)
        //?} else {
        /*val read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING)
        val draw = GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING)
        val scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST)
        try {
            GL11.glDisable(GL11.GL_SCISSOR_TEST)
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, RenderTargetFbo.getFboId(scene))
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, RenderTargetFbo.getFboId(copy))
            GL30.glBlitFramebuffer(0, 0, scene.width, scene.height, 0, 0, scene.width, scene.height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST)
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read)
            GL30.glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, draw)
            if (scissor) GL11.glEnable(GL11.GL_SCISSOR_TEST)
        }
        *///?}
        return copy
    }

    fun ready(target: RenderTarget) { graded = target }

    fun draw(ctx: RenderContext, width: Float, height: Float) {
        val target = graded ?: return
        (ctx.renderer as? TextureRenderer)?.texture(target, 0f, 0f, width, height, 0f, 1f, 1f, 0f, 1f - opacity)
    }

    override fun close() {
        graded = null
        terrain?.dispose()
        terrain = null
    }
}
