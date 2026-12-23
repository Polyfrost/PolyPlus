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

class MediaPositionTest {
    private fun track(
        position: Long = 10_000L,
        sampledAt: Long = 0L,
        name: String = "Song",
        isPlaying: Boolean = true,
        speed: Double = 1.0,
        length: Long = 200_000L,
        estimated: Boolean = false,
        seek: Boolean = true,
    ): MediaInfo = mediaInfo("player") {
        title = name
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
    fun `holds the target until the player reports it`() {
        val seek = PendingSeek(track(), 100_000L, 1_000L)
        assertEquals(100_500L, seek.positionAt(track(), 1_500L))
        assertEquals(100_500L, seek.positionAt(track(position = 11_200L, sampledAt = 1_200L), 1_500L))
        assertEquals(100_300L, seek.positionAt(track(position = 100_000L, sampledAt = 1_200L), 1_500L))
    }

    @Test
    fun `holds still while paused and follows the playback speed`() {
        val seek = PendingSeek(track(), 100_000L, 1_000L)
        assertEquals(100_000L, seek.positionAt(track(isPlaying = false), 2_000L))
        assertEquals(102_000L, seek.positionAt(track(speed = 2.0), 2_000L))
        assertEquals(100_000L, seek.positionAt(track(), 900L))
    }

    @Test
    fun `stops at the end and lets go when the track changes`() {
        val seek = PendingSeek(track(), 199_900L, 1_000L)
        assertEquals(200_000L, seek.positionAt(track(), 2_000L))
        assertEquals(1_000L, seek.positionAt(track(position = 0L, sampledAt = 1_000L, name = "Next"), 2_000L))
    }
}
