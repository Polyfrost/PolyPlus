package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.pets.PetBrain
import org.polyfrost.polyplus.client.pets.PetMind

class PetBlockingTest {
    @Test
    fun `a pet blocking the view for the settle time reacts`() {
        val mind = PetMind(1L)
        assertFalse(PetBrain.settled(mind, true, 0.0))
        assertFalse(PetBrain.settled(mind, true, 0.2))
        assertTrue(PetBrain.settled(mind, true, 0.3))
    }

    @Test
    fun `a one tick break in the view cone restarts the settle time`() {
        val mind = PetMind(2L)
        PetBrain.settled(mind, true, 0.0)
        PetBrain.settled(mind, true, 0.2)
        assertFalse(PetBrain.settled(mind, false, 0.25))
        assertFalse(PetBrain.settled(mind, true, 0.3))
        assertFalse(PetBrain.settled(mind, true, 0.5))
        assertTrue(PetBrain.settled(mind, true, 0.6))
    }

    @Test
    fun `a block that settles between goal checks is reported on the tick it settles`() {
        val mind = PetMind(3L)
        PetBrain.settled(mind, true, 0.05)
        assertFalse(PetBrain.settled(mind, true, 0.25))
        assertTrue(PetBrain.settled(mind, true, 0.3))
        assertFalse(PetBrain.settled(mind, false, 0.35))
    }
}
