package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.onboarding.flow.GlassModePill

class GlassModePillTest {
    @Test
    fun `taps keep a compact silhouette and settle on either side`() {
        val pill = GlassModePill(0f)
        for (target in listOf(204f, 0f)) {
            repeat(90) {
                pill.step(target, target > 0f, held = false, dt = 1f / 120f)
                assertTrue(pill.right - pill.left in 199f..208f)
                assertTrue(pill.left in -0.1f..204.1f)
            }
            assertTrue(pill.settled(target))
        }
    }

    @Test
    fun `drag deforms the lens and release recovers its width`() {
        val pill = GlassModePill(0f)
        repeat(8) { pill.step(100f, forward = true, held = true, dt = 1f / 120f) }
        assertTrue(pill.right - pill.left > 215f)
        repeat(90) { pill.step(0f, forward = false, held = false, dt = 1f / 120f) }
        assertTrue(pill.settled(0f))
    }
}
