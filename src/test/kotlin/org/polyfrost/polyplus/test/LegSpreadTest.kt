package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.render.LEG_SPLAY
import org.polyfrost.polyplus.client.cosmetics.render.legSpread

class LegSpreadTest {
    private fun spread(right: FloatArray, left: FloatArray) = legSpread(right + left, 0, 3)

    @Test
    fun `boots stay fitted while standing`() {
        assertEquals(0f, spread(floatArrayOf(0f, LEG_SPLAY, LEG_SPLAY), floatArrayOf(0f, -LEG_SPLAY, -LEG_SPLAY)))
    }

    @Test
    fun `boots widen mid stride`() {
        assertTrue(spread(floatArrayOf(0.6f, LEG_SPLAY, LEG_SPLAY), floatArrayOf(-0.6f, -LEG_SPLAY, -LEG_SPLAY)) > 0f)
    }
}
