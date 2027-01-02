package org.polyfrost.polyplus.test

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloBorders
import org.polyfrost.polyplus.client.apollo.ApolloWorld
import org.polyfrost.polyplus.server.apollo.Border
import kotlin.math.abs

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
    fun `a border covers the whole max block and swaps reversed corners`() {
        ApolloBorders.display(border(bounds = doubleArrayOf(10.0, 10.0, -10.0, -10.0)), 0)
        assertArrayEquals(doubleArrayOf(-9.0, -9.0, 10.0, 10.0), ApolloBorders.shown().single().bounds(0))
    }

    @Test
    fun `a border that may resize moves from its old bounds over the duration`() {
        ApolloBorders.display(border(), 0)
        ApolloBorders.display(border(resize = true, bounds = doubleArrayOf(-20.0, -20.0, 20.0, 20.0), ticks = 20), 1000)
        val shown = ApolloBorders.shown().single()
        assertArrayEquals(doubleArrayOf(-10.0, -10.0, 11.0, 11.0), shown.bounds(1000))
        assertArrayEquals(doubleArrayOf(-15.0, -15.0, 16.0, 16.0), shown.bounds(1500))
        assertArrayEquals(doubleArrayOf(-20.0, -20.0, 21.0, 21.0), shown.bounds(5000))
    }

    @Test
    fun `a border that may not resize jumps to its new bounds`() {
        ApolloBorders.display(border(), 0)
        ApolloBorders.display(border(bounds = doubleArrayOf(-20.0, -20.0, 20.0, 20.0), ticks = 20), 1000)
        assertArrayEquals(doubleArrayOf(-20.0, -20.0, 21.0, 21.0), ApolloBorders.shown().single().bounds(1000))
    }

    @Test
    fun `borders in another world are not shown`() {
        ApolloWorld.current = "world_nether"
        ApolloBorders.display(border(world = "world"), 0)
        assertTrue(ApolloBorders.shown().isEmpty())
    }

    // a standing player's box, grown by the move like Lunar Client grows it
    private fun box(x: Double, z: Double, vx: Double, vz: Double) =
        doubleArrayOf(x - 0.3 - abs(vx), z - 0.3 - abs(vz), x + 0.3 + abs(vx), z + 0.3 + abs(vz))

    private fun walls(x: Double, z: Double, vx: Double, vz: Double) = ApolloBorders.walls(x, z, vx, vz, box(x, z, vx, vz), 0)

    @Test
    fun `no-exit puts up the walls the player touches while inside`() {
        ApolloBorders.display(border(exit = true), 0)
        assertArrayEquals(doubleArrayOf(11.0, -10.0, 11.0, 11.0), walls(10.5, 0.0, 0.3, 0.0).single())
        assertTrue(walls(0.0, 0.0, 0.3, 0.0).isEmpty())
    }

    @Test
    fun `no-entry puts up the walls the player touches while outside`() {
        ApolloBorders.display(border(entry = true), 0)
        assertArrayEquals(doubleArrayOf(-10.0, -10.0, 11.0, -10.0), walls(0.0, -10.5, 0.0, 0.3).single())
        assertTrue(walls(10.5, 0.0, 0.3, 0.0).isEmpty())
    }

    @Test
    fun `any border walls off a move that crosses it`() {
        ApolloBorders.display(border(), 0)
        assertTrue(walls(10.5, 0.0, 0.3, 0.0).isEmpty())
        assertEquals(1, walls(10.9, 0.0, 0.3, 0.0).size)
    }

    @Test
    fun `standing still puts up no walls`() {
        ApolloBorders.display(border(exit = true), 0)
        assertTrue(walls(10.9, 0.0, 0.0, 0.0).isEmpty())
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
