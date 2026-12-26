package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.settings.DialogReturn

class DialogReturnTest {
    private val returns = DialogReturn<String>()

    @Test
    fun `nothing to return to without a dialog`() {
        assertNull(returns.take())
    }

    @Test
    fun `returns to the host once`() {
        returns.opened("dialog", "settings")
        assertEquals("settings", returns.take())
        assertNull(returns.take())
    }

    @Test
    fun `a closed dialog no longer redirects`() {
        returns.opened("dialog", "settings")
        returns.closed("dialog")
        assertNull(returns.take())
    }

    @Test
    fun `closing an older dialog keeps the newer one`() {
        returns.opened("first", "settings")
        returns.opened("second", "pause")
        returns.closed("first")
        assertEquals("pause", returns.take())
    }
}
