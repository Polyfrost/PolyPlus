package org.polyfrost.polyplus.compat

import org.polyfrost.mediasession.MediaFilter
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.polyplus.client.media.SystemMedia

object EvergreenMediaCompat {
    private const val MEDIA_HUD = "org.polyfrost.evergreenhud.client.hud.media.MediaHud"

    @JvmStatic
    fun filterChanged(filter: MediaFilter) = SystemMedia.filterCard(cardFilter(filter))

    // EvergreenHUD keeps its last filter after the Media Player HUD is gone
    @JvmStatic
    fun hudRemoved() {
        if (HudManager.activeInstances.none { it.javaClass.name == MEDIA_HUD }) SystemMedia.filterCard(MediaFilter())
    }

    internal fun cardFilter(filter: MediaFilter): MediaFilter = if (filter.sources.isEmpty()) MediaFilter() else filter
}
