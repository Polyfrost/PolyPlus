package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
//? if > 1.8.9 {
import net.minecraft.client.resources.language.ClientLanguage
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.PackLocationInfo
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.PathPackResources
import net.minecraft.server.packs.repository.PackSource
import net.minecraft.server.packs.resources.MultiPackResourceManager
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.gradle.test.TestBootstrap
import org.polyfrost.polyplus.client.gui.pausescreen.ClientTranslationsAccess
import java.nio.file.Path
import java.util.Optional
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
//?}

class PauseTextTest {
    @Test
    fun `private use glyphs count as pack glyphs`() {
        assertTrue(PauseText.hasPackGlyphs("\uE001"))
        assertTrue(PauseText.hasPackGlyphs("Leave \uDB80\uDC01"))
    }

    @Test
    fun `text in any language is kept`() {
        for (text in listOf("Back to Game", "Zurück zum Spiel", "ゲームに戻る", "العودة إلى اللعبة", "Quit \uD83D\uDE00")) {
            assertFalse(PauseText.hasPackGlyphs(text), text)
            //? if > 1.8.9 {
            assertEquals(text, PauseText.of(Component.literal(text)))
            //?} else {
            /*assertEquals(text, PauseText.of(text, "Vanilla"))
            *///?}
        }
    }

    //? if > 1.8.9 {
    @TempDir
    lateinit var packs: Path

    private fun pack(id: String, source: PackSource, label: String): PathPackResources {
        val root = packs.resolve(id)
        root.resolve("assets/minecraft/lang").createDirectories().resolve("en_us.json").writeText("""{"$KEY": "$label"}""")
        return PathPackResources(PackLocationInfo(id, Component.literal(id), source, Optional.empty()), root)
    }

    private fun clientTranslation(vararg packs: PathPackResources): String? =
        MultiPackResourceManager(PackType.CLIENT_RESOURCES, packs.toList()).use { manager ->
            val language = ClientLanguage.loadFrom(manager, listOf("en_us"), false)
            (language as ClientTranslationsAccess).`polyplus$clientTranslation`(KEY)
        }

    @Test
    fun `glyphs from the player's pack don't replace the vanilla text`() {
        assertEquals("Back to Game", clientTranslation(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("user", PackSource.DEFAULT, "\uE001")))
    }

    @Test
    fun `plain text from the player's pack is used`() {
        assertEquals("Resume", clientTranslation(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("user", PackSource.DEFAULT, "Resume")))
    }

    @Test
    fun `text from a server's pack is not used`() {
        assertEquals("Back to Game", clientTranslation(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("server", PackSource.SERVER, "Resume")))
    }

    @Test
    fun `pack glyphs are removed from literal labels`() {
        assertEquals("Store", PauseText.of(Component.literal("§a\uE001 Store")))
        assertEquals("", PauseText.of(Component.literal("\uE001\uE002")))
    }

    companion object {
        private const val KEY = "menu.returnToGame"

        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            TestBootstrap.run()
        }
    }
    //?} else {
    /*@Test
    fun `vanilla buttons fall back to their own text`() {
        assertEquals("Back to Game", PauseText.of("\uE001", "Back to Game"))
        assertEquals("Resume", PauseText.of("§aResume", "Back to Game"))
    }

    @Test
    fun `pack glyphs are removed from other buttons`() {
        assertEquals("Store", PauseText.of("§a\uE001 Store", null))
        assertEquals("", PauseText.of("\uE001\uE002", null))
    }
    *///?}
}
