package org.polyfrost.polyplus.test

import com.mojang.blaze3d.platform.InputConstants
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.ui.v1.keybind.KeyModifiers
import org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind
import org.polyfrost.polyplus.client.features.OnboardingFeatures

class FullbrightKeyDefaultTest {
    private fun bind(keys: IntArray?, mouse: IntArray? = null, mods: Byte = KeyModifiers.NONE, duration: Long = 0L) =
        OneConfigKeybind(keys, mouse, mods, duration) { true }

    private fun assertKept(bind: OneConfigKeybind) {
        val keys = bind.keyCodes?.copyOf()
        val mouse = bind.mouseBtns?.copyOf()
        val mods = bind.mods
        assertFalse(OnboardingFeatures.unbindDefaultFullbrightKey(bind))
        assertArrayEquals(keys, bind.keyCodes)
        assertArrayEquals(mouse, bind.mouseBtns)
        assertEquals(mods, bind.mods)
    }

    @Test
    fun `G alone is unbound`() {
        val bind = bind(intArrayOf(InputConstants.KEY_G))
        assertTrue(OnboardingFeatures.unbindDefaultFullbrightKey(bind))
        assertFalse(bind.isBound)
    }

    @Test
    fun `chosen binds are kept`() {
        assertKept(bind(intArrayOf(InputConstants.KEY_K)))
        assertKept(bind(intArrayOf(InputConstants.KEY_G), mods = KeyModifiers.SHIFT))
        assertKept(bind(intArrayOf(InputConstants.KEY_G, InputConstants.KEY_K)))
        assertKept(bind(intArrayOf(InputConstants.KEY_G), intArrayOf(InputConstants.MOUSE_BUTTON_MIDDLE)))
        assertKept(bind(intArrayOf(InputConstants.KEY_G), duration = 500_000_000L))
        assertKept(bind(null))
        assertKept(bind(intArrayOf(InputConstants.KEY_G)).also { it.unresolvedKeyInputs = listOf("key.keyboard.f25") })
    }
}
