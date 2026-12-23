package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.render.LateDraws

class LateDrawsTest {
    private class Entry(var name: String = "")

    private fun LateDraws<Entry>.drained() = buildList { close { add(it.name) } }

    @Test
    fun `entries come back in order only when the pass closes`() {
        val draws = LateDraws(::Entry)
        draws.open()
        draws.next().name = "wings"
        draws.next().name = "aura"
        assertEquals(listOf("wings", "aura"), draws.drained())
        assertFalse(draws.isOpen)
        assertEquals(emptyList<String>(), draws.drained())
    }

    @Test
    fun `a pass that never closed does not leak into the next one`() {
        val draws = LateDraws(::Entry)
        draws.open()
        draws.next().name = "stale"
        draws.open()
        draws.next().name = "aura"
        assertEquals(listOf("aura"), draws.drained())
    }
}
