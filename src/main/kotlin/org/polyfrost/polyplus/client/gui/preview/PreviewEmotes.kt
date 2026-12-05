package org.polyfrost.polyplus.client.gui.preview

import org.polyfrost.polyplus.client.cosmetics.CosmeticAssetCache
import org.polyfrost.polyplus.client.emotes.Emote
import org.polyfrost.polyplus.client.emotes.playback.EmoteController
import java.util.concurrent.atomic.AtomicInteger

internal object PreviewEmotes {
    private const val STILL_AT = 0.4f
    private const val UNTIMED_SECONDS = 2f
    private const val MS_PER_SECOND = 1000f

    private class Loop {
        val controller = EmoteController(preview = true)
        var shown: PreviewEmote? = null
    }

    private val idle = EmoteController()
    private val loops = HashMap<String, Loop>()
    private val stills = HashMap<Int, EmoteController>()
    private val plays = AtomicInteger()

    fun nextPlay(): Int = plays.incrementAndGet()

    fun controllerFor(source: PlayerPreviewSource): EmoteController {
        val wanted = (source as? PlayerPreviewSource.Override)?.emote ?: return idle
        val emote = CosmeticAssetCache.getEmote(wanted.id) ?: return idle
        if (wanted.still) return still(wanted.id, emote)
        val loop = loops.getOrPut(wanted.channel) { Loop() }
        val controller = loop.controller
        val playing = controller.playing
        val shown = loop.shown
        val requested = shown == null || wanted.id != shown.id || wanted.play > shown.play
        if (requested || playing == null || (playing !== emote && !controller.isBlendingOut)) {
            controller.play(emote)
            loop.shown = wanted
        }
        return controller
    }

    private fun still(id: Int, emote: Emote): EmoteController {
        val still = stills.getOrPut(id) { EmoteController(preview = true) }
        val seconds = emote.lengthSeconds.takeIf { it > 0f } ?: UNTIMED_SECONDS
        still.play(emote, elapsedMs = (seconds * STILL_AT * MS_PER_SECOND).toLong())
        return still
    }
}
