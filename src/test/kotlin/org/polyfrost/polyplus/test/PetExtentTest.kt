package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.pets.PetExtent
import kotlin.math.max

class PetExtentTest {
    @Test
    fun `span is the widest a long off-center pet gets while turning`() {
        val pet = PetExtent(minX = -0.3f, maxX = 0.5f, minZ = -1.2f, maxZ = 0.4f, top = 1f)
        var widest = 0f
        for (degrees in 0 until 360) {
            val yaw = Math.toRadians(degrees.toDouble()).toFloat()
            widest = max(widest, pet.reach(yaw, 1f, 0f) + pet.reach(yaw, -1f, 0f))
        }
        assertEquals(widest, pet.span, 0.001f)
    }
}
