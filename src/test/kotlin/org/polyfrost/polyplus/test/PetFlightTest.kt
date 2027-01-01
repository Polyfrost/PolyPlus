package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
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

    private fun corridor(half: Double, height: Double, roof: Double = 1.0) = PetFlight.Space { _, y, z ->
        val below = y >= 64.0 && y + height <= 66.0 + 1.0e-7 && z - half >= 0.0 && z + half <= 1.0
        below || y >= 66.0 + roof
    }

    private fun recall(space: PetFlight.Space, z: Double = 0.5): DoubleArray {
        val spot = DoubleArray(3)
        assertTrue(PetFlight.recall(0.5, 64.0, z, Math.toRadians(90.0), space, spot))
        return spot
    }

    @Test
    fun `a tall flying pet is recalled into a two block high tunnel`() {
        for (roof in listOf(1.0, 100.0)) {
            for (height in listOf(0.6, 1.25, 1.8)) {
                val spot = recall(corridor(0.25, height, roof))
                assertTrue(spot[1] >= 64.0 && spot[1] + height <= 66.0 + 1.0e-7, "$height at ${spot[1]}")
            }
        }
    }

    @Test
    fun `a pet as tall as the room is recalled at the owner's feet`() {
        assertEquals(64.0, recall({ _, y, _ -> y >= 64.0 && y + 1.8 <= 65.8 + 1.0e-7 })[1], 1.0e-9)
    }

    @Test
    fun `a recall in the open keeps the usual height`() {
        assertEquals(65.4, recall({ _, _, _ -> true })[1], 1.0e-9)
    }

    @Test
    fun `a wide pet lands at the block centre instead of on the roof`() {
        val spot = recall(corridor(0.3, 1.25), z = 0.8)
        assertEquals(0.5, spot[2], 1.0e-9)
        assertTrue(spot[1] + 1.25 <= 66.0 + 1.0e-7, "${spot[1]}")
    }

    @Test
    fun `the higher spots are used when nothing lower fits`() {
        assertEquals(67.4, recall({ _, y, _ -> y >= 67.0 })[1], 1.0e-9)
    }

    @Test
    fun `following under a low ceiling aims below it`() {
        assertEquals(0.75, PetFlight.hover(2.0, 2.0, 1.25), 1.0e-9)
        assertEquals(0.0, PetFlight.hover(2.0, 1.5, 1.8), 1.0e-9)
        assertEquals(2.0, PetFlight.hover(2.0, Double.POSITIVE_INFINITY, 1.25), 1.0e-9)
    }
}
