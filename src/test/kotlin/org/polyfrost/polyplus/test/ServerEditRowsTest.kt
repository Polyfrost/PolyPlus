package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.featured.ServerFolders

class ServerEditRowsTest {
    private val addressBottom = 126

    private fun vanilla(height: Int) = listOf(72, 114, 138).map { height / 4 + it }

    private fun essential(height: Int): List<Int> {
        val packs = maxOf(height / 4 + 56, 130)
        val offset = packs - (height / 4 + 56)
        return listOf(packs, packs + 24, height / 4 + 114 + offset, height / 4 + 138 + offset)
    }

    @Test
    fun `tall windows keep the vanilla spacing`() {
        assertEquals(listOf(192, 216, 258, 282), ServerFolders.editScreenRows(vanilla(480), addressBottom, 480))
    }

    @Test
    fun `rows never overlap or leave the window`() {
        for (height in 180..540) {
            for (rows in listOf(vanilla(height), essential(height))) {
                val layout = ServerFolders.editScreenRows(rows, addressBottom, height) ?: continue
                assertEquals(rows.size + 1, layout.size)
                assertTrue(layout.first() >= addressBottom, "$height: $layout")
                assertTrue(layout.zipWithNext().all { (a, b) -> b - a >= 20 }, "$height: $layout")
                assertTrue(layout.last() + 20 <= height, "$height: $layout")
            }
        }
    }

    @Test
    fun `the folder row is left out only when it cannot fit`() {
        assertNull(ServerFolders.editScreenRows(essential(225), addressBottom, 225))
        assertEquals(listOf(126, 146, 166, 186, 206), ServerFolders.editScreenRows(essential(226), addressBottom, 226))
        assertNull(ServerFolders.editScreenRows(vanilla(205), addressBottom, 205))
        assertEquals(listOf(126, 146, 166, 186), ServerFolders.editScreenRows(vanilla(206), addressBottom, 206))
    }
}
