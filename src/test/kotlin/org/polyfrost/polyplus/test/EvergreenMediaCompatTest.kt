package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.mediasession.MediaFilter
import org.polyfrost.polyplus.compat.EvergreenMediaCompat

class EvergreenMediaCompatTest {
    @Test
    fun `the card follows the sources of the Media Player HUD`() {
        val filter = MediaFilter(listOf("Spotify.exe"), preferMusicApps = false)
        assertEquals(filter, EvergreenMediaCompat.cardFilter(filter))
    }

    @Test
    fun `empty sources keep the default filter`() {
        assertEquals(MediaFilter(), EvergreenMediaCompat.cardFilter(MediaFilter(preferMusicApps = false)))
    }
}
