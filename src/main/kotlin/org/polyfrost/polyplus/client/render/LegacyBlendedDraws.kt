package org.polyfrost.polyplus.client.render

//? if = 1.8.9 {
/*import net.minecraft.client.entity.living.player.ClientPlayerEntity
import net.minecraft.client.render.entity.PlayerRenderer
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.resources.Identifier
import org.lwjgl.BufferUtils
import org.lwjgl.opengl.GL11
import org.polyfrost.polyplus.client.nameplate.render.LegacyCeraShaders
import org.polyfrost.polyplus.mixin.client.cosmetics.LivingEntityRendererInvoker

// Holds the blended parts of player layers until the player bodies are drawn. Argentum's entity instancing draws bodies
// after every entity's layers, so a blended layer drawn in place writes depth first and cuts holes in the body.
internal object LegacyBlendedDraws {
    private class Draw {
        val matrix = BufferUtils.createFloatBuffer(16)
        lateinit var texture: Identifier
        var renderer: PlayerRenderer? = null
        var player: ClientPlayerEntity? = null
        var tickDelta = 0f
        var floats = FloatArray(0)
        var ints = IntArray(0)
        var vertices = 0
    }

    private val draws = LateDraws(::Draw)
    private var renderer: PlayerRenderer? = null
    private var player: ClientPlayerEntity? = null
    private var tickDelta = 0f

    val holding: Boolean
        get() = player != null

    @JvmStatic
    fun open() = draws.open()

    @JvmStatic
    fun discard() = draws.discard()

    inline fun layer(renderer: PlayerRenderer, player: ClientPlayerEntity, tickDelta: Float, render: () -> Unit) {
        enter(renderer, player, tickDelta)
        try {
            render()
        } finally {
            exit()
        }
    }

    fun enter(renderer: PlayerRenderer, player: ClientPlayerEntity, tickDelta: Float) {
        if (!draws.isOpen) return
        this.renderer = renderer
        this.player = player
        this.tickDelta = tickDelta
    }

    fun exit() {
        renderer = null
        player = null
    }

    fun hold(texture: Identifier, floats: FloatArray, floatCount: Int, ints: IntArray, intCount: Int, vertices: Int) {
        if (vertices == 0) return
        val draw = draws.next()
        draw.matrix.clear()
        // Argentum delays matrix changes and only applies them for reads that go through GlStateManager
        GlStateManager.getFloat(GL11.GL_MODELVIEW_MATRIX, draw.matrix)
        draw.texture = texture
        draw.renderer = renderer
        draw.player = player
        draw.tickDelta = tickDelta
        if (draw.floats.size < floatCount) draw.floats = FloatArray(floatCount)
        if (draw.ints.size < intCount) draw.ints = IntArray(intCount)
        floats.copyInto(draw.floats, 0, 0, floatCount)
        ints.copyInto(draw.ints, 0, 0, intCount)
        draw.vertices = vertices
    }

    @JvmStatic
    fun close() {
        if (!draws.isOpen) return
        var started = false
        draws.close { draw ->
            if (!started) {
                started = true
                GlStateManager.enableLighting()
                GlStateManager.enableRescaleNormal()
                GlStateManager.enableAlphaTest()
                GlStateManager.enableDepthTest()
                GlStateManager.depthMask(true)
                GlStateManager.color4f(1f, 1f, 1f, 1f)
            }
            replay(draw)
        }
        if (started) GlStateManager.disableRescaleNormal()
    }

    private fun replay(draw: Draw) {
        val renderer = draw.renderer as LivingEntityRendererInvoker
        val player = draw.player ?: return
        draw.renderer = null
        draw.player = null
        LegacyCeraShaders.nextEntity(player)
        val tinted = renderer.`polyplus$setupOverlayColor`(player, draw.tickDelta, true)
        GlStateManager.pushMatrix()
        try {
            draw.matrix.rewind()
            GlStateManager.loadIdentity()
            GlStateManager.multMatrix(draw.matrix)
            VertexConsumer.drawHeld(draw.texture, draw.floats, draw.ints, draw.vertices)
        } finally {
            GlStateManager.popMatrix()
            if (tinted) renderer.`polyplus$tearDownOverlayColor`()
        }
    }
}
*///?}
