package org.polyfrost.polyplus.compat

import org.apache.logging.log4j.LogManager

object LitematicaCompat {
    private const val RENDERER = "fi.dy.masa.litematica.render.LitematicaRenderer"

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/LitematicaCompat"))
    private var ready = false

    @JvmStatic
    fun prepareRenderer() {
        if (ready || !Mods.litematica || hook.broken) return
        hook.attempt("Could not prepare the Litematica renderer for the lobby", Unit) {
            val owner = Class.forName(RENDERER)
            val instance = owner.getMethod("getInstance").invoke(null)
            owner.getMethod("getWorldRenderer").invoke(instance)
            ready = true
        }
    }
}
