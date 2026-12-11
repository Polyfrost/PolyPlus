package org.polyfrost.polyplus.client.emotes

import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess
import org.polyfrost.polyplus.client.gui.pausescreen.PausePlatform

object EmoteCamera {
    private const val BACK = 1
    private const val FRONT = 2

    private var restore: Int? = null
    private var third: Int? = null

    init {
        eventHandler<TickEvent.End> { tick() }
    }

    fun initialize() = Unit

    private fun tick() {
        val player = Minecraft.getInstance().player
        val controller = (player as? PlayerEmotesAccess)?.`polyplus$emoteController`()
        val emoting = controller != null && controller.isActive && !controller.isBlendingOut
        if (!emoting) {
            third = null
            val previous = restore ?: return
            restore = null
            if (!PausePlatform.firstPerson(PausePlatform.cameraMode)) PausePlatform.cameraMode = previous
            return
        }
        if (!PolyPlusCosmeticsConfig.emoteFrontCamera) return
        val mode = PausePlatform.cameraMode
        if (!PausePlatform.firstPerson(mode)) {
            third = mode
            return
        }
        val last = third
        if (last == null) {
            if (restore == null) restore = mode
            third = FRONT
            PausePlatform.cameraMode = FRONT
        } else {
            PausePlatform.cameraMode = if (last == FRONT) BACK else FRONT
        }
    }
}
