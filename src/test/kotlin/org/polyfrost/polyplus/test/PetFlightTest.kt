package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.pets.PetCollision
import org.polyfrost.polyplus.client.pets.PetFlight
import org.polyfrost.polyplus.client.pets.PetFootprint

class PetFlightTest {
    private class World(vararg lava: Triple<Int, Int, Int>) : PetFootprint.Probe {
        private val lava = lava.toSet()

        override fun at(x: Int, y: Int, z: Int): Int =
            if (Triple(x, y, z) in lava) PetCollision.DANGER else PetCollision.SAFE
    }

    @Test
    fun `a flying pet moving toward lava sees it before it enters`() {
        val world = World(Triple(2, 64, 0))
        assertEquals(PetCollision.SAFE, PetFootprint.sweep(0.5, 64.2, 0.5, 0.5, 0.0, 0.0, 0.3, 0.6, world))
        assertEquals(PetCollision.DANGER, PetFootprint.sweep(0.5, 64.2, 0.5, 1.4, 0.0, 0.0, 0.3, 0.6, world))
    }

    @Test
    fun `a flying pet diving over lava sees the lava below`() {
        val world = World(Triple(0, 63, 0))
        assertEquals(PetCollision.SAFE, PetFootprint.hazard(0.5, 64.2, 0.5, 0.3, 0.6, world))
        assertEquals(PetCollision.SAFE, PetFootprint.sweep(0.5, 64.2, 0.5, 0.4, 0.0, 0.0, 0.3, 0.6, world))
        assertEquals(PetCollision.DANGER, PetFootprint.sweep(0.5, 64.2, 0.5, 0.0, -0.3, 0.0, 0.3, 0.6, world))
    }

    @Test
    fun `the whole body height is checked along the route`() {
        val world = World(Triple(1, 65, 0))
        assertEquals(PetCollision.SAFE, PetFootprint.sweep(0.5, 64.0, 0.5, 0.6, 0.0, 0.0, 0.3, 0.6, world))
        assertEquals(PetCollision.DANGER, PetFootprint.sweep(0.5, 64.0, 0.5, 0.6, 0.0, 0.0, 0.3, 1.2, world))
    }

    @Test
    fun `a still pet checks the same blocks as before`() {
        val world = World(Triple(0, 63, 0), Triple(1, 64, 0))
        for (y in listOf(63.0, 63.96, 64.0, 64.04, 64.5)) {
            for (x in listOf(0.2, 0.5, 0.75)) {
                assertEquals(
                    PetFootprint.hazard(x, y, 0.5, 0.3, 0.9, world),
                    PetFootprint.sweep(x, y, 0.5, 0.0, 0.0, 0.0, 0.3, 0.9, world),
                )
            }
        }
    }

    private fun tunnel(floor: Int, ceiling: Int, half: Double, height: Double) = PetFlight.Space { x, y, z ->
        y >= floor && y + height <= ceiling + 1.0e-7 && z - half >= 0.0 && z + half <= 1.0
    }

    @Test
    fun `a tall flying pet is recalled into a two block high tunnel`() {
        val spot = DoubleArray(3)
        for (height in listOf(0.6, 1.25, 1.8)) {
            assertTrue(PetFlight.place(3.5, 64.0, 0.5, tunnel(64, 66, 0.25, height), spot), "$height")
            assertTrue(spot[1] >= 64.0 && spot[1] + height <= 66.0 + 1.0e-7, "$height at ${spot[1]}")
        }
    }

    @Test
    fun `a recall under a thin roof stays below it`() {
        val spot = DoubleArray(3)
        for (height in listOf(0.6, 1.25, 1.8)) {
            val space = PetFlight.Space { _, y, _ -> y + height <= 66.0 + 1.0e-7 || y >= 67.0 }
            assertTrue(PetFlight.place(3.5, 64.0, 0.5, space, spot), "$height")
            assertTrue(spot[1] + height <= 66.0 + 1.0e-7, "$height at ${spot[1]}")
        }
    }

    @Test
    fun `a recall in the open keeps the usual height`() {
        val spot = DoubleArray(3)
        assertTrue(PetFlight.place(3.5, 64.0, 0.5, tunnel(64, 90, 0.25, 1.8), spot))
        assertEquals(65.4, spot[1], 1.0e-9)
    }

    @Test
    fun `a wide pet fits a one block wide tunnel at the block centre`() {
        val spot = DoubleArray(3)
        val space = tunnel(64, 66, 0.45, 0.6)
        assertFalse(PetFlight.place(3.2, 64.0, 0.3, space, spot))
        assertTrue(PetFlight.place(PetFlight.centre(3.2), 64.0, PetFlight.centre(0.3), space, spot))
    }

    @Test
    fun `following under a low ceiling aims below it`() {
        assertEquals(0.75, PetFlight.hover(2.0, 2.0, 1.25), 1.0e-9)
        assertEquals(0.0, PetFlight.hover(2.0, 1.5, 1.8), 1.0e-9)
        assertEquals(2.0, PetFlight.hover(2.0, Double.POSITIVE_INFINITY, 1.25), 1.0e-9)
    }
}
