package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.mediasession.MediaInfo
import org.polyfrost.mediasession.mediaInfo
import org.polyfrost.polyplus.client.media.PendingSeek
import org.polyfrost.polyplus.client.media.positionKnown
import org.polyfrost.polyplus.client.media.seekable
import org.polyfrost.polyplus.client.media.timeAt

class MediaPositionTest {
    private fun track(
        position: Long = 10_000L,
        sampledAt: Long = 0L,
        isPlaying: Boolean = true,
        speed: Double = 1.0,
        length: Long = 200_000L,
        estimated: Boolean = false,
        seek: Boolean = true,
    ): MediaInfo = mediaInfo("player") {
        title = "Song"
        artist = "Artist"
        playing = isPlaying
        positionMs = position
        positionEstimated = estimated
        lengthMs = length
        rate = speed
        sampledAtMs = sampledAt
        canSeek = seek
    }

    @Test
    fun `an estimated position without a length is unknown`() {
        assertFalse(track(estimated = true, length = 0L).positionKnown)
        assertTrue(track(estimated = true).positionKnown)
        assertTrue(track(length = 0L).positionKnown)
    }

    @Test
    fun `seeking needs a length and a player that supports it`() {
        assertTrue(track().seekable)
        assertFalse(track(length = 0L).seekable)
        assertFalse(track(seek = false).seekable)
    }

    @Test
    fun `a five second step from the start is five seconds`() {
        val info = track(length = 205_000L)
        assertEquals(5_000L, info.timeAt(5_000f / info.lengthMs))
    }

    @Test
    fun `lands once the player reports a position near the target`() {
        val seek = PendingSeek(100_000L, 1_000L)
        assertFalse(seek.landed(track(position = 100_000L, sampledAt = 900L)))
        assertFalse(seek.landed(track(position = 11_200L, sampledAt = 1_200L)))
        assertTrue(seek.landed(track(position = 100_000L, sampledAt = 1_200L)))
    }

    @Test
    fun `lands when paused after playing on from the target`() {
        assertTrue(PendingSeek(100_000L, 1_000L).landed(track(position = 101_200L, sampledAt = 2_300L, isPlaying = false)))
    }

    @Test
    fun `plays on from the target at the playback speed`() {
        val seek = PendingSeek(100_000L, 1_000L)
        assertEquals(101_000L, seek.positionAt(track(), 2_000L))
        assertEquals(102_000L, seek.positionAt(track(speed = 2.0), 2_000L))
        assertEquals(100_000L, seek.positionAt(track(isPlaying = false), 2_000L))
        assertEquals(100_000L, seek.positionAt(track(), 900L))
        assertEquals(200_000L, PendingSeek(199_900L, 1_000L).positionAt(track(), 2_000L))
    }
}
