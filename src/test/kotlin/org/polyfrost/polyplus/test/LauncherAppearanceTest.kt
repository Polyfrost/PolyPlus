package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import kotlinx.serialization.json.Json
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.launcher.LauncherAppearance

class LauncherAppearanceTest {
    private fun look(id: String, systemLight: Boolean = false) = LauncherAppearance.lookOf(id) { systemLight }

    @Test
    fun `launcher styles map to their in-game twins`() {
        val families = listOf(
            Triple(OnboardingFeatures.UI_STYLE_POLYFROSTED, "dark", "light"),
            Triple(OnboardingFeatures.UI_STYLE_POLYGLASS, "polyglass-dark", "polyglass-light"),
            Triple(OnboardingFeatures.UI_STYLE_MINECRAFT, "minecraft-dark", "minecraft-light"),
        )
        families.forEach { (style, dark, light) ->
            assertEquals(dark, LauncherAppearance.themeId(style, light = false))
            assertEquals(light, LauncherAppearance.themeId(style, light = true))
            assertEquals(style, look(dark)?.style)
            assertEquals(style, look(light)?.style)
            assertFalse(look(dark)!!.light)
            assertTrue(look(light)!!.light)
            assertEquals(style, look("system:$dark", systemLight = true)?.style)
            assertTrue(look("system:$dark", systemLight = true)!!.light)
        }
    }

    @Test
    fun `system mode follows the operating system`() {
        assertTrue(look("system", systemLight = true)!!.light)
        assertFalse(look("system:minecraft-dark", systemLight = false)!!.light)
        assertEquals(OnboardingFeatures.UI_STYLE_MINECRAFT, look("system:minecraft-dark")?.style)
        assertEquals(OnboardingFeatures.UI_STYLE_POLYFROSTED, look("system")?.style)
    }

    @Test
    fun `linux follows the desktop's settings portal`() {
        assertTrue(LauncherAppearance.portalPrefersLight("(<<uint32 2>>,)\n"))
        listOf("(<<uint32 1>>,)", "(<<uint32 0>>,)", null).forEach { assertFalse(LauncherAppearance.portalPrefersLight(it)) }
    }

    @Test
    fun `picking a style keeps system mode`() {
        val style = OnboardingFeatures.UI_STYLE_MINECRAFT
        assertEquals("system:minecraft-dark", LauncherAppearance.restyled("system:polyglass-dark", style, light = true))
        assertEquals("system:minecraft-dark", LauncherAppearance.restyled("system", style, light = false))
        assertEquals("minecraft-light", LauncherAppearance.restyled("polyglass-light", style, light = true))
    }

    @Test
    fun `old and custom launcher themes`() {
        assertTrue(look("white")!!.light)
        assertEquals(OnboardingFeatures.UI_STYLE_POLYFROSTED, look("amoled")?.style)
        assertNull(look("my-custom-theme"))
    }

    @Test
    fun `the launcher's pipe is named after its app folder`() {
        assertEquals("OneClient", LauncherAppearance.appName(File("Polyfrost/OneClient")))
        assertEquals("OneClient", LauncherAppearance.appName(File("Polyfrost/OneClient/data")))
    }

    @Test
    fun themeRequestIsWhatTheLauncherParses() {
        assertEquals("{\"Window\":{\"Theme\":\"minecraft-light\"}}\n", LauncherAppearance.themeRequest("minecraft-light"))
    }

    @Test
    fun themeFallbackPreservesOtherSettingsAndExistingTemporaryFiles(@TempDir dir: File) {
        val settings = File(dir, "settings.json")
        val other = File(dir, "settings.json.polyplus-tmp")
        other.writeText("unrelated")
        settings.writeText("""{"theme":"dark","nested":{"enabled":true}}""")
        LauncherAppearance.writeTheme(settings, "light")
        assertEquals(Json.parseToJsonElement("""{"theme":"light","nested":{"enabled":true}}"""), Json.parseToJsonElement(settings.readText()))
        assertEquals("unrelated", other.readText())
        assertEquals(2, dir.listFiles()!!.size)
    }
}
