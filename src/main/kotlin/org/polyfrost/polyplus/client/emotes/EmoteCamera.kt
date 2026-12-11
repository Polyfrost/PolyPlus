package org.polyfrost.polyplus.client.emotes

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess
import org.polyfrost.polyplus.client.gui.pausescreen.PausePlatform

object EmoteCamera {
    private const val FRONT = 2

    private var restore: Int? = null

    init {
        eventHandler<TickEvent.End> { tick() }
    }

    fun initialize() = Unit

    private fun tick() {
        val player = Minecraft.getInstance().player
        val controller = (player as? PlayerEmotesAccess)?.`polyplus$emoteController`()
        val emoting = controller != null && controller.isActive && !controller.isBlendingOut
        val previous = restore
        if (emoting && previous == null) {
            if (!PolyPlusCosmeticsConfig.emoteFrontCamera) return
            val mode = PausePlatform.cameraMode
            if (!PausePlatform.firstPerson(mode)) return
            restore = mode
            PausePlatform.cameraMode = FRONT
        } else if (!emoting && previous != null) {
            restore = null
            if (PausePlatform.cameraMode == FRONT) PausePlatform.cameraMode = previous
        }
    }
}
