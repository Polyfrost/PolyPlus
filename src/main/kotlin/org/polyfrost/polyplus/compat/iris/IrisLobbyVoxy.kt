package org.polyfrost.polyplus.compat.iris

import net.irisshaders.iris.uniforms.CapturedRenderingState
import net.minecraft.client.Minecraft
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.lwjgl.opengl.GL
import org.lwjgl.opengl.GL11
import org.lwjgl.opengl.GL30
import org.lwjgl.opengl.GL44
import org.lwjgl.opengl.GL45
import org.polyfrost.polyplus.api.lobby.LobbyApi
import org.polyfrost.polyplus.client.lobby.LobbyCompat
import java.util.function.IntSupplier
import kotlin.math.atan

object IrisLobbyVoxy {
    private const val NEAR = 0.05f
    private const val FAR = 48000f

    //? if >= 26.2 {
    private const val DEFAULT_FAR_DEPTH = 0f
    //?} else {
    /*private const val DEFAULT_FAR_DEPTH = 1f
    *///?}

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
        if (!GL.getCapabilities().OpenGL45) return 0
        val target = LobbyCompat.mainTarget(Minecraft.getInstance().gameRenderer)
        if (depthTexture != 0 && depthWidth == target.width && depthHeight == target.height) return depthTexture
        release()
        depthWidth = target.width
        depthHeight = target.height
        depthTexture = GL45.glCreateTextures(GL11.GL_TEXTURE_2D)
        GL45.glTextureStorage2D(depthTexture, 1, GL30.GL_R8, depthWidth, depthHeight)
        GL44.glClearTexImage(depthTexture, 0, GL11.GL_RED, GL11.GL_FLOAT, floatArrayOf(voxyClearDepth()))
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
