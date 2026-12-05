package org.polyfrost.polyplus.client

import com.google.gson.JsonParser

/**
 * Plain-English replacements for other mods' setting text, applied on top of their own en_us strings.
 * Only keys a mod already defines are replaced, so a renamed key falls back to the mod's text.
 */
object LangOverrides {
    private val overrides: Map<String, String> by lazy {
        val stream = LangOverrides::class.java.getResourceAsStream("/assets/polyplus/lang_overrides/en_us.json")
            ?: return@lazy emptyMap()
        stream.reader().use { reader ->
            JsonParser.parseReader(reader).asJsonObject.entrySet().associate { (key, value) -> key to value.asString }
        }
    }

    @JvmStatic
    fun apply(translations: MutableMap<String, String>) {
        for ((key, value) in overrides) {
            if (key in translations) translations[key] = value
        }
    }
}
