package org.polyfrost.polyplus.compat

import org.apache.logging.log4j.LogManager
import org.polyfrost.mediasession.MediaFilter
import java.lang.reflect.Method

object EvergreenMediaCompat {
    private const val API = "org.polyfrost.evergreenhud.client.api.MediaHudApi"

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/EvergreenMediaCompat"))

    // null on EvergreenHUD versions without this API
    private val getFilter: Method? by lazy {
        if (Mods.evergreenHud) Reflect.find(API)?.let { Reflect.method(it, "getFilter") } else null
    }

    /** The Media Player HUD's filter when it names any sources, otherwise the default one. */
    fun cardFilter(): MediaFilter {
        val getter = getFilter ?: return MediaFilter()
        val filter = hook.attempt("Could not read EvergreenHUD's media sources", null) { getter.invoke(null) as MediaFilter? }
        return filter?.takeIf { it.sources.isNotEmpty() } ?: MediaFilter()
    }
}
