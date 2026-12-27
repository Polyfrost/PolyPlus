package org.polyfrost.polyplus.compat

//? if >= 26.1 {
import net.minecraft.client.multiplayer.ClientLevel
import org.apache.logging.log4j.LogManager
import java.lang.reflect.Method

internal object SkyboxifyCompat {
    private const val API = "btw.lowercase.skyboxify.api.SkyboxifyImpl"
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/SkyboxifyCompat"))

    private val manager: Pair<Any, Method>? by lazy {
        hook.attempt("Couldn't hook Skyboxify; the lobby won't show custom skies", null) {
            val manager = Class.forName(API).getMethod("skyboxManager").invoke(null)
            manager to manager.javaClass.getMethod("tick", ClientLevel::class.java)
        }
    }

    fun tick(level: ClientLevel) {
        if (!Mods.skyboxify || hook.broken) return
        val (manager, tick) = manager ?: return
        hook.attempt("Couldn't update Skyboxify's skies for the lobby", Unit) { tick.invoke(manager, level) }
    }
}
//?}
