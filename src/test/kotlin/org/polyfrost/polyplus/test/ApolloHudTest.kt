package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.polyplus.client.apollo.ApolloHud
import org.polyfrost.polyplus.client.apollo.ApolloHudElements
import org.polyfrost.polyplus.client.apollo.ApolloTitles
import org.polyfrost.polyplus.server.apollo.Cooldown
import org.polyfrost.polyplus.server.apollo.Title

@OptIn(ExperimentalOneConfigUiApi::class)
class ApolloHudTest {
    private fun line(fadeIn: Long, stay: Long, fadeOut: Long) = Title.Display(true, "", 1f, fadeIn, stay, fadeOut, 1f, 0f)

    @Test
    fun `a short line stays as long as the other one`() {
        assertEquals(Triple(5, 20, 5), ApolloTitles.times(line(250, 1000, 250), 0))
        assertEquals(Triple(5, 70, 5), ApolloTitles.times(line(250, 1000, 250), 80))
        assertEquals(Triple(5, 20, 5), ApolloTitles.times(line(250, 1000, 250), 20))
        assertEquals(Triple(10, 70, 20), ApolloTitles.times(line(0, 0, 0), 0))
    }

    @Test
    fun `cooldown bar fades from the start to the end colour`() {
        val style = Cooldown.Style(0xFF0000, 0x00FF00, null, null)
        assertEquals(0xFFFF0000.toInt(), ApolloHud.barColor(style, 1f))
        assertEquals(0xFF00FF00.toInt(), ApolloHud.barColor(style, 0f))
        assertEquals(0xFFFF0000.toInt(), ApolloHud.barColor(Cooldown.Style(0xFF0000, null, null, null), 0f))
        assertEquals(-1, ApolloHud.barColor(null, 0.5f))
    }

    @Test
    fun `formatting codes split into coloured runs`() {
        val runs = ApolloHudElements.legacyRuns("§cRed §lbold§rplain")
        assertEquals(listOf("Red ", "bold", "plain"), runs.map { it.text })
        assertEquals(listOf(false, true, false), runs.map { it.bold })
        assertEquals(0xFFFF5555.toInt(), runs[0].color?.argb)
        assertEquals(0xFFFF5555.toInt(), runs[1].color?.argb)
        assertEquals(null, runs[2].color)
        assertEquals(listOf("no codes"), ApolloHudElements.legacyRuns("no codes").map { it.text })
    }
}
