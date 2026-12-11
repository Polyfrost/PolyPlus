package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.render.particleQuadUv

class ParticleQuadUvTest {
    private fun quadNormals(vararg normal: Float): FloatArray = FloatArray(12) { normal[it % 3] }

    private fun quadUvs(u0: Float, v0: Float, u1: Float, v1: Float) = floatArrayOf(u0, v0, u1, v0, u1, v1, u0, v1)

    @Test
    fun `particles stacked in one texture give the first quad's area`() {
        val normals = quadNormals(0f, 0f, -1f) + quadNormals(0f, 0f, -1f)
        val uvs = quadUvs(0f, 0f, 0.3125f, 0.3125f) + quadUvs(0f, 0.3125f, 0.3125f, 0.625f)
        assertArrayEquals(floatArrayOf(0f, 0f, 0.3125f, 0.3125f), particleQuadUv(normals, uvs))
    }

    @Test
    fun `a two-sided quad still counts as flat`() {
        val normals = quadNormals(0f, 0f, -1f) + quadNormals(0f, 0f, 1f)
        val uvs = quadUvs(0.5f, 0f, 0.25f, 0.5f) + quadUvs(0.25f, 0f, 0.5f, 0.5f)
        assertArrayEquals(floatArrayOf(0.25f, 0f, 0.5f, 0.5f), particleQuadUv(normals, uvs))
    }

    @Test
    fun `quads facing different ways make a model`() {
        val normals = quadNormals(0f, 0f, -1f) + quadNormals(1f, 0f, 0f)
        val uvs = quadUvs(0f, 0f, 0.5f, 0.5f) + quadUvs(0.5f, 0f, 1f, 0.5f)
        assertNull(particleQuadUv(normals, uvs))
    }
}
