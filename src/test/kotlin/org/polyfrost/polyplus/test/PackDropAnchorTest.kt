package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.packs.dropAnchor

class PackDropAnchorTest {
    private val selected = listOf("hidden1", "a", "hidden2", "b", "hidden3", "default")
    private val movable = selected.toSet() - "default"

    private fun drop(gap: String?, shown: Set<String> = setOf("a", "b"), moving: List<String> = listOf("new")) =
        dropAnchor(selected, movable, shown, moving, gap)

    @Test
    fun `a drop at the top goes above packs hidden over it`() = assertEquals("hidden1", drop("a"))

    @Test
    fun `a drop between two shown packs goes above the hidden ones between them`() = assertEquals("hidden2", drop("b"))

    @Test
    fun `a drop at the end goes right below the last shown pack`() = assertEquals("hidden3", drop(null))

    @Test
    fun `a drop with no shown packs goes to the top`() = assertEquals("hidden1", drop(null, shown = emptySet()))

    @Test
    fun `a drop with every pack shown goes to its gap`() = selected.forEach { assertEquals(it, drop(it, shown = selected.toSet())) }

    @Test
    fun `a moved pack does not count as the pack over the gap`() = assertEquals("hidden2", drop(null, moving = listOf("b")))

    @Test
    fun `a drop stays above a locked pack when nothing else is left`() =
        assertEquals("default", dropAnchor(listOf("a", "default"), setOf("a"), setOf("a", "default"), listOf("a"), "default"))
}
