package org.polyfrost.polyplus.test

import com.mojang.blaze3d.platform.InputConstants
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeyModifiers
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.polyplus.client.moveOffOldSocialsDefault
import kotlin.experimental.or

class SocialsKeybindMigrationTest {

    private fun bind(keys: IntArray?, mouse: IntArray?, mods: Byte, duration: Long = 0L) =
        OneConfigKeybind(keys, mouse, mods, duration) { true }

    private fun assertUntouched(keys: IntArray?, mouse: IntArray?, mods: Byte, duration: Long = 0L) {
        val bind = bind(keys?.copyOf(), mouse?.copyOf(), mods, duration)
        assertFalse(moveOffOldSocialsDefault(bind))
        assertArrayEquals(keys, bind.keyCodes)
        assertArrayEquals(mouse, bind.mouseBtns)
        assertEquals(mods, bind.mods)
        assertEquals(duration, bind.durationNanos)
    }

    @Test
    fun `the old Shift + grave default moves to Shift + K and nothing else changes`() {
        val bind = bind(intArrayOf(InputConstants.KEY_GRAVE), null, KeyModifiers.SHIFT)
        assertTrue(moveOffOldSocialsDefault(bind))
        assertArrayEquals(intArrayOf(InputConstants.KEY_K), bind.keyCodes)
        assertNull(bind.mouseBtns)
        assertEquals(KeyModifiers.SHIFT, bind.mods)
        assertEquals(0L, bind.durationNanos)
    }

    @Test
    fun `an empty mouse list still counts as the old default`() {
        val bind = bind(intArrayOf(InputConstants.KEY_GRAVE), intArrayOf(), KeyModifiers.SHIFT)
        assertTrue(moveOffOldSocialsDefault(bind))
        assertArrayEquals(intArrayOf(InputConstants.KEY_K), bind.keyCodes)
    }

    @Test
    fun `the new default is left alone`() {
        assertUntouched(intArrayOf(InputConstants.KEY_K), null, KeyModifiers.SHIFT)
    }

    @Test
    fun `custom binds are left alone`() {
        assertUntouched(intArrayOf(InputConstants.KEY_GRAVE), null, KeyModifiers.NONE)
        assertUntouched(intArrayOf(InputConstants.KEY_GRAVE), null, KeyModifiers.SHIFT or KeyModifiers.CTRL)
        assertUntouched(intArrayOf(InputConstants.KEY_GRAVE), null, KeyModifiers.SHIFT, 500_000_000L)
        assertUntouched(intArrayOf(InputConstants.KEY_GRAVE, InputConstants.KEY_K), null, KeyModifiers.SHIFT)
        assertUntouched(intArrayOf(InputConstants.KEY_GRAVE), intArrayOf(InputConstants.MOUSE_BUTTON_MIDDLE), KeyModifiers.SHIFT)
        assertUntouched(intArrayOf(InputConstants.KEY_TAB), null, KeyModifiers.SHIFT)
        assertUntouched(intArrayOf(InputConstants.KEY_P), null, KeyModifiers.SHIFT)
        assertUntouched(null, intArrayOf(InputConstants.MOUSE_BUTTON_MIDDLE), KeyModifiers.NONE)
        assertUntouched(null, null, KeyModifiers.NONE)
    }

    @Test
    fun `a bind with inputs this version cannot resolve is left alone`() {
        val bind = bind(intArrayOf(InputConstants.KEY_GRAVE), null, KeyModifiers.SHIFT)
        bind.unresolvedKeyInputs = listOf("key.keyboard.f25")
        assertFalse(moveOffOldSocialsDefault(bind))
        assertArrayEquals(intArrayOf(InputConstants.KEY_GRAVE), bind.keyCodes)
    }
}
