package org.polyfrost.polyplus.compat.iris

import net.irisshaders.iris.uniforms.CapturedRenderingState
import org.joml.Matrix4f
import org.joml.Matrix4fc
import org.polyfrost.polyplus.api.lobby.LobbyApi
import kotlin.math.atan

object IrisLobbyVoxy {
    private const val NEAR = 0.05f
    private const val FAR = 48000f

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
