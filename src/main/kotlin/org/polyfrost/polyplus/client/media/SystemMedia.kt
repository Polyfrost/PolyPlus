package org.polyfrost.polyplus.client.media

import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.mediasession.MediaCommand
import org.polyfrost.mediasession.MediaFilter
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.MediaService
import org.polyfrost.mediasession.MediaWatcher
import org.polyfrost.mediasession.averageColor
import org.polyfrost.mediasession.vividColor
import org.polyfrost.polyplus.PolyPlusConstants
import org.slf4j.LoggerFactory
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

object SystemMedia {
    private val logger = LoggerFactory.getLogger("${PolyPlusConstants.ID}/media")

    private val card by lazy { MediaWatcher() }

    // Pause media and Mute During Media are about what plays on the computer, not what the card shows
    private val computer by lazy { MediaWatcher() }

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

    class Paused internal constructor(val session: String, val atMs: Long)

    private class DecodedArt(val source: ByteArray, val art: Art?)

    fun supported(): Boolean = safely(false) { MediaService.isSupported() }

    fun acquire() = safely(Unit) { card.acquire() }

    fun release() = safely(Unit) { card.release() }

    fun current(): MediaInfo? = safely(null) { card.current }

    fun filterCard(filter: MediaFilter) = safely(Unit) { card.filter = filter }

    fun acquireComputer() = safely(Unit) { computer.acquire() }

    fun releaseComputer() = safely(Unit) { computer.release() }

    fun onComputer(): MediaInfo? = safely(null) { computer.current }

    fun session(id: String): MediaInfo? = safely(null) { MediaService.sessions.firstOrNull { it.session == id } }

    fun playing(): Boolean = onComputer()?.playing == true

    fun art(): Art? {
        val bytes = safely(null) { card.art } ?: return null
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

    fun seek(info: MediaInfo, positionMs: Long) = safely(Unit) { MediaService.seek(info, positionMs) }

    fun pause(): Paused? {
        val info = onComputer()?.takeIf { it.playing && (it.canPause || it.canToggle) } ?: return null
        safely(Unit) { MediaService.send(info, MediaCommand.Pause) }
        return Paused(info.session, System.currentTimeMillis())
    }

    fun resume(paused: Paused): Boolean {
        val info = session(paused.session)?.takeIf { it.canPlay || it.canToggle } ?: return false
        if (info.playing && info.sampledAtMs >= paused.atMs) return false
        safely(Unit) { MediaService.send(info, MediaCommand.Play) }
        return true
    }

    private fun send(command: MediaCommand) = safely(Unit) { card.send(command) }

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
