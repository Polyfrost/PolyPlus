package org.polyfrost.polyplus.test

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.server.bindings.CombatBindings

class CombatBindingsTest {
    @AfterEach
    fun reset() {
        CombatBindings.disableBlockMissPenalty = false
    }

    @Test
    fun `block miss penalty only goes away for blocks and misses`() {
        assertEquals(10, CombatBindings.missTime(10, targetingBlock = true))
        CombatBindings.disableBlockMissPenalty = true
        assertEquals(0, CombatBindings.missTime(10, targetingBlock = true))
        assertEquals(10, CombatBindings.missTime(10, targetingBlock = false))
        assertEquals(9_000, CombatBindings.missTime(9_000, targetingBlock = true))
    }
}
