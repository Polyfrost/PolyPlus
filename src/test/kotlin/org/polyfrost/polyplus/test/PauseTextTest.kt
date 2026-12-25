package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.gradle.test.TestBootstrap
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText

class PauseTextTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            TestBootstrap.run()
        }
    }

    @Test
    fun `private use glyphs count as pack glyphs`() {
        assertTrue(PauseText.hasPackGlyphs("\uE001"))
        assertTrue(PauseText.hasPackGlyphs("Leave \uDB80\uDC01"))
    }

    @Test
    fun `text in any language is kept`() {
        for (text in listOf("Back to Game", "Zurück zum Spiel", "ゲームに戻る", "العودة إلى اللعبة", "Quit \uD83D\uDE00")) {
            assertFalse(PauseText.hasPackGlyphs(text), text)
            assertEquals(text, PauseText.of(Component.literal(text)))
        }
    }

    @Test
    fun `pack glyphs are removed from literal labels`() {
        assertEquals("Store", PauseText.of(Component.literal("§a\uE001 Store")))
        assertEquals("", PauseText.of(Component.literal("\uE001\uE002")))
    }
}
//?}
