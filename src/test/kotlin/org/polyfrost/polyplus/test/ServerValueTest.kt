package org.polyfrost.polyplus.test

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.config.v1.Properties
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.polyplus.server.OneConfigBinding

class ServerValueTest {
    enum class Mode { HOLD, TOGGLE, OTHER }

    private val tree = Tree.tree("server-value-test.json").apply {
        put(
            Properties.simple("hold", null, null, Mode.HOLD),
            Properties.simple("toggle", null, null, Mode.TOGGLE),
            Properties.simple("other", null, null, Mode.OTHER),
            Properties.simple("index", null, null, 0),
            Properties.simple("hidden", null, null, true),
            Properties.simple("percent", null, null, 50f),
        )
    }

    private fun value(path: String, scale: Double? = null, invert: Boolean = false, enum: String? = null) =
        OneConfigBinding.create("key", "mod", tree, path, scale, invert, enum?.let { Json.parseToJsonElement(it) as JsonObject }).getOrThrow().serverValue()

    @Test
    fun `values are reported in the server's form`() {
        val modes = """{"false": "Hold", "true": "Toggle"}"""
        assertEquals(JsonPrimitive(false), value("hold", enum = modes))
        assertEquals(JsonPrimitive(true), value("toggle", enum = modes))
        assertEquals(JsonPrimitive(true), value("other", enum = modes))
        assertEquals(JsonPrimitive(false), value("index", enum = """{"false": 0, "true": 1}"""))
        assertEquals(JsonPrimitive(false), value("hidden", invert = true))
        assertEquals(JsonPrimitive(0.5), value("percent", scale = 100.0))
    }
}
