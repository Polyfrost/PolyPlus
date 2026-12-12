package org.polyfrost.polyplus.client.emotes

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.WorldEvent
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess
import org.polyfrost.polyplus.client.emotes.playback.EmoteController
import org.polyfrost.polyplus.client.gui.pausescreen.PausePlatform
import org.polyfrost.polyplus.client.gui.pausescreen.PauseStage

object EmoteCamera {
    private const val FRONT = 2

    private var owner: EmoteController? = null
    private var restore: Int? = null

    init {
        eventHandler<WorldEvent.Unload> { release() }
    }

    fun initialize() = Unit

    @JvmStatic
    fun skipsFirstPerson(): Boolean = owner != null

    internal fun started(controller: EmoteController) {
        if (owner != null || !PolyPlusCosmeticsConfig.emoteFrontCamera || controller !== localController()) return
        owner = controller
        val mode = PauseStage.restingCameraMode
        if (PausePlatform.firstPerson(mode)) {
            restore = mode
            PauseStage.restingCameraMode = FRONT
        }
    }

    internal fun stopped(controller: EmoteController) {
        if (owner === controller) release()
    }

    /** Frees the camera when the local controller is dropped without stopping, on respawn or world unload. */
    @JvmStatic
    fun release() {
        owner = null
        val previous = restore ?: return
        restore = null
        if (!PausePlatform.firstPerson(PauseStage.restingCameraMode)) PauseStage.restingCameraMode = previous
    }

    private fun localController(): EmoteController? =
        (Minecraft.getInstance().player as? PlayerEmotesAccess)?.`polyplus$emoteController`()
}
