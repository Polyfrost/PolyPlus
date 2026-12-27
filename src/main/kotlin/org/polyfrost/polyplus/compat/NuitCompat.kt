package org.polyfrost.polyplus.compat

//? if >= 26.1 {
import net.minecraft.client.multiplayer.ClientLevel
import org.apache.logging.log4j.LogManager
import java.lang.reflect.Method

internal object NuitCompat {
    private const val MANAGER = "me.flashyreese.mods.nuit.SkyboxManager"
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/NuitCompat"))

    private val manager: Pair<Any, Method>? by lazy {
        hook.attempt("Couldn't hook Nuit; the lobby won't show custom skies", null) {
            val manager = Class.forName(MANAGER).getMethod("getInstance").invoke(null)
            manager to manager.javaClass.getMethod("tick", ClientLevel::class.java)
        }
    }

    fun tick(level: ClientLevel) {
        if (!Mods.nuit || hook.broken) return
        val (manager, tick) = manager ?: return
        hook.attempt("Couldn't update Nuit's skies for the lobby", Unit) { tick.invoke(manager, level) }
    }
}
//?}
