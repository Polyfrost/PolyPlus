package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.onboarding.live.SprintInput

class SprintInputTest {
    @Test
    fun bothPlayersPressTogetherButOnlyToggleKeepsRunningAfterRelease() {
        repeat(SprintInput.CYCLE * 2) { tick ->
            val phase = tick % SprintInput.CYCLE
            val hold = SprintInput.at(phase, false)
            val toggle = SprintInput.at(phase, true)
            assertEquals(phase in 20..59, hold.down)
            assertEquals(hold.down, hold.sprinting)
            assertEquals(phase in 20..23, toggle.down)
            assertEquals(phase >= 20, toggle.sprinting)
        }
    }
}
