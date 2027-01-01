package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.render.CosmeticScene
import org.polyfrost.polyplus.client.network.http.responses.BodySlot
import kotlin.math.abs

class ShoulderFitTest {
    private fun shoulder(origin: String, size: String) = CosmeticScene(
        """
            {"format_version":"1.12.0","minecraft:geometry":[{"description":{"identifier":"geometry.shoulder","texture_width":32,"texture_height":32},
            "bones":[{"name":"shoulder","pivot":[0,0,0],"cubes":[{"origin":$origin,"size":$size,"uv":[0,0]}]}]}]}
        """.trimIndent(),
        BodySlot.Shoulder, null, 32, 32, 1f,
    )

    @Test
    fun `a pad on the arm moves out past the sleeve`() {
        val scene = shoulder("[-8,22,-3]", "[4,3,6]")
        val shifted = requireNotNull(scene.sleevePositions)
        val positions = scene.skin.positions
        var moved = false
        for (i in shifted.indices) {
            assertTrue(abs(shifted[i]) >= abs(positions[i]), "vertex value $i moved inward")
            if (shifted[i] != positions[i]) moved = true
        }
        assertTrue(moved, "pad did not move off the sleeve")
    }

    @Test
    fun `a model that reaches into the torso stays where it is`() {
        assertNull(shoulder("[-6,12,-7]", "[12,6,13]").sleevePositions)
    }
}
