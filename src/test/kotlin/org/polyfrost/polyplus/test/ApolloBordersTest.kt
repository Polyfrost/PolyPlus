package org.polyfrost.polyplus.test

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloBorders
import org.polyfrost.polyplus.client.apollo.ApolloWorld
import org.polyfrost.polyplus.server.apollo.Border

class ApolloBordersTest {
    private fun border(
        id: String = "arena",
        world: String = "world",
        entry: Boolean = false,
        exit: Boolean = false,
        resize: Boolean = false,
        bounds: DoubleArray = doubleArrayOf(-10.0, -10.0, 10.0, 10.0),
        ticks: Int = 0,
    ) = Border.Display(id, world, entry, exit, resize, 0xFFFF0000.toInt(), bounds[0], bounds[1], bounds[2], bounds[3], ticks)

    @AfterEach
    fun clear() {
        ApolloBorders.clear()
        ApolloWorld.current = ""
    }

    @Test
    fun `a border is shown at its bounds`() {
        ApolloBorders.display(border(), 0)
        val shown = ApolloBorders.shown().single()
        assertArrayEquals(doubleArrayOf(-10.0, -10.0, 10.0, 10.0), shown.bounds(0))
    }

    @Test
    fun `a border that may resize moves from its old bounds over the duration`() {
        ApolloBorders.display(border(), 0)
        ApolloBorders.display(border(resize = true, bounds = doubleArrayOf(-20.0, -20.0, 20.0, 20.0), ticks = 20), 1000)
        val shown = ApolloBorders.shown().single()
        assertArrayEquals(doubleArrayOf(-10.0, -10.0, 10.0, 10.0), shown.bounds(1000))
        assertArrayEquals(doubleArrayOf(-15.0, -15.0, 15.0, 15.0), shown.bounds(1500))
        assertArrayEquals(doubleArrayOf(-20.0, -20.0, 20.0, 20.0), shown.bounds(5000))
    }

    @Test
    fun `a border that may not resize jumps to its new bounds`() {
        ApolloBorders.display(border(), 0)
        ApolloBorders.display(border(bounds = doubleArrayOf(-20.0, -20.0, 20.0, 20.0), ticks = 20), 1000)
        assertArrayEquals(doubleArrayOf(-20.0, -20.0, 20.0, 20.0), ApolloBorders.shown().single().bounds(1000))
    }

    @Test
    fun `a move stopped by one border doesn't end inside another`() {
        // the diagonal jumps past the blocked corner, and the arena wall would pull it back into the blocked area
        for (ids in listOf("a" to "b", "b" to "a")) {
            ApolloBorders.clear()
            ApolloBorders.display(border(id = ids.first, entry = true, bounds = doubleArrayOf(8.0, 0.0, 9.99999, 5.0)), 0)
            ApolloBorders.display(border(id = ids.second, exit = true, bounds = doubleArrayOf(-10.0, -10.0, 9.99, 10.0)), 0)
            val move = requireNotNull(ApolloBorders.clampMove(9.5, -0.5, 1.0, 1.0, 0))
            assertTrue(9.5 + move[0] < 9.99 && -0.5 + move[1] < 0.0)
        }
    }

    @Test
    fun `leaving a border too thin to stand in keeps the player in its middle`() {
        ApolloBorders.display(border(exit = true, bounds = doubleArrayOf(0.0, -10.0, 0.001, 10.0)), 0)
        assertArrayEquals(doubleArrayOf(0.0, 0.0), ApolloBorders.clampMove(0.0005, 0.0, 1.0, 0.0, 0), 1.0E-9)
    }

    @Test
    fun `borders in another world are not shown`() {
        ApolloWorld.current = "world_nether"
        ApolloBorders.display(border(world = "world"), 0)
        assertTrue(ApolloBorders.shown().isEmpty())
    }

    @Test
    fun `no-exit stops a move out of the border at the wall`() {
        ApolloBorders.display(border(exit = true), 0)
        val move = requireNotNull(ApolloBorders.clampMove(9.5, 0.0, 2.0, 0.0, 0))
        assertTrue(9.5 + move[0] < 10.0 && 9.5 + move[0] > 9.99)
        assertEquals(0.0, move[1])
    }

    @Test
    fun `no-entry stops a move into the border on the side it came from`() {
        ApolloBorders.display(border(entry = true), 0)
        val move = requireNotNull(ApolloBorders.clampMove(0.0, -10.5, 0.0, 2.0, 0))
        assertTrue(-10.5 + move[1] < -10.0)
        assertEquals(0.0, move[0])
    }

    @Test
    fun `moves that cross no blocking border are left alone`() {
        ApolloBorders.display(border(), 0)
        assertNull(ApolloBorders.clampMove(9.5, 0.0, 2.0, 0.0, 0))
        ApolloBorders.display(border(exit = true), 0)
        assertNull(ApolloBorders.clampMove(0.0, 0.0, 1.0, 1.0, 0))
        assertNull(ApolloBorders.clampMove(0.0, 0.0, 0.0, 0.0, 0))
    }

    @Test
    fun `removing and resetting clear borders`() {
        ApolloBorders.display(border(id = "a"), 0)
        ApolloBorders.display(border(id = "b"), 0)
        assertEquals(2, ApolloBorders.shown().size)
        ApolloBorders.clear()
        assertTrue(ApolloBorders.shown().isEmpty())
    }
}
