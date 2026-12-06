package org.polyfrost.polyplus.client.gui.pausescreen

import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.gui.widgets.ShellWidgetRegistry
import org.polyfrost.polyplus.client.gui.widgets.WidgetSurface
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.media.SystemMedia

private const val WARM_CHECK_TICKS = 10

internal object PauseMedia {
    private var warm = false
    private var ticks = 0

    fun keepWarmInWorld(widgetId: String) {
        eventHandler { _: TickEvent.End ->
            if (++ticks >= WARM_CHECK_TICKS) {
                ticks = 0
                setWarm(wantsWarm(widgetId))
            }
        }
    }

    private fun wantsWarm(widgetId: String): Boolean = runCatching {
        SystemMedia.supported() && when {
            LobbyScene.showing() -> ShellWidgetRegistry.contains(WidgetSurface.LOBBY, widgetId)
            PausePlatform.player() != null -> ShellWidgetRegistry.contains(WidgetSurface.PAUSE, widgetId)
            else -> false
        }
    }.getOrDefault(false)

    private fun setWarm(wanted: Boolean) {
        if (wanted == warm) return
        warm = wanted
        if (wanted) SystemMedia.acquire() else SystemMedia.release()
    }

    fun read(): PauseMediaTrack? {
        val info = SystemMedia.current() ?: return null
        val art = SystemMedia.art()
        return PauseMediaTrack(
            info.title,
            info.artist,
            info.player,
            info.playing,
            info.positionMs,
            info.lengthMs,
            info.sampledAtMs,
            info.rate,
            info.canPrevious,
            info.canNext,
            info.canToggle,
            art?.bitmap,
            art?.accent,
            art?.average,
        )
    }
}
