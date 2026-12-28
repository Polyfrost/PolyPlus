package org.polyfrost.polyplus.server

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object TextComponents {
    private const val MAX_DEPTH = 32
    private const val MAX_LENGTH = 4096
    private val FORMATTING = Regex("§.?")
    private val PLACEHOLDER = Regex("%(?:(\\d+)\\$)?s")

    /** Deepest component nesting a server's JSON text may use; deeper text is shown empty. */
    const val MAX_COMPONENT_DEPTH = 64

    /** Passed as arguments, so a translation comes back as a format that takes the real ones. */
    private val PLACEHOLDERS = Array(16) { "%${it + 1}\$s" }

    /** Turns a translation key and its arguments into text in the client's language, or returns the key if there is none. */
    @Volatile
    internal var language: (String, Array<String>) -> String = { key, _ -> key }

    fun toPlainText(json: String): String {
        // too deep to read safely, and its raw JSON would be a wall of brackets
        if (nestsDeeperThan(json, MAX_COMPONENT_DEPTH)) return ""
        val element = runCatching { Json.parseToJsonElement(json) }.getOrNull() ?: return clean(json)
        val out = StringBuilder()
        append(element, out, 0)
        return clean(out.toString())
    }

    /** Whether [json] nests brackets deeper than [limit] outside string literals; read without parsing, so any input is safe. */
    fun nestsDeeperThan(json: String, limit: Int): Boolean {
        var depth = 0
        var inString = false
        var escaped = false
        for (c in json) {
            when {
                escaped -> escaped = false
                inString && c == '\\' -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' || c == '[' -> if (++depth > limit) return true
                c == '}' || c == ']' -> if (depth > 0) depth-- // stray closers can't buy extra depth
            }
        }
        return false
    }

    private fun append(element: JsonElement, out: StringBuilder, depth: Int) {
        if (depth > MAX_DEPTH || out.length > MAX_LENGTH) return
        when (element) {
            is JsonPrimitive -> out.append(element.content)

            is JsonArray -> element.forEach { append(it, out, depth + 1) }

            is JsonObject -> {
                val text = element.string("text")
                val key = element.string("translate")
                when {
                    text != null -> out.append(text)

                    key != null -> {
                        val format = language(key, PLACEHOLDERS).takeIf { it != key } ?: element.string("fallback") ?: key
                        appendTranslation(format, element["with"] as? JsonArray, out, depth)
                    }

                    element.string("keybind") != null -> out.append(element.string("keybind"))

                    element.string("selector") != null -> out.append(element.string("selector"))

                    element["score"] is JsonObject -> (element["score"] as JsonObject).string("value")?.let(out::append)
                }
                (element["extra"] as? JsonArray)?.forEach { append(it, out, depth + 1) }
            }
        }
    }

    private fun appendTranslation(format: String, args: JsonArray?, out: StringBuilder, depth: Int) {
        var next = 0
        var last = 0
        for (match in PLACEHOLDER.findAll(format)) {
            out.append(format, last, match.range.first)
            val index = match.groupValues[1].toIntOrNull()?.minus(1) ?: next++
            args?.getOrNull(index)?.let { append(it, out, depth + 1) }
            last = match.range.last + 1
        }
        out.append(format, last, format.length)
    }

    private fun JsonObject.string(name: String): String? = (this[name] as? JsonPrimitive)?.takeIf { it.isString }?.content

    private fun clean(text: String): String = FORMATTING.replace(text, "").take(MAX_LENGTH)
}
