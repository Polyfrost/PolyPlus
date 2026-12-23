package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.ShellModal

class ShellModalTest {
    @Test
    fun `small windows fit the controls and previews use the same proportions`() {
        val preferred = 1.3f
        val scale = ShellModal.panelDensity(854f, 480f, preferred)
        assertEquals(0.864f, scale, 0.001f)
        assertEquals(scale / 4, ShellModal.panelDensity(854f / 4, 480f / 4, preferred / 4), 0.001f)
        assertEquals(preferred, ShellModal.panelDensity(1280f, 800f, preferred))
    }
}
