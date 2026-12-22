package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.PolyPlusCrashLogUploader.isUploadable

class CrashReportCutoffTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day

    @Test
    fun `crashes from while reports were off are never uploaded`() {
        val turnedOn = now - day
        assertFalse(isUploadable(turnedOn - 1, now, turnedOn))
        assertTrue(isUploadable(turnedOn, now, turnedOn))
    }

    @Test
    fun `recent crashes upload when reports were never turned off`() {
        assertTrue(isUploadable(now - day, now, 0))
        assertFalse(isUploadable(now - 31 * day, now, 0))
    }
}
