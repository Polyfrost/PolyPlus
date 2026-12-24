package org.polyfrost.polyplus.test

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.server.bindings.CombatBindings

class CombatBindingsTest {
    @AfterEach
    fun reset() {
        CombatBindings.disableBlockMissPenalty = false
        CombatBindings.disableMissPenalty = false
    }

    @Test
    fun `each miss option only applies to its own target`() {
        CombatBindings.disableBlockMissPenalty = true
        assertTrue(CombatBindings.skipsMissDelay(targetingBlock = true))
        assertFalse(CombatBindings.skipsMissDelay(targetingBlock = false))
        CombatBindings.disableBlockMissPenalty = false
        CombatBindings.disableMissPenalty = true
        assertFalse(CombatBindings.skipsMissDelay(targetingBlock = true))
        assertTrue(CombatBindings.skipsMissDelay(targetingBlock = false))
    }
}
