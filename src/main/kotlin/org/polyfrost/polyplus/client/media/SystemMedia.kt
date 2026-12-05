package org.polyfrost.polyplus.client.media

import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.mediasession.MediaCommand
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.MediaService
import org.polyfrost.mediasession.averageColor
import org.polyfrost.mediasession.vividColor
import org.polyfrost.polyplus.PolyPlusConstants
import org.slf4j.LoggerFactory
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object SystemMedia {
    private val logger = LoggerFactory.getLogger("${PolyPlusConstants.ID}/media")

    private val decoder: ExecutorService by lazy {
        Executors.newSingleThreadExecutor { task -> Thread(task, "PolyPlus Media Art").apply { isDaemon = true } }
    }

    @Volatile
    private var failed = false

    @Volatile
    private var decoding: ByteArray? = null

    @Volatile
    private var decoded: DecodedArt? = null

    class Art(val bitmap: PolyBitmap, val accent: Int, val average: Int?)

    class Paused internal constructor(val player: String, val atMs: Long)

    private class DecodedArt(val source: ByteArray, val art: Art?)

    fun supported(): Boolean = safely(false) { MediaService.isSupported() }

    fun acquire() = safely(Unit) { MediaService.acquire() }

    fun release() = safely(Unit) { MediaService.release() }

    fun current(): MediaInfo? = safely(null) { MediaService.current }

    fun playing(): Boolean = current()?.playing == true

    fun art(): Art? {
        val bytes = safely(null) { MediaService.art } ?: return null
        decoded?.let { if (it.source === bytes) return it.art }
        if (decoding !== bytes) {
            decoding = bytes
            safely(Unit) { decoder.execute { decode(bytes) } }
        }
        return null
    }

    fun previous() = send(MediaCommand.Previous)

    fun toggle() = send(MediaCommand.Toggle)

    fun next() = send(MediaCommand.Next)

    fun pause(): Paused? {
        val info = current()?.takeIf { it.playing && it.canToggle } ?: return null
        send(MediaCommand.Toggle)
        return Paused(info.player, System.currentTimeMillis())
    }

    fun resume(paused: Paused): Boolean {
        val info = current()?.takeIf { it.player == paused.player && it.canToggle } ?: return false
        if (info.playing && info.sampledAtMs >= paused.atMs) return false
        send(MediaCommand.Toggle)
        return true
    }

    private fun send(command: MediaCommand) = safely(Unit) { MediaService.send(command) }

    private fun decode(bytes: ByteArray) {
        val art = runCatching {
            PolyBitmap.decode(bytes)?.let { Art(it, vividColor(it.pixels, it.width, it.height), averageColor(it.pixels)) }
        }.getOrNull()
        if (decoding === bytes) decoded = DecodedArt(bytes, art)
    }

    private inline fun <T> safely(fallback: T, block: () -> T): T {
        if (failed) return fallback
        return runCatching(block).getOrElse { error ->
            failed = true
            logger.warn("System media controls are unavailable", error)
            fallback
        }
    }
}
