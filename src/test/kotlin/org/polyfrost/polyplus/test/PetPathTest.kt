package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.pets.PetBounds
import org.polyfrost.polyplus.client.pets.PetCollision
import org.polyfrost.polyplus.client.pets.PetFlight
import org.polyfrost.polyplus.client.pets.PetPath
import org.polyfrost.polyplus.client.pets.PetSpace
import kotlin.math.floor

class PetPathTest {
    /** A corridor along x that is one block wide, with the floor and ceiling given per block. */
    private class Corridor(private val floorAt: (Int) -> Double, private val ceilingAt: (Int) -> Double) : PetSpace {
        override fun loaded(x: Double, y: Double, z: Double): Boolean = true

        override fun overlaps(x: Double, y: Double, z: Double, halfWidth: Double, height: Double): Boolean =
            z - halfWidth < -EPSILON || z + halfWidth > 1.0 + EPSILON ||
                columns(x, halfWidth).any { y < floorAt(it) - EPSILON || y + height > ceilingAt(it) + EPSILON }

        override fun surface(x: Double, z: Double, halfWidth: Double, height: Double, top: Double, bottom: Double): Double =
            columns(x, halfWidth).map(floorAt)
                .filter { it in bottom - EPSILON..top + EPSILON && !overlaps(x, it, z, halfWidth, height) }
                .maxOrNull() ?: Double.NaN

        override fun hazard(x: Double, y: Double, z: Double, halfWidth: Double, height: Double): Int = PetCollision.SAFE

        private fun columns(x: Double, halfWidth: Double): IntRange =
            floor(x - halfWidth + EPSILON).toInt()..floor(x + halfWidth - EPSILON).toInt()
    }

    private fun corridor(floor: Double, room: Double) = Corridor({ floor }, { floor + room })

    private fun path(space: PetSpace, height: Double, flying: Boolean = true, fromY: Double = 64.0, toY: Double = fromY): PetPath {
        val path = PetPath()
        path.start(space, 0.5, fromY, 0.5, 8.5, toY, 0.5, flying, false, 0.25, height)
        path.step(100_000)
        return path
    }

    private fun assertCrosses(space: PetSpace, height: Double, flying: Boolean = true, fromY: Double = 64.0, toY: Double = fromY) {
        val path = path(space, height, flying, fromY, toY)
        assertTrue(path.reached, "height $height, flying $flying")
        val lift = if (flying) PetPath.FLY_LIFT else 0.0
        for (i in 0 until path.count) {
            assertFalse(space.overlaps(path.x(i), path.y(i) + lift, path.z(i), 0.25, height), "height $height at ${path.x(i)}, ${path.y(i)}")
        }
    }

    @Test
    fun `tall flying pets cross a two block corridor on any floor`() {
        for (height in TALL) {
            for (layer in listOf(0.0, CARPET)) {
                assertCrosses(Corridor({ 64.0 + layer }, { 66.0 }), height, fromY = 64.0 + layer)
            }
            assertCrosses(corridor(64.5, 2.0), height, fromY = 64.6)
        }
    }

    @Test
    fun `tall flying pets cross a floor with carpet and slabs in places`() {
        for (height in TALL) {
            assertCrosses(Corridor({ if (it % 3 == 1) 64.0 + CARPET else 64.0 }, { 66.0 }), height)
            assertCrosses(Corridor({ if (it % 3 == 1) 64.5 else 64.0 }, { 67.0 }), height)
        }
    }

    @Test
    fun `a flying pet needs room to rise before a step`() {
        for (height in TALL) {
            val step = Corridor({ if (it >= 4) 64.5 else 64.0 }, { if (it >= 4) 66.5 else 66.0 })
            assertFalse(path(step, height, toY = 64.5).reached)
            assertCrosses(Corridor({ if (it >= 4) 64.5 else 64.0 }, { 66.5 }), height, toY = 64.5)
        }
    }

    @Test
    fun `a flying pet doesn't pass through a thin floor`() {
        val floors = object : PetSpace by corridor(64.0, 4.0) {
            override fun overlaps(x: Double, y: Double, z: Double, halfWidth: Double, height: Double): Boolean =
                z - halfWidth < 0.0 || z + halfWidth > 1.0 || y < 64.0 || y + height > 68.0 || y < 65.0 && y + height > 64.8125
        }
        assertFalse(path(floors, 0.6, toY = 66.5).reached)
    }

    @Test
    fun `pets follow through gaps their owner fits in`() {
        for (height in TALL) {
            for (room in listOf(1.5, 1.0)) {
                val gap = Corridor({ 64.0 }, { if (it in 3..5) 64.0 + room else 70.0 })
                val carpeted = Corridor({ if (it == 4) 64.0 + CARPET else 64.0 }, { if (it in 3..5) 64.0 + room else 70.0 })
                val fitted = PetBounds.fit(room, 0.6, height)
                for (flying in listOf(true, false)) {
                    assertFalse(path(gap, height, flying).reached)
                    assertCrosses(gap, fitted, flying)
                    assertCrosses(carpeted, fitted, flying)
                }
            }
        }
    }

    @Test
    fun `flying pets are recalled into gaps their owner fits in`() {
        for (height in TALL) {
            for (room in listOf(1.5, 1.0)) {
                val gap = corridor(64.0, room)
                val fitted = PetBounds.fit(room, 0.6, height)
                val spot = DoubleArray(3)
                assertTrue(PetFlight.recall(0.5, 64.0, 0.5, Math.toRadians(90.0), { x, y, z -> !gap.overlaps(x, y, z, 0.25, fitted) }, spot))
                assertTrue(spot[1] >= 64.0 && spot[1] + fitted <= 64.0 + room + EPSILON, "$fitted at ${spot[1]}")
            }
        }
    }

    @Test
    fun `the box only shrinks when the owner has less room than the model`() {
        assertEquals(1.76, PetBounds.fit(Double.POSITIVE_INFINITY, 0.6, 1.76))
        assertEquals(1.8, PetBounds.fit(2.0, 0.6, 1.8), 1.0e-9)
        assertTrue(PetBounds.fit(1.5, 0.6, 1.76) <= 1.5)
        assertEquals(0.6, PetBounds.fit(0.6, 0.6, 1.76), 1.0e-9)
        assertEquals(1.2, PetBounds.fit(1.0, 1.2, 1.76), 1.0e-9)
    }

    private companion object {
        const val EPSILON = 1.0e-7
        const val CARPET = 1.0 / 16.0
        val TALL = listOf(1.59, 1.76)
    }
}
