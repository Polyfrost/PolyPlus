package org.polyfrost.polyplus.client.media

import org.polyfrost.mediasession.MediaInfo
import kotlin.math.roundToLong

internal const val SEEK_HOLD_MILLIS = 1_500L
private const val SEEK_SLACK_MILLIS = 1_000L

internal val MediaInfo.positionKnown: Boolean get() = !positionEstimated || lengthMs > 0L

internal val MediaInfo.seekable: Boolean get() = canSeek && lengthMs > 0L

internal fun MediaInfo.timeAt(fraction: Float): Long = (fraction.toDouble() * lengthMs).roundToLong()

/** Stands in for the player's own position until [landed]. */
internal class PendingSeek(private val positionMs: Long, private val atMs: Long) {
    fun positionAt(info: MediaInfo, nowMs: Long): Long =
        (positionMs + if (info.playing) played(info, nowMs) else 0L).coerceAtMost(info.lengthMs)

    fun landed(info: MediaInfo): Boolean = info.sampledAtMs > atMs &&
        info.positionMs in positionMs - SEEK_SLACK_MILLIS..positionMs + played(info, info.sampledAtMs) + SEEK_SLACK_MILLIS

    private fun played(info: MediaInfo, untilMs: Long): Long = ((untilMs - atMs).coerceAtLeast(0L) * info.rate).toLong()
}
