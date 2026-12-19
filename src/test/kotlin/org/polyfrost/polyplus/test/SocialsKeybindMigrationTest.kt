package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.oneconfig.api.config.v1.migrate.MigrationRunner
import org.polyfrost.polyplus.client.moveOffOldSocialsDefault
import org.polyfrost.polyplus.client.registerPolyPlusMigrations
import java.nio.file.Files
import java.nio.file.Path

class SocialsKeybindMigrationTest {

    private fun config(keys: List<Any?>?, mods: Any? = 1, extra: Map<String, Any?> = emptyMap()): MutableMap<String, Any?> {
        val bind = linkedMapOf<String, Any?>("class" to "org.polyfrost.oneconfig.api.ui.v1.keybind.OneConfigKeybind")
        if (keys != null) bind["keyCodes"] = keys
        if (mods != null) bind["mods"] = mods
        bind.putAll(extra)
        return linkedMapOf("socialsMenuKeybind" to bind, "other" to 1)
    }

    private fun keys(json: Map<String, Any?>) = (json["socialsMenuKeybind"] as Map<*, *>)["keyCodes"]

    private fun assertUntouched(json: MutableMap<String, Any?>) {
        val before = keys(json)
        assertFalse(moveOffOldSocialsDefault(json))
        assertEquals(before, keys(json))
    }

    @Test
    fun `the old Shift + grave default moves to Shift + K and nothing else changes`() {
        val json = config(listOf("key.keyboard.grave.accent"))
        assertTrue(moveOffOldSocialsDefault(json))
        assertEquals(listOf("key.keyboard.k"), keys(json))
        assertEquals(1, (json["socialsMenuKeybind"] as Map<*, *>)["mods"])
        assertEquals(1, json["other"])
    }

    @Test
    fun `a legacy numeric grave code and an empty mouse list still count as the old default`() {
        val json = config(listOf(96), extra = mapOf("mouseBtns" to emptyList<Any?>(), "durationNanos" to 0))
        assertTrue(moveOffOldSocialsDefault(json))
        assertEquals(listOf("key.keyboard.k"), keys(json))
    }

    @Test
    fun `the new default and custom binds are left alone`() {
        assertUntouched(config(listOf("key.keyboard.k")))
        assertUntouched(config(listOf("key.keyboard.grave.accent"), mods = null))
        assertUntouched(config(listOf("key.keyboard.grave.accent"), mods = 3))
        assertUntouched(config(listOf("key.keyboard.grave.accent"), extra = mapOf("durationNanos" to 500_000_000L)))
        assertUntouched(config(listOf("key.keyboard.grave.accent", "key.keyboard.k")))
        assertUntouched(config(listOf("key.keyboard.grave.accent", "key.keyboard.f25")))
        assertUntouched(config(listOf("key.keyboard.grave.accent"), extra = mapOf("mouseBtns" to listOf("key.mouse.middle"))))
        assertUntouched(config(listOf("key.keyboard.tab")))
        assertUntouched(config(null))
    }

    @Test
    fun `a config without the bind is left alone`() {
        val json = linkedMapOf<String, Any?>("other" to 1)
        assertFalse(moveOffOldSocialsDefault(json))
        assertEquals(linkedMapOf<String, Any?>("other" to 1), json)
    }

    @Test
    fun `the registered step rewrites only polyplus json of the opened profile and keeps its other keys`() {
        registerPolyPlusMigrations()
        val profile = Files.createDirectory(tempDir.resolve("profile"))
        val other = Files.writeString(profile.resolve("polyplus-lobby.json"), """{"lobbyWidgets":"a"}""")
        Files.writeString(
            profile.resolve("polyplus.json"),
            """{"voiceVolume":42,"socialsKeybindMigrated":true,"socialsMenuKeybind":{"class":"x","keyCodes":["key.keyboard.grave.accent"],"mods":1}}""",
        )

        MigrationRunner.profileOpened(profile)

        val written = Files.readString(profile.resolve("polyplus.json"))
        assertTrue(written.contains("key.keyboard.k"), written)
        assertFalse(written.contains("grave.accent"), written)
        assertTrue(written.contains("voiceVolume") && written.contains("socialsKeybindMigrated"), written)
        assertEquals("""{"lobbyWidgets":"a"}""", Files.readString(other))
        assertEquals(
            setOf("polyplus.json", "polyplus-lobby.json", "oneconfig-migrations.json"),
            Files.list(profile).use { stream -> stream.map { it.fileName.toString() }.toList().toSet() },
        )
    }

    @TempDir
    lateinit var tempDir: Path
}
