package org.polyfrost.polyplus.client.features

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.lobby.StartupOverlay
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.ModConfigDefaults
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import java.lang.management.ManagementFactory
import java.util.Locale

object StartupTimeNotice {
    private const val PROFILE_NOTICE_MS = 20_000L

    private var done = false

    fun register() {
        eventHandler { _: TickEvent.End -> check() }.register()
    }

    private fun check() {
        if (done || !loaded()) return
        done = true
        announceChangedProfiles()
        if (!PolyPlusConfig.startupTimeNotification) return
        val startMillis = runCatching { ManagementFactory.getRuntimeMXBean().startTime }.getOrNull() ?: return
        val seconds = (System.currentTimeMillis() - startMillis) / 1000.0
        runCatching { Notifications.info(setTitle(), String.format(Locale.ROOT, "Game loaded in %.1fs", seconds)) }
    }

    private fun announceChangedProfiles() {
        val profiles = ModConfigDefaults.changedProfiles.ifEmpty { return }
        runCatching {
            Notifications.builder(
                "StreamHider",
                "Server, location and password hiding is now off in these profiles: ${profiles.joinToString()}. " +
                    "If you stream with one, turn it back on in StreamHider's settings.",
            ).duration(PROFILE_NOTICE_MS).send()
        }
    }

    private fun loaded(): Boolean {
        if (StartupOverlay.active || ClientPlatform.currentScreen() == null) return false
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        return mc.isGameLoadFinished && mc.gui.overlay() == null
        //?} elif > 1.8.9 {
        /*return mc.isGameLoadFinished && mc.overlay == null
        *///?} else {
        /*return mc != null
        *///?}
    }

    private fun setTitle(): String {
        return if (LauncherEnvironment.isOneClient) "OneClient" else "PolyPlus"
    }
    
}
