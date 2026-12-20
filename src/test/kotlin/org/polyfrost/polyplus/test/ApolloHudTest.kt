package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloHud
import org.polyfrost.polyplus.client.apollo.ApolloTitles
import org.polyfrost.polyplus.server.apollo.Cooldown
import org.polyfrost.polyplus.server.apollo.Title

class ApolloHudTest {
    private fun line(fadeIn: Long, stay: Long, fadeOut: Long) = Title.Display(true, "", 1f, fadeIn, stay, fadeOut, 1f, 0f)

    @Test
    fun `a short line stays as long as the other one`() {
        assertEquals(Triple(5, 20, 5), ApolloTitles.times(line(250, 1000, 250), 0))
        assertEquals(Triple(5, 70, 5), ApolloTitles.times(line(250, 1000, 250), 4000))
        assertEquals(Triple(5, 20, 5), ApolloTitles.times(line(250, 1000, 250), 1000))
        assertEquals(Triple(10, 70, 20), ApolloTitles.times(line(0, 0, 0), -5000))
    }

    @Test
    fun `cooldown bar fades from the start to the end colour`() {
        val style = Cooldown.Style(0xFF0000, 0x00FF00, null, null)
        assertEquals(0xFFFF0000.toInt(), ApolloHud.barColor(style, 1f))
        assertEquals(0xFF00FF00.toInt(), ApolloHud.barColor(style, 0f))
        assertEquals(0xFFFF0000.toInt(), ApolloHud.barColor(Cooldown.Style(0xFF0000, null, null, null), 0f))
        assertEquals(-1, ApolloHud.barColor(null, 0.5f))
    }
}
