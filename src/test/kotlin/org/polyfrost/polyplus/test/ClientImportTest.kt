package org.polyfrost.polyplus.test

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.client.features.ClientImport
import org.polyfrost.polyplus.client.gui.onboarding.flow.ClientImportState
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.readText
import kotlin.io.path.writeText

class ClientImportTest {

    private val fps = "org.polyfrost.evergreenhud.client.hud.FpsHud"

    private fun handoffFile(game: Path): Path =
        game.resolve(ClientImport.DIR).resolve("lunar.json").also { Files.createDirectories(it.parent) }

    /** What the launcher hands over for a Lunar player with two settings profiles */
    private fun handoff(game: Path, format: Int = 1): Path {
        val file = handoffFile(game)
        file.writeText(
            """
            {
              "format": $format, "source": "Lunar Client", "sourceId": "lunar", "createdAt": 1,
              "active": "Bed Wars",
              "profiles": [
                {
                  "name": "Default", "sourceName": "Default", "dir": "config", "isDefault": true, "active": false, "huds": 1,
                  "preview": [{"kind": "fps", "label": "FPS", "x": 0.01, "y": 0.02, "w": 0.09, "h": 0.04}],
                  "ops": [
                    {"op": "removeHuds", "dir": "config/huds", "classes": ["$fps"], "keep": []},
                    {"op": "writeJson", "path": "config/huds/fps-1.json", "value": {"hudClass": "$fps", "x": 4}},
                    {"op": "addToJsonArray", "path": "config/hud-registry.json", "key": "knownHuds", "values": ["$fps"], "defaults": {"knownGroups": []}},
                    {"op": "mergeJson", "path": "config/polysprint.json", "value": {"toggleSprint": true, "nested": {"b": 2}}},
                    {"op": "editLineSet", "path": "config/disabled-mods", "add": ["zoomify"], "remove": ["polyblur"]}
                  ]
                },
                {
                  "name": "Bed Wars", "sourceName": "Bed Wars", "dir": "profiles/Bed Wars", "isDefault": false, "active": true, "huds": 0,
                  "preview": [],
                  "ops": [
                    {"op": "writeJson", "path": "profiles/Bed Wars/huds/fps-1.json", "value": {"hudClass": "$fps"}},
                    {"op": "writeJson", "path": "../outside.json", "value": {"x": 1}}
                  ]
                }
              ],
              "global": [
                {"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["toggleSprint", "true"], ["fov", "0.5"]]},
                {"op": "createFile", "path": "config/.cbh_info", "text": ""},
                {"op": "mergeJson", "path": "profiles/Bed Wars/polyplus.json", "value": {"onboardingToggleSprint": true}}
              ],
              "unmatched": ["Waypoints"]
            }
            """.trimIndent(),
        )
        return file
    }

    @Test
    fun `failed imports leave existing settings intact and can be retried`(@TempDir game: Path) {
        val pending = handoff(game)
        val source = ClientImport.read(pending)!!
        val config = game.resolve("config")
        config.writeText("blocked")
        assertThrows(Exception::class.java) { ClientImport.apply(game, source, listOf("Default")) }
        assertTrue(pending.exists())
        Files.delete(config)
        Files.createDirectories(config)
        val settings = config.resolve("polysprint.json")
        settings.writeText("{broken")
        assertThrows(Exception::class.java) { ClientImport.apply(game, source, listOf("Default")) }
        assertEquals("{broken", settings.readText())
        assertTrue(pending.exists())
        settings.writeText("{}")
        ClientImport.apply(game, source, listOf("Default"))
        assertFalse(pending.exists())
    }

    @Test
    fun `linked HUD profile and backup folders cannot change a different game`(@TempDir root: Path) {
        val game = Files.createDirectory(root.resolve("game"))
        val other = Files.createDirectory(root.resolve("other"))
        val hud = other.resolve("mine.json")
        val original = """{"hudClass":"$fps"}"""
        hud.writeText(original)
        val pending = handoff(game)
        val source = ClientImport.read(pending)!!
        game.resolve("options.txt").writeText("fov:1")
        for (relative in listOf("config/huds", "profiles", "oneconfig/backup")) {
            val link = game.resolve(relative)
            Files.createDirectories(link.parent)
            Files.createSymbolicLink(link, other)
            try {
                assertThrows(IllegalArgumentException::class.java) { ClientImport.apply(game, source, listOf("Default", "Bed Wars")) }
                assertTrue(pending.exists())
                assertEquals("fov:1", game.resolve("options.txt").readText())
                assertEquals(original, hud.readText())
                assertEquals(1L, Files.list(other).use { it.count() })
            } finally {
                Files.delete(link)
            }
        }
        ClientImport.apply(game, source, listOf("Default"))
        assertFalse(pending.exists())
    }

    @Test
    fun `failed profile saves leave the import pending and options untouched`(@TempDir game: Path) {
        val source = ClientImport.read(handoff(game))!!
        assertThrows(IllegalStateException::class.java) {
            ClientImport.applyAfterSave(game, source, listOf("Default"), { null }) { error("Save failed") }
        }
        assertTrue(source.file.exists())
        assertFalse(game.resolve("options.txt").exists())
    }

    @Test
    fun `duplicate profile names are rejected before writing`(@TempDir game: Path) {
        val pending = handoff(game)
        pending.writeText(pending.readText().replace("Bed Wars", "default"))
        assertNull(ClientImport.read(pending))
    }

    @Test
    fun `a waiting handoff is read once and only in a format this version knows`(@TempDir game: Path) {
        val file = handoff(game)
        val pending = ClientImport.pending(game)
        assertEquals(1, pending.size)
        val read = pending.single()
        assertEquals("Lunar Client", read.source)
        assertEquals(listOf("Default", "Bed Wars"), read.profiles.map { it.name })
        assertEquals("FPS", read.profiles[0].preview.single().label)
        assertEquals(listOf("Waypoints"), read.unmatched)

        ClientImport.skip(read)
        assertFalse(file.exists())
        assertTrue(file.resolveSibling("lunar.skipped.json").exists())
        assertTrue(ClientImport.pending(game).isEmpty(), "a skipped handoff is not offered again")

        handoff(game, format = 99)
        assertTrue(ClientImport.pending(game).isEmpty(), "a newer format waits for a newer PolyPlus")
    }

    @Test
    fun `setup cards start on what the profile that opens first had`(@TempDir game: Path) {
        handoff(game)
        val handoff = ClientImport.pending(game).single()
        val bedWars = ClientImport.cardHints(handoff, "Bed Wars")
        assertEquals(true, bedWars.toggleSprint)
        assertEquals(null, bedWars.fullbright)
        assertEquals(null, ClientImport.cardHints(handoff, "Default").toggleSprint)
    }

    @Test
    fun `a mod's file key finds the setting it stands for`() {
        val blur = listOf("path:blurcontainers", "path:blurbooks")
        assertEquals("path:blurcontainers", ClientImport.settingFor("blurContainers", blur))
        val apple = listOf(
            "general/text.autoconfig.appleskin.option.showFoodValuesInTooltip",
            "general/text.autoconfig.appleskin.option.showFoodValuesInTooltipAlways",
        )
        assertEquals(apple[0], ClientImport.settingFor("showFoodValuesInTooltip", apple))
        val shake = listOf("shaketweaks/shaketweaks.disable-screen-damage-tilt.name", "shaketweaks/shaketweaks.disable-screen-bobbing.name")
        assertEquals(shake[0], ClientImport.settingFor("disableScreenDamage", shake))
        // Too short, or more than one starts with it: left alone rather than guessed
        assertEquals(null, ClientImport.settingFor("blur", blur))
        assertEquals(null, ClientImport.settingFor("disableScreen", shake))
        // A number never lands on a longer-named setting
        assertEquals(null, ClientImport.settingFor("renderDistance", listOf("path:renderdistancemultiplier"), prefixOk = false))
    }

    @Test
    fun `automatic new questions exclude import history but a fresh launcher handoff still opens once`(@TempDir game: Path) {
        fun automatic() = ClientImport.forSetup(game, redo = false)
        fun redo() = ClientImport.forSetup(game, redo = true)
        assertTrue(automatic().isEmpty())
        val first = handoff(game)
        assertEquals(first, automatic().single().file)
        ClientImport.skip(automatic().single())
        repeat(2) { assertTrue(automatic().isEmpty()) }
        assertEquals("lunar.skipped.json", redo().single().file.fileName.toString())
        handoff(game)
        ClientImport.apply(game, automatic().single(), listOf("Default"))
        assertTrue(automatic().isEmpty())
        assertTrue(redo().isNotEmpty())
        handoff(game)
        assertEquals(first, automatic().single().file)
        assertEquals(first, redo().single().file)
    }

    @Test
    fun `redo setup offers a client's setup again whether it was brought in or turned down`(@TempDir game: Path) {
        val first = handoff(game)
        ClientImport.apply(game, ClientImport.pending(game).single(), listOf("Default", "Bed Wars"))
        assertTrue(first.resolveSibling("lunar.applied.json").exists())
        assertTrue(ClientImport.pending(game).isEmpty())

        val again = ClientImport.offeredAgain(game).single()
        assertEquals("lunar.applied.json", again.file.fileName.toString())
        // Bringing it in again keeps one applied file, not lunar.applied.applied.json
        ClientImport.apply(game, again, listOf("Default"))
        assertEquals(listOf("lunar.applied.json"), Files.list(game.resolve(ClientImport.DIR)).use { files -> files.map { it.fileName.toString() }.toList() })
        // Saying no this time leaves what came in before as it was
        ClientImport.skip(ClientImport.offeredAgain(game).single())
        assertTrue(first.resolveSibling("lunar.applied.json").exists())
        assertFalse(first.resolveSibling("lunar.skipped.json").exists())

        // A newer handoff waiting from the launcher is the one offered
        handoff(game)
        assertEquals("lunar.json", ClientImport.offeredAgain(game).single().file.fileName.toString())
    }

    @Test
    fun `bringing a handoff in lays down oneconfig profiles and keeps what it replaced`(@TempDir game: Path) {
        // What OneConfig already wrote on the first start
        Files.createDirectories(game.resolve("config/huds"))
        game.resolve("config/huds/default-fps.json").writeText("""{"hudClass": "$fps"}""")
        game.resolve("config/huds/media.json").writeText("""{"hudClass": "org.polyfrost.evergreenhud.client.hud.media.MediaHud"}""")
        game.resolve("config/polysprint.json").writeText("""{"keepMe": 1, "nested": {"a": 1}}""")
        game.resolve("config/disabled-mods").writeText("polyblur\n")
        game.resolve("options.txt").writeText("version:3955\nfov:0.0\n")
        handoff(game)

        val handoff = ClientImport.pending(game).single()
        val result = ClientImport.apply(game, handoff, listOf("Default", "Bed Wars"))

        assertEquals("Bed Wars", result.active)
        assertEquals(listOf("Default", "Bed Wars"), result.profiles)
        assertFalse(game.resolve("config/huds/default-fps.json").exists(), "the default element goes so nothing shows twice")
        assertTrue(game.resolve("config/huds/media.json").exists(), "elements the import does not manage stay")
        assertTrue(game.resolve("config/huds/fps-1.json").exists())
        assertTrue(game.resolve("profiles/Bed Wars/huds/fps-1.json").exists())
        assertFalse(game.resolve("../outside.json").normalize().exists(), "nothing is written outside the game folder")

        val sprint = JsonParser.parseString(game.resolve("config/polysprint.json").readText()).asJsonObject
        assertEquals(1, sprint["keepMe"].asInt)
        assertTrue(sprint["toggleSprint"].asBoolean)
        assertEquals(1, sprint["nested"].asJsonObject["a"].asInt)
        assertEquals(2, sprint["nested"].asJsonObject["b"].asInt)

        val registry = JsonParser.parseString(game.resolve("config/hud-registry.json").readText()).asJsonObject
        assertEquals(fps, registry["knownHuds"].asJsonArray.single().asString)
        assertTrue(registry.has("knownGroups"))

        assertEquals("zoomify\n", game.resolve("config/disabled-mods").readText())
        assertEquals("version:3955\nfov:0.5\ntoggleSprint:true\n", game.resolve("options.txt").readText())
        assertTrue(game.resolve("config/.cbh_info").exists())
        assertTrue(game.resolve("profiles/Bed Wars/polyplus.json").readText().contains("onboardingToggleSprint"))

        val backup = result.backup
        assertNotNull(backup)
        backup!!
        assertTrue(backup.resolve("config/huds/default-fps.json").exists())
        assertEquals("version:3955\nfov:0.0\n", backup.resolve("options.txt").readText())

        assertTrue(game.resolve(ClientImport.DIR).resolve("lunar.applied.json").exists())
        assertTrue(ClientImport.pending(game).isEmpty())
    }

    @Test
    fun `a profile left behind does not come back through shared changes`(@TempDir game: Path) {
        handoff(game)
        val handoff = ClientImport.pending(game).single()
        assertEquals("Default", handoff.opensFirst(listOf("Default")))
        assertNull(handoff.opensFirst(emptyList()))

        val result = ClientImport.apply(game, handoff, listOf("Default"))
        assertEquals("Default", result.active)
        assertFalse(game.resolve("profiles/Bed Wars").exists())
        assertTrue(game.resolve("options.txt").exists(), "changes outside OneConfig still come with the first profile")
    }

    @Test
    fun `deselecting the first profile ignores its legacy defaults and keeps the second profile on restart`(@TempDir game: Path) {
        handoffFile(game).writeText(
            """
            {
              "format": 1, "active": "Default",
              "profiles": [
                {"name": "Default", "dir": "config", "openingOps": [
                  {"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["guiScale", "4"]]}
                ]},
                {"name": "Sky", "dir": "profiles/Sky", "openingOps": [
                  {"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["toggleSprint", "true"]]},
                  {"op": "mergeJson", "path": "config/zoomify.json", "value": {"scrollZoom": false}}
                ]}
              ],
              "global": [{"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["guiScale", "4"]]}],
              "sharedGlobal": []
            }
            """.trimIndent(),
        )
        val options = game.resolve("options.txt")
        options.writeText("guiScale:2\n")
        val handoff = ClientImport.pending(game).single()
        val picker = ClientImportState(handoff)
        assertEquals("Default", picker.focused)
        picker.toggle("Default")
        assertEquals("Sky", picker.focused)
        val result = ClientImport.apply(game, handoff, picker.chosen)
        assertEquals("Sky", result.active)
        assertEquals(listOf("guiScale:2", "toggleSprint:true"), options.readText().lines().filter(String::isNotBlank))
        assertTrue(game.resolve("config/zoomify.json").exists())
        assertEquals(setOf("toggleSprint"), ClientImport.importedOptionKeys(game))
        val redo = ClientImportState(ClientImport.offeredAgain(game).single())
        assertEquals(listOf("Sky"), redo.chosen.toList())
        assertEquals("Sky", redo.focused)
    }

    @Test
    fun `game-wide settings follow the first selected profile including on redo`(@TempDir game: Path) {
        val file = handoffFile(game)
        file.writeText(
            """
            {
              "format": 1, "source": "Lunar Client", "sourceId": "lunar", "active": "Main Latest",
              "profiles": [
                {
                  "name": "Hypixel", "dir": "profiles/Hypixel",
                  "ops": [{"op": "writeJson", "path": "profiles/Hypixel/huds/fps.json", "value": {"hudClass": "$fps"}}],
                  "openingOps": [
                    {"op": "mergeJson", "path": "config/zoomify.json", "value": {"scrollZoom": false}},
                    {"op": "mergeJson", "path": "profiles/Hypixel/polyplus.json", "value": {"onboardingToggleSprint": true}},
                    {"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["toggleSprint", "true"], ["menuBackgroundBlurriness", "0"]]}
                  ]
                },
                {
                  "name": "Main Latest", "dir": "profiles/Main Latest",
                  "ops": [{"op": "writeJson", "path": "profiles/Main Latest/huds/fps.json", "value": {"hudClass": "$fps"}}],
                  "openingOps": [
                    {"op": "mergeJson", "path": "config/zoomify.json", "value": {"scrollZoom": true}},
                    {"op": "mergeJson", "path": "config/custom-block-highlight.json", "value": {"enableModRendering": true}},
                    {"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["toggleSprint", "false"]]}
                  ]
                },
                {
                  "name": "Default", "dir": "config",
                  "ops": [{"op": "writeJson", "path": "config/huds/fps.json", "value": {"hudClass": "$fps"}}],
                  "openingOps": [{"op": "mergeJson", "path": "config/zoomify.json", "value": {"scrollZoom": false}}]
                }
              ],
              "global": [{"op": "mergeJson", "path": "config/custom-block-highlight.json", "value": {"enableModRendering": true}}],
              "sharedGlobal": [{"op": "setLines", "path": "options.txt", "sep": ":", "pairs": [["maxFps", "120"]]}]
            }
            """.trimIndent(),
        )
        val pending = ClientImport.pending(game).single()
        val chosen = listOf("Hypixel")
        val highlight = "config/custom-block-highlight.json"
        assertTrue(ClientImport.writes(pending, chosen, "config/zoomify.json"))
        assertFalse(ClientImport.writes(pending, chosen, highlight))
        assertTrue(ClientImport.writes(pending, listOf("Main Latest", "Hypixel"), highlight))
        assertEquals(true, ClientImport.cardHints(pending, "Hypixel").toggleSprint)
        assertEquals(fps, pending.profiles.first().hudSettings(fps)?.get("hudClass")?.asString)

        val first = ClientImport.apply(game, pending, chosen)
        assertEquals("Hypixel", first.active)
        val zoom = game.resolve("config/zoomify.json")
        assertFalse(JsonParser.parseString(zoom.readText()).asJsonObject["scrollZoom"].asBoolean)
        assertFalse(game.resolve(highlight).exists())
        assertFalse(game.resolve("profiles/Main Latest").exists())
        assertFalse(game.resolve("config/huds").exists())
        assertTrue(game.resolve("profiles/Hypixel/polyplus.json").exists())
        assertTrue(game.resolve("options.txt").readText().contains("toggleSprint:true"))
        assertEquals(setOf("toggleSprint", "menuBackgroundBlurriness", "maxFps"), ClientImport.importedOptionKeys(game))

        val redo = ClientImport.offeredAgain(game).single()
        val all = listOf("Hypixel", "Main Latest", "Default")
        val second = ClientImport.apply(game, redo, all)
        assertEquals("Main Latest", second.active)
        assertEquals(all, second.profiles)
        assertTrue(JsonParser.parseString(zoom.readText()).asJsonObject["scrollZoom"].asBoolean)
        assertTrue(game.resolve(highlight).exists())
        assertTrue(game.resolve("config/huds/fps.json").exists())
        assertTrue(game.resolve("options.txt").readText().contains("toggleSprint:false"))
        assertEquals(setOf("toggleSprint", "maxFps"), ClientImport.importedOptionKeys(game))
    }

    @Test
    fun `options an import brings in are known so the game's defaults leave them alone`(@TempDir game: Path) {
        handoff(game)
        val handoff = ClientImport.pending(game).single()
        assertEquals(setOf("toggleSprint", "fov"), ClientImport.optionKeys(handoff))
        assertTrue(ClientImport.importedOptionKeys(game).isEmpty(), "nothing counts until it is brought in")

        ClientImport.skip(handoff)
        assertTrue(ClientImport.importedOptionKeys(game).isEmpty(), "a skipped import keeps the defaults")

        handoff(game)
        ClientImport.apply(game, ClientImport.pending(game).single(), listOf("Default"))
        assertEquals(setOf("toggleSprint", "fov"), ClientImport.importedOptionKeys(game))
    }

    @Test
    fun `auto text hotkeys join the macros there with the game's key codes`() {
        val config = JsonParser.parseString(
            """{"macrosJson": "{\"version\":1,\"macros\":[{\"id\":\"mine\",\"text\":\"/l\"}]}"}""",
        ).asJsonObject
        val macros = listOf(
            """{"text": "/l", "key": "key.keyboard.l", "modifiers": 0}""",
            """{"text": "/unnick", "key": "key.keyboard.period", "modifiers": 5}""",
            """{"text": "/withdraw", "key": null, "modifiers": 0}""",
        ).map { JsonParser.parseString(it).asJsonObject }
        ClientImport.addAutoText(config, macros) { name -> if (name == "key.keyboard.period") 46 else null }
        assertTrue(config.get("enabled").asBoolean)
        val list = JsonParser.parseString(config.get("macrosJson").asString).asJsonObject.getAsJsonArray("macros")
        assertEquals(3, list.size(), "the /l already there is not doubled")
        assertEquals("mine", list[0].asJsonObject.get("id").asString)
        val unnick = list[1].asJsonObject
        assertEquals("/unnick", unnick.get("text").asString)
        assertEquals(46, unnick.getAsJsonObject("binding").getAsJsonArray("keys")[0].asInt)
        assertEquals(5, unnick.getAsJsonObject("binding").get("modifiers").asInt)
        assertEquals(0, list[2].asJsonObject.getAsJsonObject("binding").getAsJsonArray("keys").size())
    }

    @Test
    fun `auto text keeps incompatible payloads intact and does not reuse ids on redo`() {
        val config = JsonParser.parseString("{}").asJsonObject
        val first = JsonParser.parseString("""{"text":"one"}""").asJsonObject
        val second = JsonParser.parseString("""{"text":"two"}""").asJsonObject
        for (raw in listOf("{broken", """{"version":2,"macros":[]}""", """{"version":1,"macros":{}}""")) {
            config.addProperty("macrosJson", raw)
            val before = config.deepCopy()
            assertThrows(Exception::class.java) { ClientImport.addAutoText(config, listOf(first)) { null } }
            assertEquals(before, config)
        }
        config.remove("macrosJson")
        ClientImport.addAutoText(config, listOf(first)) { null }
        repeat(2) { ClientImport.addAutoText(config, listOf(second, first)) { null } }
        val list = JsonParser.parseString(config.get("macrosJson").asString).asJsonObject.getAsJsonArray("macros")
        assertEquals(listOf("imported-1", "imported-2"), list.map { it.asJsonObject.get("id").asString })
    }

    @Test
    fun `adding to a full auto text list does not invalidate the previous macros`() {
        val config = JsonParser.parseString("{}").asJsonObject
        val macros = (1..101).map { JsonParser.parseString("""{"text":"$it"}""").asJsonObject }
        ClientImport.addAutoText(config, macros.take(100)) { null }
        val before = config.deepCopy()
        assertThrows(IllegalArgumentException::class.java) { ClientImport.addAutoText(config, macros) { null } }
        assertEquals(before, config)
    }

    @Test
    fun `a pictured element names the oneclient hud it becomes`(@TempDir game: Path) {
        val file = handoff(game)
        val text = file.readText().replace(
            "\"w\": 0.09, \"h\": 0.04}",
            "\"w\": 0.09, \"h\": 0.04, \"hud\": \"$fps\", \"ax\": 1.0, \"ay\": 0.5, \"scale\": 1.5}",
        )
        file.writeText(text)
        val profile = ClientImport.read(file)!!.profiles.first()
        val box = profile.preview.first()
        assertEquals(fps, box.hud)
        assertEquals(1f, box.ax)
        assertEquals(0.5f, box.ay)
        assertEquals(1.5f, box.scale)
        assertEquals(4, profile.hudSettings(fps)?.get("x")?.asInt)
        assertNull(profile.hudSettings("missing"))
    }

    @Test
    fun `flat files change only the lines asked for`() {
        assertEquals("a:b\n", ClientImport.setLines("", ":", listOf("a" to "b")))
        assertEquals(
            "heartBlink = true\nmultiplier = 0.0\nconfigVersion = 1\n",
            ClientImport.setLines("heartBlink = true\nmultiplier = 1.0\n", " = ", listOf("multiplier" to "0.0", "configVersion" to "1")),
        )
        assertEquals("a\nc\n", ClientImport.editLineSet("c\nb\n", listOf("a"), listOf("b")))
        assertEquals("", ClientImport.editLineSet("", emptyList(), emptyList()))
    }
}
