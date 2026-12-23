package org.polyfrost.polyplus.client.media

import org.polyfrost.mediasession.MediaInfo
import kotlin.math.abs

internal const val SEEK_HOLD_MILLIS = 1_500L
private const val SEEK_LANDED_MILLIS = 1_000L

internal val MediaInfo.positionKnown: Boolean get() = !positionEstimated || lengthMs > 0L

internal val MediaInfo.seekable: Boolean get() = canSeek && lengthMs > 0L

internal fun MediaInfo.sameTrack(other: MediaInfo): Boolean =
    session == other.session && title == other.title && artist == other.artist

/** Stands in for the player's own position until it reports one near [positionMs]. */
internal class PendingSeek(private val track: MediaInfo, private val positionMs: Long, private val atMs: Long) {
    fun positionAt(info: MediaInfo, nowMs: Long): Long {
        val reported = info.positionAt(nowMs)
        if (!info.sameTrack(track)) return reported
        val elapsed = if (info.playing) ((nowMs - atMs).coerceAtLeast(0L) * info.rate).toLong() else 0L
        val expected = (positionMs + elapsed).coerceAtMost(info.lengthMs)
        val landed = info.sampledAtMs > atMs && abs(reported - expected) < SEEK_LANDED_MILLIS
        return if (landed) reported else expected
    }
}
