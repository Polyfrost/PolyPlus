package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.features.PerfTelemetry
import kotlin.math.abs

class PerfTelemetryTest {
    private fun histogramOf(vararg frameNanos: Long): IntArray {
        val histogram = IntArray(PerfTelemetry.bucket(1_999_999_999L) + 1)
        frameNanos.forEach { histogram[PerfTelemetry.bucket(it)]++ }
        return histogram
    }

    private fun near(expected: Long, actual: Long, tolerance: Long) =
        assertTrue(abs(expected - actual) <= tolerance, "expected ~$expected, got $actual")

    @Test
    fun `percentiles pick the slow tail`() {
        val frames = LongArray(990) { 6_900_000L } + LongArray(9) { 20_000_000L } + longArrayOf(100_000_000L)
        val histogram = histogramOf(*frames)
        near(6_900_000L, PerfTelemetry.quantileNanos(histogram, frames.size, 0.5), 50_000L)
        near(20_000_000L, PerfTelemetry.quantileNanos(histogram, frames.size, 0.999), 50_000L)
        near(6_900_000L, PerfTelemetry.quantileNanos(histogram, frames.size, 0.99), 50_000L)
    }

    @Test
    fun `coarse buckets cover long frames`() {
        val histogram = histogramOf(500_000_000L)
        near(500_000_000L, PerfTelemetry.quantileNanos(histogram, 1, 0.5), 1_000_000L)
    }

    @Test
    fun `pack hash matches the backend`() {
        val hash = PerfTelemetry.packHash(mapOf("a-b" to "1", "a" to "2.0+mc1.21"))
        assertTrue(hash == "fcf4abafd64ad5196c140f3f56261f73d1c4f3eea0e259c46ab5841f42d0374d", hash)
    }

    @Test
    fun `frames above 1000 fps are not biased low`() {
        val frames = LongArray(1000) { 730_000L }
        val histogram = histogramOf(*frames)
        near(730_000L, PerfTelemetry.quantileNanos(histogram, frames.size, 0.5), 5_000L)
        near(730_000L, PerfTelemetry.quantileNanos(histogram, frames.size, 0.999), 5_000L)
    }

    @Test
    fun `quantiles return the bucket midpoint`() {
        near(6_925_000L, PerfTelemetry.quantileNanos(histogramOf(6_900_000L), 1, 0.5), 0L)
        near(500_500_000L, PerfTelemetry.quantileNanos(histogramOf(500_000_000L), 1, 0.5), 0L)
        near(5_000L, PerfTelemetry.quantileNanos(histogramOf(1L), 1, 0.5), 0L)
    }

    @Test
    fun `server addresses normalize to the registrable domain`() {
        assertEquals("hypixel.net", PerfTelemetry.normalizeServer("mc.hypixel.net"))
        assertEquals("hypixel.net", PerfTelemetry.normalizeServer("MC.Hypixel.NET:25565"))
        assertEquals("hypixel.net", PerfTelemetry.normalizeServer(" mc.hypixel.net. "))
        assertEquals("hypixel.net", PerfTelemetry.normalizeServer("hypixel.net"))
        assertEquals("x.co.uk", PerfTelemetry.normalizeServer("play.x.co.uk"))
        assertEquals("x.co.uk", PerfTelemetry.normalizeServer("x.co.uk"))
        assertEquals("example.notatld", PerfTelemetry.normalizeServer("mc.example.notatld"))
        assertEquals("ex_ample.net", PerfTelemetry.normalizeServer("mc.ex_ample.net"))
        assertEquals("ip", PerfTelemetry.normalizeServer("192.168.1.20:25566"))
        assertEquals("ip", PerfTelemetry.normalizeServer("[2001:db8::1]:25565"))
        assertEquals("ip", PerfTelemetry.normalizeServer("2001:db8::1"))
        assertEquals("ip", PerfTelemetry.normalizeServer("localhost:25565"))
        assertEquals("ip", PerfTelemetry.normalizeServer("myserver"))
        assertNull(PerfTelemetry.normalizeServer("  "))
    }

    @Test
    fun `registry output yields the processor name`() {
        val output = "\r\nHKEY_LOCAL_MACHINE\\HARDWARE\\DESCRIPTION\\System\\CentralProcessor\\0\r\n    ProcessorNameString    REG_SZ    AMD Ryzen 7 5800X3D 8-Core Processor            \r\n\r\n"
        assertEquals("AMD Ryzen 7 5800X3D 8-Core Processor", PerfTelemetry.registryString(output))
        assertNull(PerfTelemetry.registryString("ERROR: The system was unable to find the specified registry key or value."))
    }
}
