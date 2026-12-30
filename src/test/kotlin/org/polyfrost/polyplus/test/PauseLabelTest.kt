package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText

class PauseLabelTest {
    @Test
    fun `symbol buttons use their tooltip`() {
        for (symbol in listOf("●", "■", "||", "▶", "✕", "")) assertEquals("Start Recording", PauseText.label(symbol, "Start Recording"))
    }

    @Test
    fun `symbols stay without a tooltip`() {
        assertEquals("●", PauseText.label("●", null))
        assertEquals("●", PauseText.label("●", " "))
    }

    @Test
    fun `named buttons keep their name`() {
        for (name in listOf("Options", "ゲームに戻る", "3")) assertEquals(name, PauseText.label(name, "Tooltip"))
    }
}
