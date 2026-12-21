package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.pets.PetBrain
import org.polyfrost.polyplus.client.pets.PetMind

class PetBlockingTest {
    @Test
    fun `a pet blocking the view for the settle ticks reacts`() {
        val mind = PetMind(1L)
        assertFalse(PetBrain.settled(mind, true, 100))
        assertFalse(PetBrain.settled(mind, true, 104))
        assertTrue(PetBrain.settled(mind, true, 105))
    }

    @Test
    fun `a one tick break in the view cone restarts the settle time`() {
        val mind = PetMind(2L)
        PetBrain.settled(mind, true, 0)
        PetBrain.settled(mind, true, 4)
        assertFalse(PetBrain.settled(mind, false, 5))
        assertFalse(PetBrain.settled(mind, true, 6))
        assertFalse(PetBrain.settled(mind, true, 10))
        assertTrue(PetBrain.settled(mind, true, 11))
    }

    @Test
    fun `a block settles on exactly the fifth tick`() {
        val mind = PetMind(3L)
        PetBrain.settled(mind, true, 0)
        assertTrue(PetBrain.settled(mind, true, 5))
        assertFalse(PetBrain.settled(mind, false, 6))
    }

    @Test
    fun `forgetting a pet restarts the settle time`() {
        val mind = PetMind(4L)
        PetBrain.settled(mind, true, 5000)
        mind.blocked = true
        mind.forget()
        assertFalse(mind.blocked)
        assertFalse(PetBrain.settled(mind, true, 0))
    }
}
