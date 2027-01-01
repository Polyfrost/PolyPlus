package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.lobbyshell.withPinnedLast

class QuickRowsTest {
    @Test
    fun `the pinned item replaces the last tile when the row is full`() {
        assertEquals(listOf("a", "b", "pinned"), withPinnedLast(listOf("a", "b", "c"), "pinned"))
    }

    @Test
    fun `the pinned item follows a row with room left`() {
        assertEquals(listOf("a", "pinned"), withPinnedLast(listOf("a"), "pinned"))
        assertEquals(listOf("pinned"), withPinnedLast(emptyList(), "pinned"))
    }
}
