package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import org.polyfrost.polyplus.client.lobby.LobbySceneEntry
import org.polyfrost.polyplus.client.stats.PlaySpot
//? if > 1.8.9 {
import net.minecraft.client.resources.language.ClientLanguage
import net.minecraft.locale.Language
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
import org.polyfrost.polyplus.client.ping.PingTarget
import org.polyfrost.polyplus.client.ping.PingTargetType
import org.polyfrost.polyplus.client.ping.PingTargeting
import java.nio.file.Path
import java.util.Optional
import kotlin.io.path.createDirectories
import kotlin.io.path.writeText
//?} else {
/*import net.minecraft.client.resource.Resource
import net.minecraft.client.resource.SimpleResource
import net.minecraft.client.resource.language.Locale
import net.minecraft.client.resource.manager.ResourceManager
import net.minecraft.client.resource.metadata.ResourceMetadataSerializers
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents as TranslatableText
import net.minecraft.resources.ResourceLocation
import net.minecraft.text.LiteralText
*///?}

class PauseTextTest {
    @Test
    fun `private use glyphs count as pack glyphs`() {
        assertTrue(PauseText.hasPackGlyphs("\uE001"))
        assertTrue(PauseText.hasPackGlyphs("Leave \uDB80\uDC01"))
    }

    @Test
    fun `a world name made of glyphs shows its folder`() {
        assertEquals("New World", PauseText.worldName("\uE001", "New World"))
        assertEquals("§aBase", PauseText.worldName("§aBase", "base"))
    }

    @Test
    fun `a scene named with glyphs shows its world or server but keeps the stored name`() {
        fun scene(world: String, label: String) = LobbySceneEntry("id", "file", world, label, "", 0L, 0.0, 0L, 0L, 0, 0, 0, "")
        val scene = scene("world:New World", "\uE001")
        assertEquals("New World", scene.shownLabel)
        assertEquals("\uE001", scene.label)
        assertEquals("Base", scene("world:New World", "Base").shownLabel)
        assertEquals("Multiplayer server", scene("server:203.0.113.5", "\uE001").shownLabel)
    }

    @Test
    fun `a play session named with glyphs shows its world or server`() {
        assertEquals("New World", PlaySpot("\uE001", server = false).shownName("world:New World"))
        assertEquals("Multiplayer server", PlaySpot("\uE001", server = true).shownName("server:203.0.113.5"))
        assertEquals("Base", PlaySpot("Base", server = false).shownName("world:New World"))
    }

    @Test
    fun `text in any language is kept`() {
        for (text in listOf("Back to Game", "Zurück zum Spiel", "ゲームに戻る", "العودة إلى اللعبة", "Quit \uD83D\uDE00", "Quit \uD83E\uDEEA")) {
            assertFalse(PauseText.hasPackGlyphs(text), text)
            //? if > 1.8.9 {
            assertEquals(text, PauseText.of(Component.literal(text)))
            //?} else {
            /*assertEquals(text, PauseText.of(text, null))
            *///?}
        }
    }

    //? if > 1.8.9 {
    @TempDir
    lateinit var packs: Path

    private fun pack(id: String, source: PackSource, label: String, key: String = KEY): PathPackResources {
        val root = packs.resolve(id)
        root.resolve("assets/minecraft/lang").createDirectories().resolve("en_us.json").writeText("""{"$key": "$label"}""")
        return PathPackResources(PackLocationInfo(id, Component.literal(id), source, Optional.empty()), root)
    }

    private fun language(vararg packs: PathPackResources): ClientLanguage =
        MultiPackResourceManager(PackType.CLIENT_RESOURCES, packs.toList()).use { ClientLanguage.loadFrom(it, listOf("en_us"), false) }

    private fun clientTranslation(vararg packs: PathPackResources): String? =
        (language(*packs) as ClientTranslationsAccess).`polyplus$clientTranslation`(KEY)

    private fun <T> withPacks(vararg packs: PathPackResources, read: () -> T): T {
        val previous = Language.getInstance()
        Language.inject(language(*packs))
        try {
            return read()
        } finally {
            Language.inject(previous)
        }
    }

    @Test
    fun `plain text from a server's pack is only ignored in the pause menu`() {
        val label = Component.translatable(KEY)
        withPacks(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("server", PackSource.SERVER, "Resume")) {
            assertEquals("Resume", PauseText.of(label))
            assertEquals("Resume", PauseText.translate("%s", label))
            assertEquals("Back to Game", PauseText.withoutServerPacks(label))
        }
    }

    @Test
    fun `glyphs from a server's pack are ignored everywhere`() {
        val label = Component.translatable(KEY)
        withPacks(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("server", PackSource.SERVER, "\uE001")) {
            assertEquals("Back to Game", PauseText.of(label))
            assertEquals("Back to Game", PauseText.withoutServerPacks(label))
        }
    }

    @Test
    fun `glyphs from the player's pack don't replace the vanilla text`() {
        assertEquals("Back to Game", clientTranslation(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("user", PackSource.DEFAULT, "\uE001")))
    }

    @Test
    fun `the ping wheel names a block whose pack name is only a glyph`() {
        withPacks(pack("vanilla", PackSource.BUILT_IN, "Stone", "block.minecraft.stone"), pack("user", PackSource.DEFAULT, "\uE001", "block.minecraft.stone")) {
            assertEquals("Stone", PingTargeting.wheelLabel("\uE001", PingTarget(PingTargetType.BLOCK, "minecraft:stone")))
            assertEquals("Bob", PingTargeting.wheelLabel("\uE001 Bob", PingTarget(PingTargetType.ENTITY, "minecraft:zombie")))
        }
    }

    @Test
    fun `glyphs are removed when only the player's pack has the text`() {
        withPacks(pack("user", PackSource.DEFAULT, "\uE001 Store")) {
            assertEquals("Store", PauseText.translate(KEY))
        }
    }

    @Test
    fun `glyphs from a pack bundled with a mod don't replace the vanilla text`() {
        val bundled = PackSource.create({ it }, false)
        assertEquals("Back to Game", clientTranslation(pack("vanilla", PackSource.BUILT_IN, "Back to Game"), pack("mod", bundled, "\uE001")))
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
        assertEquals("Store", PauseText.of(Component.literal("\uE001 Store")))
        assertEquals("", PauseText.of(Component.literal("§a\uE001")))
        assertEquals("§aName", PauseText.of(Component.literal("§aName")))
        assertEquals("", PauseText.of(Component.literal("\uE001\uE002")))
    }

    @Test
    fun `arguments are filled in and cleaned`() {
        assertEquals("Hand: Left", PauseText.translate("%s: %s", Component.literal("\uE001 Hand"), "Left"))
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
    /*private class Languages(private val files: Map<String, List<String>>) : ResourceManager {
        override fun getNamespaces(): Set<String> = setOf("minecraft")

        override fun getResource(location: ResourceLocation): Resource = getResources(location).last()

        override fun getResources(location: ResourceLocation): List<Resource> =
            files[location.path].orEmpty().map { SimpleResource("pack", location, it.byteInputStream(), null, ResourceMetadataSerializers()) }
    }

    private fun withLanguages(vararg files: Pair<String, List<String>>, check: () -> Unit) {
        val previous = I18n.locale
        val locale = Locale()
        locale.reload(Languages(files.toMap()), listOf("en_US", "de_DE"))
        I18n.locale = locale
        try {
            check()
        } finally {
            I18n.locale = previous
        }
    }

    @Test
    fun `pack glyphs fall back to the text of the player's language`() {
        withLanguages("lang/en_US.lang" to listOf("$KEY=Back to Game"), "lang/de_DE.lang" to listOf("$KEY=Zurück zum Spiel", "$KEY=\uE001")) {
            assertEquals("\uE001", I18n.get(KEY))
            assertEquals("Zurück zum Spiel", PauseText.translate(KEY))
            assertEquals("Zurück zum Spiel", PauseText.of("\uE001", KEY))
        }
    }

    @Test
    fun `arguments are put into the text of the player's language`() {
        withLanguages("lang/en_US.lang" to listOf("$KEY=Joining %s", "$KEY=\uE001 %s")) {
            assertEquals("Joining Hypixel", PauseText.translate(KEY, "Hypixel"))
        }
    }

    @Test
    fun `pack glyphs in components fall back to the text of the player's language`() {
        withLanguages("lang/en_US.lang" to listOf("\uE001join=Joining %s", "\uE001leave=Leave")) {
            assertEquals("Joining Hypixel", PauseText.of(TranslatableText("\uE001join", LiteralText("Hypixel"))))
            assertEquals("Leave", PauseText.of(TranslatableText("\uE001leave")))
            assertEquals("Leave", PauseText.of(Component.translatable("\uE001leave")))
            assertEquals("Leave now", PauseText.of(TranslatableText("\uE001leave").append(LiteralText(" now"))))
        }
    }

    @Test
    fun `plain text from a pack is used`() {
        withLanguages("lang/en_US.lang" to listOf("$KEY=Back to Game", "$KEY=§aResume")) {
            assertEquals("§aResume", PauseText.translate(KEY))
            assertEquals("Host World", PauseText.of("Host World", KEY))
        }
    }

    @Test
    fun `pack glyphs are removed from other buttons`() {
        assertEquals("Store", PauseText.of("\uE001 Store", null))
        assertEquals("Store", PauseText.of(LiteralText("\uE001 Store")))
        assertEquals("", PauseText.of("\uE001\uE002", null))
    }

    private companion object {
        const val KEY = "menu.returnToGame"
    }
    *///?}
}
