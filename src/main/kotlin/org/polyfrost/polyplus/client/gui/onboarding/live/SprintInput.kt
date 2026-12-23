package org.polyfrost.polyplus.client.gui.onboarding.live

/** Both players start walking, press together, then release at different points in the same run. */
internal enum class SprintInput(val down: Boolean, val sprinting: Boolean) {
    Walking(false, false),
    Pressed(true, true),
    Toggled(false, true);

    companion object {
        const val CYCLE = 85
        private const val PRESS = 20
        private const val TAP_TICKS = 4
        private const val HOLD_TICKS = 40

        fun at(phase: Int, toggle: Boolean): SprintInput = when {
            phase < PRESS -> Walking
            toggle && phase >= PRESS + TAP_TICKS -> Toggled
            !toggle && phase >= PRESS + HOLD_TICKS -> Walking
            else -> Pressed
        }
    }
}
