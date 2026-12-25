package org.polyfrost.polyplus.test

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Properties
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.polyplus.compat.ModConfigDefaults
import org.polyfrost.polyplus.compat.ModConfigDefaults.Default
import org.polyfrost.polyplus.compat.NewProfileDefaults
import java.nio.file.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createDirectory
import kotlin.io.path.deleteIfExists
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class ModConfigDefaultsTest {

    private val hideOptions = listOf(
        "hideAddresses", "maskAddressFields", "hideIps", "hideLobbyIds",
        "hideDebugLocation", "hideCoordinates", "hidePaths", "hidePasswords",
    )

    private companion object {
        val SHOW_TOASTS = Default("fastquit", "fastquit.toml", "showToasts", false)
        val NESTED = Default("controlify", "controlify.json", "global.out_of_focus_input", true)
        val BLOCK_OVERLAY_FACE =
            Default("simpleblockoverlay", "simpleblockoverlay.json", "disableOverlay", true, newInstallsOnly = true)
        val ALWAYS_REAPPLY = Default("modernfix", "modernfix-mixins.properties", "mixin.perf.foo", false, alwaysReapply = true)
        val DEEPLY_NESTED = listOf(
            Default("dynamic_fps", "dynamic_fps.json", "states.unfocused.frame_rate_target", 10),
            Default("dynamic_fps", "dynamic_fps.json", "states.unfocused.volume_multipliers.master", 1.0),
            Default("dynamic_fps", "dynamic_fps.json", "states.invisible.run_garbage_collector", true),
        )
    }

    @Test
    fun `a missing flat key is appended`() {
        assertEquals(
            "saveOnQuit = true\nshowToasts = false\n",
            ModConfigDefaults.mergeFlat("saveOnQuit = true\n", listOf(SHOW_TOASTS), toml = false),
        )
    }

    @Test
    fun `an existing flat key is rewritten in place keeping its indent`() {
        assertEquals(
            "\tshowToasts = false\nsaveOnQuit = true\n",
            ModConfigDefaults.mergeFlat("\tshowToasts = true\nsaveOnQuit = true\n", listOf(SHOW_TOASTS), toml = false),
        )
    }

    @Test
    fun `a toml key lands above the first table so it stays top level`() {
        assertEquals(
            "saveOnQuit = true\nshowToasts = false\n[toasts]\ncolor = \"red\"\n",
            ModConfigDefaults.mergeFlat(
                "saveOnQuit = true\n[toasts]\ncolor = \"red\"\n",
                listOf(SHOW_TOASTS),
                toml = true,
            ),
        )
    }

    @Test
    fun `a json key is merged without dropping its siblings`() {
        val merged = ModConfigDefaults.mergeJson("""{"global":{"vibrate":false},"controllers":{}}""", listOf(NESTED))
        assertTrue(Regex(""""vibrate":\s*false""").containsMatchIn(merged), merged)
        assertTrue(Regex(""""out_of_focus_input":\s*true""").containsMatchIn(merged), merged)
        assertTrue(Regex(""""controllers":\s*\{""").containsMatchIn(merged), merged)
    }

    @Test
    fun `a json key builds the objects it needs on an empty config`() {
        val merged = ModConfigDefaults.mergeJson("", DEEPLY_NESTED)
        assertTrue(Regex(""""frame_rate_target":\s*10""").containsMatchIn(merged), merged)
        assertTrue(Regex(""""master":\s*1\.0""").containsMatchIn(merged), merged)
        assertTrue(Regex(""""run_garbage_collector":\s*true""").containsMatchIn(merged), merged)
    }

    @Test
    fun `retuning a default gives it a new marker so it reaches installs that ran the old one`() {
        val quiet = Default("fastquit", "fastquit.toml", "showToasts", false)
        val loud = Default("fastquit", "fastquit.toml", "showToasts", true)
        assertNotEquals(quiet.id, loud.id)
        assertEquals(quiet.id, Default("fastquit", "fastquit.toml", "showToasts", false).id)
    }

    @Test
    fun `a wrapped array value is not mistaken for the start of a table`() {
        assertEquals(
            "whitelist = [\n  \"a\",\n]\nshowToasts = false\n[toasts]\n",
            ModConfigDefaults.mergeFlat(
                "whitelist = [\n  \"a\",\n]\n[toasts]\n",
                listOf(SHOW_TOASTS),
                toml = true,
            ),
        )
    }

    @Test
    fun `a new-installs-only default is skipped once the mod owns a config`(@TempDir configDir: Path) {
        assertTrue(ModConfigDefaults.wanted(BLOCK_OVERLAY_FACE, configDir))
        configDir.resolve(BLOCK_OVERLAY_FACE.file).writeText("{}")
        assertFalse(ModConfigDefaults.wanted(BLOCK_OVERLAY_FACE, configDir))
    }

    @Test
    fun `an ordinary default still applies over an existing config`(@TempDir configDir: Path) {
        configDir.resolve(SHOW_TOASTS.file).writeText("showToasts = true\n")
        assertTrue(ModConfigDefaults.wanted(SHOW_TOASTS, configDir))
    }

    @Test
    fun `an ordinary default is skipped once it has been applied`() {
        assertTrue(ModConfigDefaults.unapplied(SHOW_TOASTS, emptySet()))
        assertFalse(ModConfigDefaults.unapplied(SHOW_TOASTS, setOf(SHOW_TOASTS.id)))
    }

    @Test
    fun `an always-reapply default is applied again even once it is recorded`() {
        assertTrue(ModConfigDefaults.unapplied(ALWAYS_REAPPLY, setOf(ALWAYS_REAPPLY.id)))
    }

    @Test
    fun `no early default lives in a json file`() {
        assertTrue(ModConfigDefaults.everyEarlyDefaultIsFlat())
    }

    @Test
    fun `every default renders in its own format`() {
        ModConfigDefaults.DEFAULTS.groupBy(Default::file).forEach { (file, defaults) ->
            val merged =
                if (file.endsWith(".json")) ModConfigDefaults.mergeJson("", defaults)
                else ModConfigDefaults.mergeFlat("", defaults, toml = file.endsWith(".toml"))
            assertTrue(merged.isNotBlank(), file)
        }
    }

    @Test
    fun `per-profile defaults reach every profile and keep its other settings`(@TempDir profiles: Path) {
        val hide = Default("streamhider", "streamhider.json", "hideCoordinates", false, perProfile = true)
        val broken = profiles.resolve("broken").createDirectory().resolve(hide.file).also { it.writeText("{") }
        val saved = profiles.resolve("pvp").createDirectory().resolve(hide.file)
        saved.writeText("""{"hideCoordinates":true,"nicknames":"","toggleKey":{"class":"org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen","keyCodes":["key.keyboard.f10"]}}""")
        val missing = profiles.resolve("smp").createDirectory().resolve(hide.file)
        val staging = profiles.resolve(".import").createDirectory().resolve(hide.file)

        assertEquals(listOf("pvp"), ModConfigDefaults.mergeIntoProfiles(profiles, listOf(hide)))

        assertTrue(Regex(""""hideCoordinates":\s*false""").containsMatchIn(saved.readText()))
        assertTrue(Regex(""""nicknames":\s*"""").containsMatchIn(saved.readText()))
        assertTrue(Regex(""""hideCoordinates":\s*false""").containsMatchIn(missing.readText()))
        assertEquals("{", broken.readText())
        assertFalse(staging.exists())
    }

    @Test
    fun `profiles are changed once and nothing else in them is touched`(@TempDir gameDir: Path) {
        val configDir = gameDir.resolve("config").createDirectory()
        val profiles = gameDir.resolve("profiles").createDirectory()
        val pvp = profiles.resolve("pvp").createDirectory()
        val streamHider = pvp.resolve("streamhider.json").also { it.writeText("""{"hideCoordinates":true}""") }
        pvp.resolve("chatting.json").writeText("""{"hideCoordinates":true}""")
        profiles.resolve("pvp.zip").writeText("zip")
        fun files() = gameDir.toFile().walk().filter { it.isFile }.map { it.relativeTo(gameDir.toFile()).invariantSeparatorsPath }.toSet()
        val before = files()

        ModConfigDefaults.applyToProfiles(configDir, profiles) { false }
        assertEquals("""{"hideCoordinates":true}""", streamHider.readText())
        assertEquals(before, files())

        ModConfigDefaults.applyToProfiles(configDir, profiles) { it == "streamhider" }
        assertTrue(Regex(""""hideCoordinates":\s*false""").containsMatchIn(streamHider.readText()))
        assertEquals("""{"hideCoordinates":true}""", pvp.resolve("chatting.json").readText())
        assertEquals("zip", profiles.resolve("pvp.zip").readText())
        assertEquals(before + "config/polyplus-mod-defaults.txt", files())

        streamHider.writeText("""{"hideCoordinates":true}""")
        ModConfigDefaults.applyToProfiles(configDir, profiles) { it == "streamhider" }
        assertEquals("""{"hideCoordinates":true}""", streamHider.readText())
    }

    @Test
    fun `a profile the player set up keeps its hiding`(@TempDir profiles: Path) {
        val texts = listOf(
            """{"hideCoordinates":true,"activation":1}""",
            """{"hideCoordinates":true,"hideIps":false}""",
            """{"hideCoordinates":true,"customName":"Me"}""",
            """{"hideCoordinates":true,"nicknames":"Me"}""",
            """{"hideCoordinates":true,"toggleKey":{"class":"org.polyfrost.oneconfig.api.ui.v1.keybind.BindNotInScreen","keyCodes":["key.keyboard.f9"]}}""",
        )
        val files = texts.mapIndexed { i, text ->
            profiles.resolve("p$i").createDirectory().resolve("streamhider.json").also { it.writeText(text) }
        }

        val defaults = ModConfigDefaults.DEFAULTS.filter { it.modId == "streamhider" }
        assertTrue(ModConfigDefaults.mergeIntoProfiles(profiles, defaults).isEmpty())
        assertEquals(texts, files.map { it.readText() })
    }

    @Test
    fun `profiles are left alone when hiding is back on in the Default profile`(@TempDir gameDir: Path) {
        val config = gameDir.resolve("config").createDirectory()
        config.resolve("streamhider.json").writeText("""{"hideCoordinates":true}""")
        val saved = gameDir.resolve("profiles/pvp").createDirectories().resolve("streamhider.json")
        saved.writeText("""{"hideCoordinates":true}""")

        ModConfigDefaults.applyToProfiles(config, gameDir.resolve("profiles")) { it == "streamhider" }
        assertEquals("""{"hideCoordinates":true}""", saved.readText())
    }

    @Test
    fun `profiles are left alone when the Default profile cannot be read`(@TempDir gameDir: Path) {
        val config = gameDir.resolve("config").createDirectory()
        config.resolve("streamhider.json").writeText("{")
        val saved = gameDir.resolve("profiles/pvp").createDirectories().resolve("streamhider.json")
        saved.writeText("""{"hideCoordinates":true}""")

        ModConfigDefaults.applyToProfiles(config, gameDir.resolve("profiles")) { it == "streamhider" }
        assertEquals("""{"hideCoordinates":true}""", saved.readText())
    }

    @Test
    fun `a stock profile gets all eight options off and is announced until the notice was shown`(@TempDir gameDir: Path) {
        val config = gameDir.resolve("config").createDirectory()
        val saved = gameDir.resolve("profiles/pvp").createDirectories().resolve("streamhider.json")
        val stock = JsonParser.parseString(ModConfigDefaults.STREAM_HIDER_DEFAULTS).asJsonObject
        assertTrue(hideOptions.all { stock.get(it).asBoolean })
        saved.writeText(stock.toString())

        ModConfigDefaults.applyToProfiles(config, gameDir.resolve("profiles")) { it == "streamhider" }
        hideOptions.forEach { stock.addProperty(it, false) }
        assertEquals(stock, JsonParser.parseString(saved.readText()))

        val announced = mutableListOf<List<String>>()
        ModConfigDefaults.announceChangedProfiles(config) { error("the game crashed first") }
        ModConfigDefaults.applyToProfiles(config, gameDir.resolve("profiles")) { it == "streamhider" }
        repeat(2) { ModConfigDefaults.announceChangedProfiles(config) { profiles -> announced += profiles } }
        assertEquals(listOf(listOf("pvp")), announced)

        saved.writeText("""{"hidePasswords":true}""")
        ModConfigDefaults.applyToProfiles(config, gameDir.resolve("profiles")) { it == "streamhider" }
        assertEquals("""{"hidePasswords":true}""", saved.readText())
    }

    @Test
    fun `a profile is only changed once its notice is saved`(@TempDir gameDir: Path) {
        val profiles = gameDir.resolve("profiles")
        val saved = profiles.resolve("pvp").createDirectories().resolve("streamhider.json")
        saved.writeText("""{"hideCoordinates":true}""")
        val config = gameDir.resolve("config")
        config.resolve("polyplus-mod-defaults.txt").createDirectories().resolve("blocker").writeText("")

        ModConfigDefaults.applyToProfiles(config, profiles) { it == "streamhider" }
        assertEquals("""{"hideCoordinates":true}""", saved.readText())
    }

    @Test
    fun `profiles that do not exist yet are not created`(@TempDir gameDir: Path) {
        ModConfigDefaults.mergeIntoProfiles(gameDir.resolve("profiles"), ModConfigDefaults.DEFAULTS)
        assertFalse(gameDir.resolve("profiles").exists())
    }

    @Test
    fun `a new profile starts with our defaults and a clone keeps the player's choice`() {
        val id = "streamhider.json"
        val suffix = System.nanoTime()
        val previous = ConfigManager.activeProfile()
        val manager = ConfigManager.active()
        val tree = Tree.tree(id)
        hideOptions.forEach {
            tree.put(Properties.simple(it, it, null, true))
            tree.getProp(it).addMetadata("default", true)
        }
        manager.register(tree)
        fun hidden(): Boolean = ConfigManager.active().get(id).getProp("hideCoordinates").getAs()
        fun setAll(value: Boolean) = hideOptions.forEach { ConfigManager.active().get(id).getProp(it).setAs(value) }

        val root = ConfigManager.profileDir("").resolve(id)
        NewProfileDefaults.initialize()
        try {
            ConfigManager.openProfile("")
            ConfigManager.active().save(id)
            ConfigManager.createProfile("kept-$suffix")
            assertTrue(hidden())
            ConfigManager.openProfile("")
            setAll(false)
            ConfigManager.active().save(id)

            ConfigManager.createProfile("new-$suffix")
            assertFalse(hidden())
            val created = JsonParser.parseString(ConfigManager.profileDir("new-$suffix").resolve(id).readText()).asJsonObject
            assertTrue(hideOptions.none { created.get(it).asBoolean })

            ConfigManager.active().get(id).getProp("hideCoordinates").setAs(true)
            ConfigManager.active().save(id)
            ConfigManager.cloneProfile("new-$suffix", "clone-$suffix")
            assertTrue(hidden())
        } finally {
            ConfigManager.removeProfileChangeListener(NewProfileDefaults)
            ConfigManager.openProfile(previous)
            listOf("kept-$suffix", "new-$suffix", "clone-$suffix").filter { it in ConfigManager.profiles() }.forEach(ConfigManager::deleteProfile)
            ConfigManager.active().unregister(id)
            root.deleteIfExists()
        }
    }
}
