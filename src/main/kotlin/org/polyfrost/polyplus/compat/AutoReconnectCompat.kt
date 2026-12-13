package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import org.apache.logging.log4j.LogManager

/** Auto Reconnect Reforged only publishes Fabric, NeoForge and Quilt builds for modern versions, so the 1.8.9 node has nothing to talk to. */
object AutoReconnectCompat {
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/AutoReconnect"))

    private val type: Class<*>? by lazy {
        if (Mods.loaded("autoreconnectrf")) Reflect.find("dev.terminalmc.autoreconnectrf.AutoReconnect") else null
    }

    /** Stops the countdown and forgets the server, for when the player leaves the disconnect screen. */
    fun cancel() = call("cancelAutoReconnect")

    /** Stops the running countdown, for when we start the reconnect ourselves. */
    fun cancelActive() = call("cancelActiveReconnect")

    private fun call(name: String) {
        val owner = type ?: return
        if (hook.broken) return
        hook.attempt("Could not stop Auto Reconnect Reforged; it may reconnect on its own", Unit) {
            owner.getMethod(name).invoke(null)
            Unit
        }
    }
}
//?}
