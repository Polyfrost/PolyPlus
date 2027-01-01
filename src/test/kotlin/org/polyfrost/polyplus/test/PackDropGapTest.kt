package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.packs.dropGap

class PackDropGapTest {
    private val order = listOf("a", "b", "c", "d", "default")
    private val fixed = order.map { it == "default" }

    private fun drop(y: Float, middles: List<Float?>) = dropGap(order, fixed, middles, y)

    @Test
    fun `a drop below the last visible pack goes above the next one in the list`() = assertEquals("d", drop(99f, listOf(null, 10f, 20f, null, null)))

    @Test
    fun `a drop above the first visible pack stays below the ones scrolled away`() = assertEquals("b", drop(0f, listOf(null, 10f, 20f, null, null)))

    @Test
    fun `a drop at the end stays above the locked packs`() = assertEquals("default", drop(99f, listOf(null, null, 10f, 20f, 30f)))

    @Test
    fun `a drop into an empty list goes to the end`() = assertEquals(null, dropGap(emptyList(), emptyList(), emptyList(), 5f))
}
