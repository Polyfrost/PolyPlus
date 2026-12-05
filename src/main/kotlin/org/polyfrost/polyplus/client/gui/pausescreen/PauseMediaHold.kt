package org.polyfrost.polyplus.client.gui.pausescreen

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.PauseScreen
//?} else {
/*import net.minecraft.client.gui.screen.menu.GameMenuScreen as PauseScreen
*///?}
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.media.SystemMedia
import org.polyfrost.polyplus.client.utils.ClientPlatform

private const val SETTLE_MS = 2000L

internal object PauseMediaHold {
    private var inMenu = false
    private var paused: SystemMedia.Paused? = null
    private var track: MediaInfo? = null
    private var warm = false
    private var warmUntil = 0L

    fun initialize() {
        eventHandler { _: TickEvent.End -> runCatching { tick() } }
    }

    private fun tick() {
        val inWorld = PausePlatform.player() != null
        val enabled = inWorld && PolyPlusPauseConfig.pauseMediaInMenu && SystemMedia.supported()
        val screen = ClientPlatform.currentScreen()
        when {
            !inWorld -> forget()
            screen == null && ClientPlatform.windowFocused() -> finish()
            screen == null -> watch()
            !inMenu && enabled && isPauseMenu(screen) -> start()
            else -> watch()
        }
        setWarm(enabled || paused != null || System.currentTimeMillis() < warmUntil)
    }

    private fun isPauseMenu(screen: Any): Boolean = when (screen) {
        is OneClientPauseScreen -> true
        //? if > 1.8.9 {
        is PauseScreen -> screen.showsPauseMenu()
        //?} else {
        /*is PauseScreen -> true
        *///?}
        else -> false
    }

    private fun start() {
        inMenu = true
        if (!ClientPlatform.windowFocused()) return
        val info = SystemMedia.current()
        paused = SystemMedia.pause()
        track = info.takeIf { paused != null }
    }

    private fun watch() {
        val token = paused ?: return
        val info = SystemMedia.current()?.takeIf { it.player == token.player } ?: return
        val changed = info.title != track?.title || info.artist != track?.artist
        val resumedByUser = info.playing && info.sampledAtMs > token.atMs + SETTLE_MS
        if (changed || resumedByUser) {
            paused = null
            track = null
        }
    }

    private fun finish() {
        watch()
        val token = paused
        if (token != null && SystemMedia.resume(token)) warmUntil = System.currentTimeMillis() + SETTLE_MS
        forget()
    }

    private fun forget() {
        inMenu = false
        paused = null
        track = null
    }

    private fun setWarm(wanted: Boolean) {
        if (wanted == warm) return
        warm = wanted
        if (wanted) SystemMedia.acquire() else SystemMedia.release()
    }
}
