package org.polyfrost.polyplus.test

import com.google.protobuf.Any
import com.google.protobuf.Duration
import com.google.protobuf.ListValue
import com.google.protobuf.Message
import com.google.protobuf.NullValue
import com.google.protobuf.Value
import com.lunarclient.apollo.common.v1.Icon
import com.lunarclient.apollo.common.v1.SimpleResourceLocationIcon
import com.lunarclient.apollo.configurable.v1.ConfigurableSettings
import com.lunarclient.apollo.configurable.v1.OverrideConfigurableSettingsMessage
import com.lunarclient.apollo.notification.v1.DisplayNotificationMessage
import com.lunarclient.apollo.notification.v1.ResetNotificationsMessage
import com.lunarclient.apollo.player.v1.PlayerHandshakeMessage
import com.lunarclient.apollo.richpresence.v1.ResetServerRichPresenceMessage
import com.google.protobuf.util.JsonFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.polyfrost.polyplus.server.OptionValue
import org.polyfrost.polyplus.server.ServerCommand
import org.polyfrost.polyplus.server.apollo.ApolloProtocol
import org.polyfrost.polyplus.server.apollo.ModuleOptions
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlin.random.Random

class ApolloProtocolTest {
    private val knownKeys = listOf("fov.enabled", "zoom.smooth-zoom", "combat.disable-miss-penalty", "combat.allow-dig-and-use")

    private val support = ApolloTestSupport(
        knownKeys,
        OverrideConfigurableSettingsMessage.getDefaultInstance(),
        ConfigurableSettings.getDefaultInstance(),
        DisplayNotificationMessage.getDefaultInstance(),
        ResetNotificationsMessage.getDefaultInstance(),
        ResetServerRichPresenceMessage.getDefaultInstance(),
    )

    private fun assertCommands(expected: List<ServerCommand>?, message: Message) = support.assertCommands(expected, message)

    private fun settings(module: String, enable: Boolean, properties: Map<String, Value>) =
        ConfigurableSettings.newBuilder().setApolloModule(module).setEnable(enable).putAllProperties(properties).build()

    @Test
    fun `list settings keep their values`() {
        fun string(value: String) = Value.newBuilder().setStringValue(value).build()
        val list = ListValue.newBuilder().addValues(string("/leave")).addValues(string("/lobby")).build()
        val message = OverrideConfigurableSettingsMessage.newBuilder()
            .addConfigurableSettings(settings("server_rule", true, mapOf("competitive-commands" to Value.newBuilder().setListValue(list).build())))
            .build()
        val commands = JsonArray(listOf(JsonPrimitive("/leave"), JsonPrimitive("/lobby")))
        assertCommands(listOf(ServerCommand.Apollo(ModuleOptions("server_rule", true, mapOf("competitive-commands" to commands)))), message)
    }

    @Test
    fun `override settings map mod_setting and combat keys`() {
        val message = OverrideConfigurableSettingsMessage.newBuilder()
            .addConfigurableSettings(
                settings(
                    "mod_setting",
                    true,
                    mapOf(
                        "fov.enabled" to Value.newBuilder().setBoolValue(false).build(),
                        "fov.speed-f-o-v" to Value.newBuilder().setNumberValue(1.5).build(),
                        "crosshair.color" to Value.newBuilder().setStringValue("ff00ff00").build(),
                        "zoom.smooth-zoom" to Value.newBuilder().setNullValue(NullValue.NULL_VALUE).build(),
                        "combat.allow-dig-and-use" to Value.newBuilder().setBoolValue(true).build(),
                        "server_rule.list" to Value.newBuilder().setListValue(ListValue.getDefaultInstance()).build(),
                    ),
                ),
            )
            .addConfigurableSettings(settings("combat", true, mapOf("disable-miss-penalty" to Value.newBuilder().setBoolValue(true).build())))
            .addConfigurableSettings(settings("waypoint", true, mapOf("server-handles-waypoints" to Value.newBuilder().setBoolValue(true).build())))
            .addConfigurableSettings(ConfigurableSettings.newBuilder().setLunarClientMod("fov").setEnable(false).build())
            .build()
        val expected = mapOf(
            "fov.enabled" to OptionValue.Bool(false),
            "fov.speed-f-o-v" to OptionValue.Num(1.5),
            "crosshair.color" to OptionValue.Str("ff00ff00"),
            "zoom.smooth-zoom" to null,
            "combat.disable-miss-penalty" to OptionValue.Bool(true),
        )
        val waypointOptions = ModuleOptions("waypoint", true, mapOf("server-handles-waypoints" to JsonPrimitive(true)))
        assertCommands(listOf(ServerCommand.SetOptions(expected), ServerCommand.Apollo(waypointOptions)), message)
    }

    @Test
    fun `disabled module resets its keys`() {
        val property = mapOf("disable-miss-penalty" to Value.newBuilder().setBoolValue(true).build())
        assertCommands(
            listOf(ServerCommand.SetOptions(mapOf("combat.disable-miss-penalty" to null, "combat.allow-dig-and-use" to null))),
            settings("combat", false, property),
        )
        assertCommands(
            listOf(ServerCommand.SetOptions(mapOf("fov.enabled" to null, "zoom.smooth-zoom" to null))),
            settings("mod_setting", false, emptyMap()),
        )
    }

    // older servers still send the deprecated fields
    @Suppress("DEPRECATION")
    @Test
    fun `display notification`() {
        val message = DisplayNotificationMessage.newBuilder()
            .setTitleAdventureJsonLines("""{"text":"UHC Announcement","color":"green"}""")
            .setDescriptionAdventureJsonLines("""{"text":"UHC starts in ","extra":[{"text":"5 minutes","color":"red"}]}""")
            .setDisplayTime(Duration.newBuilder().setSeconds(5).setNanos(250_000_000))
            .setResourceLocation("textures/items/apple_golden.png")
            .build()
        assertCommands(listOf(ServerCommand.Notify("UHC Announcement", "UHC starts in 5 minutes", 5250, "textures/items/apple_golden.png")), message)

        val withIcon = DisplayNotificationMessage.newBuilder()
            .setTitle("Plain")
            .setIcon(Icon.newBuilder().setSimpleResourceLocation(SimpleResourceLocationIcon.newBuilder().setResourceLocation("minecraft:apple").setSize(8)))
            .build()
        assertCommands(listOf(ServerCommand.Notify("Plain", "", 0, "minecraft:apple")), withIcon)
    }

    @Test
    fun `reset notifications and unknown types`() {
        assertCommands(listOf(ServerCommand.ResetNotifications), ResetNotificationsMessage.getDefaultInstance())
        assertCommands(null, ResetServerRichPresenceMessage.getDefaultInstance())
    }

    @Test
    fun `apollo example json payloads`() {
        val combat = """{"apollo_module":"combat","enable":true,"properties":{"disable-miss-penalty":true},""" +
            """"@type":"type.googleapis.com/lunarclient.apollo.configurable.v1.ConfigurableSettings"}"""
        assertEquals(
            listOf(ServerCommand.SetOptions(mapOf("combat.disable-miss-penalty" to OptionValue.Bool(true)))),
            ApolloProtocol.decodeJson(combat.toByteArray(), knownKeys).commands,
        )
        val rollback = """{"apollo_module":"mod_setting","enable":true,"properties":{"lighting.enabled":null},""" +
            """"@type":"type.googleapis.com/lunarclient.apollo.configurable.v1.ConfigurableSettings"}"""
        assertEquals(
            listOf(ServerCommand.SetOptions(mapOf("lighting.enabled" to null))),
            ApolloProtocol.decodeJson(rollback.toByteArray(), knownKeys).commands,
        )
    }

    @Test
    fun `handshake parses with the generated classes`() {
        val handshake = Any.parseFrom(ApolloProtocol.encodeHandshake("1.2.3+1.21.1", "1.21.1")).unpack(PlayerHandshakeMessage::class.java)
        assertEquals("v1_21_1", handshake.minecraftVersion.enum)
        assertEquals("oneclient", handshake.lunarClientVersion.gitBranch)
        assertEquals("1.2.3+1.21.1", handshake.lunarClientVersion.semver)
        assertEquals("", handshake.lunarClientVersion.gitCommit)
    }

    @Test
    fun `handshake also goes out as JSON on apollo json`() {
        val any = Any.newBuilder()
        val registry = JsonFormat.TypeRegistry.newBuilder().add(PlayerHandshakeMessage.getDescriptor()).build()
        JsonFormat.parser().usingTypeRegistry(registry).merge(ApolloProtocol.encodeHandshake("1.2.3+1.21.1", "1.21.1", json = true).toString(Charsets.UTF_8), any)
        assertEquals(Any.parseFrom(ApolloProtocol.encodeHandshake("1.2.3+1.21.1", "1.21.1")), any.build())
    }

    @Test
    fun `any Apollo channel in a REGISTER triggers the handshake like Lunar Client`() {
        for (channel in listOf("lunar:apollo", "apollo:json", "lunarclient:pm")) {
            assertTrue(ApolloProtocol.triggersHandshake(listOf("minecraft:brand", channel)), channel)
        }
        assertFalse(ApolloProtocol.triggersHandshake(listOf("minecraft:brand", "bungeecord:main")))
    }

    @Test
    fun `colours keep a low alpha`() {
        for ((sent, argb) in listOf("ff0000" to 0x00FF0000, "0" to 0, "fff0000" to 0x0FFF0000, "ff112233" to 0xFF112233.toInt(), "#112233" to 0xFF112233.toInt())) {
            val message = Any.pack(settings("mod_setting", true, mapOf("damage-tint.vignette-color" to Value.newBuilder().setStringValue(sent).build())))
            val command = ApolloProtocol.decode(message.toByteArray(), knownKeys).commands!!.single() as ServerCommand.SetOptions
            assertEquals(argb, command.values["damage-tint.vignette-color"]?.asArgb())
        }
    }

    @Test
    fun `handshake uses Apollo's version names`() {
        assertEquals("v1_8", ApolloProtocol.apolloVersion("1.8.9"))
        assertEquals("v1_12", ApolloProtocol.apolloVersion("1.12.2"))
        assertEquals("v1_21_11", ApolloProtocol.apolloVersion("1.21.11"))
        assertEquals("v26_3", ApolloProtocol.apolloVersion("26.3"))
        val legacy = Any.parseFrom(ApolloProtocol.encodeHandshake("1.4.6+1.8.9", "1.8.9")).unpack(PlayerHandshakeMessage::class.java)
        assertEquals("v1_8", legacy.minecraftVersion.enum)
    }

    @Test
    fun `malformed input is rejected without errors`() {
        val valid = Any.pack(settings("combat", true, mapOf("disable-miss-penalty" to Value.newBuilder().setBoolValue(true).build()))).toByteArray()
        assertThrows<IllegalArgumentException> { ApolloProtocol.decode(valid.copyOf(valid.size - 1), knownKeys) }
        assertThrows<IllegalArgumentException> { ApolloProtocol.decode(ByteArray(ApolloProtocol.MAX_PACKET_BYTES + 1), knownKeys) }
        assertThrows<IllegalArgumentException> { ApolloProtocol.decodeJson("[1]".toByteArray(), knownKeys) }
        assertNull(ApolloProtocol.decode(ByteArray(0), knownKeys).commands)

        val random = Random(42)
        repeat(10_000) {
            val bytes = valid.copyOf()
            repeat(1 + random.nextInt(4)) { bytes[random.nextInt(bytes.size)] = random.nextInt(256).toByte() }
            try {
                ApolloProtocol.decode(bytes, knownKeys)
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun `malformed json is rejected without errors`() {
        val combat = """{"apollo_module":"combat","enable":true,"properties":{"disable-miss-penalty":true},""" +
            """"@type":"type.googleapis.com/lunarclient.apollo.configurable.v1.ConfigurableSettings"}"""
        val bad = listOf(
            "", "{", "not json", "null", "{}", """{"@type":5}""", combat.dropLast(1),
            "[".repeat(ApolloProtocol.MAX_PACKET_BYTES / 2), "{\"a\":".repeat(20_000),
        )
        for (text in bad) {
            assertThrows<IllegalArgumentException>(text.take(40)) { ApolloProtocol.decodeJson(text.toByteArray(), knownKeys) }
        }
        val oversized = combat.replace("\"enable\"", "\"pad\":\"" + "x".repeat(ApolloProtocol.MAX_PACKET_BYTES) + "\",\"enable\"")
        assertThrows<IllegalArgumentException> { ApolloProtocol.decodeJson(oversized.toByteArray(), knownKeys) }

        val random = Random(7)
        repeat(10_000) {
            val bytes = combat.toByteArray()
            repeat(1 + random.nextInt(4)) { bytes[random.nextInt(bytes.size)] = random.nextInt(256).toByte() }
            try {
                ApolloProtocol.decodeJson(bytes, knownKeys)
            } catch (_: IllegalArgumentException) {
            }
        }
    }
}
