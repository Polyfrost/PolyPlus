package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import com.mojang.realmsclient.RealmsMainScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.gui.PolyPlusLobbyScreen
import org.polyfrost.polyplus.client.gui.PolyPlusMainMenuScreen

object VanillaMenuResets {
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/VanillaMenuResets"))

    private val autoReconnect: Class<*>? by lazy {
        if (Mods.loaded("autoreconnectrf")) Class.forName("dev.terminalmc.autoreconnectrf.AutoReconnect") else null
    }

    private val cancelCountdown: (() -> Unit)? by lazy {
        autoReconnect?.getMethod("cancelActiveReconnect")?.let { cancel -> { cancel.invoke(null); Unit } }
    }

    private val resets: List<() -> Unit> by lazy {
        listOfNotNull(
            autoReconnect?.getMethod("cancelAutoReconnect")?.let { cancel -> { cancel.invoke(null); Unit } },
            if (Mods.loaded("autorelog")) {
                val type = Class.forName("com.scubakay.autorelog.util.Reconnect")
                val instance = type.getMethod("getInstance")
                val deactivate = type.getMethod("deactivate")
                ({ deactivate.invoke(instance.invoke(null)) })
            } else null,
        )
    }

    @JvmStatic
    fun onShown(requested: Screen?, shown: Screen?) {
        if (isVanillaMenu(shown)) return
        if (isVanillaMenu(requested) || shown is PolyPlusLobbyScreen || shown is PolyPlusMainMenuScreen) reset()
    }

    @JvmStatic
    fun reset() {
        if (hook.broken) return
        hook.attempt("Could not reset another mod's saved server; it may reconnect to an old target", Unit) {
            resets.forEach { it() }
        }
    }

    @JvmStatic
    fun cancelCountdowns() {
        if (hook.broken) return
        hook.attempt("Could not stop another mod's reconnect countdown; it may reconnect twice", Unit) {
            cancelCountdown?.invoke()
        }
    }

    private fun isVanillaMenu(screen: Screen?): Boolean =
        screen is TitleScreen || screen is JoinMultiplayerScreen || screen is SelectWorldScreen || screen is RealmsMainScreen
}
//?}
