package org.polyfrost.polyplus.compat

import org.apache.logging.log4j.LogManager
import java.util.LinkedList

object LanguageReloadCompat {
    private const val CONFIG_CLASS = "jerozgen.languagereload.config.Config"
    private const val DEFAULT_LANGUAGE = "en_us"

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/LanguageReloadCompat"))

    fun select(code: String) {
        if (hook.broken || !Mods.loaded("languagereload")) return
        hook.attempt("Could not update Language Reload's language; untranslated text may show raw keys until restart", Unit) {
            val type = Class.forName(CONFIG_CLASS)
            val config = type.getMethod("getInstance").invoke(null)
            val language = type.getField("language")
            val fallbacks = type.getField("fallbacks")
            val current = language.get(config) as String
            if (current == code) return@attempt
            type.getField("previousLanguage").set(config, current)
            type.getField("previousFallbacks").set(config, fallbacks.get(config))
            language.set(config, code)
            fallbacks.set(config, LinkedList<String>().apply { if (code != DEFAULT_LANGUAGE) add(DEFAULT_LANGUAGE) })
            type.getMethod("save").invoke(null)
        }
    }
}
