package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticScene
import org.polyfrost.polyplus.client.cosmetics.render.LEG_SPLAY
import org.polyfrost.polyplus.client.network.http.responses.BodySlot

class BootFitTest {
    private val boots = """
        {"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":"geometry.boots","texture_width":32,"texture_height":32},
        "bones":[
          {"name":"boot_left","pivot":[0,0,0],"cubes":[{"origin":[-4.24,-0.275,-3.425],"size":[4.25,3.25,5.7],"uv":[0,0]},{"origin":[-4.24,2.975,-2.3],"size":[4.25,5.375,4.575],"uv":[0,8]}]},
          {"name":"boot_right","pivot":[0,0,0],"cubes":[{"origin":[-0.01,-0.275,-3.425],"size":[4.25,3.25,5.7],"uv":[0,0]},{"origin":[-0.01,2.975,-2.3],"size":[4.25,5.375,4.575],"uv":[0,8]}]}
        ]}]}
    """.trimIndent()

    @Test
    fun `boots still meet at the center once vanilla splays the legs`() {
        val skin = CosmeticScene(boots, BodySlot.Boots, null, 32, 32, 1f).skin
        val positions = skin.positions
        val boneX = FloatArray(skin.boneCount)
        for (i in 0 until positions.size / 3) boneX[skin.bones[i]] += positions[i * 3]
        // per height, so overlap on the shaft can't hide a gap at the sole
        val rightInner = HashMap<Int, Float>()
        val leftInner = HashMap<Int, Float>()
        for (i in 0 until positions.size / 3) {
            val x = positions[i * 3]
            val y = positions[i * 3 + 1]
            // vanilla rolls each leg outward about its hip at y = 12, and yaws it so one end of each boot swings out
            val splay = (12f - y + abs(positions[i * 3 + 2])) * LEG_SPLAY
            val height = Math.round(y * 1000f)
            if (boneX[skin.bones[i]] < 0f) rightInner.merge(height, x - splay, ::maxOf) else leftInner.merge(height, x + splay, ::minOf)
        }
        val shared = rightInner.keys intersect leftInner.keys
        assertTrue(shared.isNotEmpty(), "boots share no heights")
        for (height in shared) {
            val gap = leftInner.getValue(height) - rightInner.getValue(height)
            assertTrue(gap <= 0f, "gap of $gap between posed boots at y = ${height / 1000f}")
        }
    }
}
