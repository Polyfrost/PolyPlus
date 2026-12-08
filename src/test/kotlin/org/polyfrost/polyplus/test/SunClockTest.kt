package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.SunClock
import java.time.OffsetDateTime
import java.time.ZoneId

class SunClockTest {
    private fun clock(at: String, zone: String): Long =
        SunClock.clock(OffsetDateTime.parse(at).toInstant(), SunClock.place(ZoneId.of(zone)))

    private fun dark(clock: Long) = clock in 13250L..22750L

    @Test
    fun `eastern winter evening is dark after an early sunset`() {
        assertTrue(dark(clock("2026-12-08T16:49-05:00", "America/Toronto")))
        assertTrue(dark(clock("2026-12-08T16:49-05:00", "America/Montreal")))
        assertTrue(!dark(clock("2026-12-08T15:30-05:00", "America/Toronto")))
    }

    @Test
    fun `summer time keeps long evenings light`() {
        assertTrue(!dark(clock("2026-07-01T21:00+01:00", "Europe/London")))
        assertTrue(dark(clock("2026-07-01T23:00+01:00", "Europe/London")))
        assertTrue(!dark(clock("2026-12-08T17:30+01:00", "Europe/Madrid")))
    }

    @Test
    fun `southern hemisphere seasons are flipped`() {
        assertTrue(!dark(clock("2026-12-08T19:30+11:00", "Australia/Sydney")))
        assertTrue(dark(clock("2026-06-20T18:00+10:00", "Australia/Sydney")))
    }

    @Test
    fun `tropics and poles`() {
        assertTrue(dark(clock("2026-12-08T19:45+08:00", "Asia/Singapore")))
        assertTrue(!dark(clock("2026-06-20T18:30+08:00", "Asia/Singapore")))
        assertTrue(dark(clock("2026-12-08T12:00+01:00", "Arctic/Longyearbyen")))
        assertTrue(!dark(clock("2026-06-20T01:00+02:00", "Arctic/Longyearbyen")))
    }

    @Test
    fun `noon maps to the top of the day`() {
        val noon = clock("2026-03-20T13:05+08:00", "Asia/Singapore")
        assertTrue(noon in 5500L..6500L, "noon was $noon")
        assertEquals(720f, SunClock.dialMinute(6000L), 0.5f)
        assertEquals(1080f, SunClock.dialMinute(12800L), 0.5f)
        assertEquals(360f, SunClock.dialMinute(23200L), 0.5f)
    }
}
