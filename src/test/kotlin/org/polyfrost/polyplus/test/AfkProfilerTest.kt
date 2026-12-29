package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.features.AfkProfiler

class AfkProfilerTest {
    @Test
    fun `scrub masks home without changing length`() {
        val input = "-Dx=C:\\Users\\alice\\a C:/Users/alice/b /net/x".toByteArray()
        val out = String(AfkProfiler.scrub(input.copyOf(), "C:\\Users\\alice", "")!!)
        assertEquals("-Dx=~~~~~~~~~~~~~~\\a ~~~~~~~~~~~~~~/b /net/x", out)
        assertEquals(input.size, out.length)
    }

    @Test
    fun `scrub masks spark-redacted vm args before home`() {
        val written = "-Xmx4G -Dtoken=s3cr3t -Dlog=/home/<redacted>/x -Dw=C:\\Users\\<redacted>\\y"
        val input = "\u0012\u0040$written\u001a\u0010/home/alice/game".toByteArray()
        val vmArgs = "-Xmx4G -Dtoken=s3cr3t -Dlog=/home/alice/x -Dw=C:\\Users\\alice\\y"
        val out = String(AfkProfiler.scrub(input.copyOf(), "/home/alice", vmArgs)!!)
        assertEquals("\u0012\u0040${"~".repeat(written.length)}\u001a\u0010~~~~~~~~~~~/game", out)
        assertEquals(input.size, out.length)
    }

    @Test
    fun `scrub refuses when vm args are missing`() {
        val input = "-Xmx4G -Dtoken=s3cr3t".toByteArray()
        assertNull(AfkProfiler.scrub(input, "/home/alice", "-Xmx4G -Dtoken=other"))
    }

    @Test
    fun `pose comparison tolerates float jitter but not movement`() {
        val base = doubleArrayOf(100.5, 64.0, -20.25, 90.0, 10.0)
        assertTrue(AfkProfiler.samePose(base, doubleArrayOf(100.5004, 63.9996, -20.2504, 90.05, 9.95)))
        assertFalse(AfkProfiler.samePose(base, doubleArrayOf(100.51, 64.0, -20.25, 90.0, 10.0)))
        assertFalse(AfkProfiler.samePose(base, doubleArrayOf(100.5, 64.002, -20.25, 90.0, 10.0)))
        assertFalse(AfkProfiler.samePose(base, doubleArrayOf(100.5, 64.0, -20.25, 90.2, 10.0)))
        assertFalse(AfkProfiler.samePose(base, doubleArrayOf(100.5, 64.0, -20.25, 90.0, 10.2)))
    }
}
