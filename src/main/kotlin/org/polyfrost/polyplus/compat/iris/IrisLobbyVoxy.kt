package org.polyfrost.polyplus.compat.iris

import net.irisshaders.iris.uniforms.CapturedRenderingState
import net.minecraft.client.Minecraft
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL12
import org.lwjgl.opengl.GL15
import org.lwjgl.opengl.GL21
import org.lwjgl.opengl.GL30
import org.lwjgl.system.MemoryUtil
import org.polyfrost.polyplus.api.lobby.LobbyApi
import org.polyfrost.polyplus.client.lobby.LobbyCompat
import java.util.function.IntSupplier
import kotlin.math.atan
import kotlin.math.roundToInt

object IrisLobbyVoxy {
    private const val NEAR = 0.05f
    private const val FAR = 48000f

    //? if >= 26.2 {
    private const val DEFAULT_FAR_DEPTH = 0f
    //?} else {
    /*private const val DEFAULT_FAR_DEPTH = 1f
    *///?}

    private val UNPACK_STATE = intArrayOf(GL11.GL_UNPACK_ALIGNMENT, GL11.GL_UNPACK_ROW_LENGTH, GL11.GL_UNPACK_SKIP_ROWS, GL11.GL_UNPACK_SKIP_PIXELS)

    private var depthTexture = 0
    private var depthWidth = 0
    private var depthHeight = 0

    @JvmStatic
    fun projection(original: Matrix4f): Matrix4f = if (stands(original)) lobbyProjection() ?: original else original

    @JvmStatic
    fun modelView(original: Matrix4f): Matrix4f {
        if (!stands(original)) return original
        return Matrix4f(CapturedRenderingState.INSTANCE.gbufferModelView ?: return original)
    }

    @JvmStatic
    fun viewProjection(original: Matrix4f): Matrix4f {
        if (!stands(original)) return original
        val view = CapturedRenderingState.INSTANCE.gbufferModelView ?: return original
        return lobbyProjection()?.mul(view) ?: original
    }

    @JvmStatic
    fun depth(original: IntSupplier): IntSupplier = IntSupplier {
        val texture = original.asInt
        if (texture != 0 || !LobbyApi.isRendering()) texture else farDepth()
    }

    @JvmStatic
    fun release() {
        if (depthTexture == 0) return
        GL11.glDeleteTextures(depthTexture)
        depthTexture = 0
    }

    private fun farDepth(): Int {
        val target = LobbyCompat.mainTarget(Minecraft.getInstance().gameRenderer)
        if (depthTexture != 0 && depthWidth == target.width && depthHeight == target.height) return depthTexture
        release()
        depthWidth = target.width
        depthHeight = target.height
        val pixels = MemoryUtil.memAlloc(depthWidth * depthHeight)
        try {
            MemoryUtil.memSet(MemoryUtil.memAddress(pixels), (voxyClearDepth() * 255f).roundToInt(), pixels.capacity().toLong())
            val bound = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D)
            val unpackBuffer = GL11.glGetInteger(GL21.GL_PIXEL_UNPACK_BUFFER_BINDING)
            val unpack = UNPACK_STATE.map { GL11.glGetInteger(it) }
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, 0)
            UNPACK_STATE.forEach { GL11.glPixelStorei(it, if (it == GL11.GL_UNPACK_ALIGNMENT) 1 else 0) }
            depthTexture = GL11.glGenTextures()
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, depthTexture)
            // Iris samples it with a mipmapped sampler, so a single level must count as complete.
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 0)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST)
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST)
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_R8, depthWidth, depthHeight, 0, GL11.GL_RED, GL11.GL_UNSIGNED_BYTE, pixels)
            UNPACK_STATE.forEachIndexed { i, it -> GL11.glPixelStorei(it, unpack[i]) }
            GL15.glBindBuffer(GL21.GL_PIXEL_UNPACK_BUFFER, unpackBuffer)
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, bound)
        } finally {
            MemoryUtil.memFree(pixels)
        }
        return depthTexture
    }

    private fun voxyClearDepth(): Float = runCatching {
        val type = Class.forName("me.cortex.voxy.client.core.RenderProperties")
        val properties = type.getMethod("getRenderProperties").invoke(null)
        type.getMethod("clearDepth").invoke(properties) as Float
    }.getOrDefault(DEFAULT_FAR_DEPTH)

    private fun stands(matrix: Matrix4f): Boolean =
        (matrix.properties() and Matrix4fc.PROPERTY_IDENTITY.toInt()) != 0 && LobbyApi.isRendering()

    private fun lobbyProjection(): Matrix4f? {
        val projection = CapturedRenderingState.INSTANCE.gbufferProjection ?: return null
        val m00 = projection.m00()
        val m11 = projection.m11()
        if (m00 == 0f || m11 == 0f) return null
        return Matrix4f().setPerspective(2f * atan(1f / m11), m11 / m00, NEAR, FAR)
    }
}
