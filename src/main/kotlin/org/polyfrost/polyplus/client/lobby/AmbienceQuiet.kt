package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.internal.ui.sound.UiSounds
import org.polyfrost.polyplus.client.PolyPlusLobbyConfig
import org.polyfrost.polyplus.client.media.SystemMedia
import org.polyfrost.polyplus.client.utils.ClientPlatform

object AmbienceQuiet {
    private const val CHECK_TICKS = 10

    private var ticks = 0
    private var watching = false

    @JvmStatic
    var quiet = false
        private set

    fun tick() {
        if (++ticks < CHECK_TICKS) return
        ticks = 0
        val watch = PolyPlusLobbyConfig.muteAmbienceDuringMedia && SystemMedia.supported() && menusOpen()
        if (watch != watching) {
            watching = watch
            if (watch) SystemMedia.acquireComputer() else SystemMedia.releaseComputer()
        }
        val now = PolyPlusLobbyConfig.lobbyMusicMuted || watching && SystemMedia.playing()
        if (now == quiet) return
        quiet = now
        val _ = runCatching { (UiSounds as Any as UiAmbienceAccess).`polyplus$setQuiet`(now) }
    }

    private fun menusOpen(): Boolean = Minecraft.getInstance().level == null || ClientPlatform.currentScreen() != null
}
