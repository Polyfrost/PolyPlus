package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.launcher.LauncherAccountStore
import java.time.Duration
import java.time.Instant

class AccountExpiryTest {
    @Test
    fun `an unreadable expiry counts as unknown, not expired`() {
        assertFalse(LauncherAccountStore.isExpired(""))
        assertFalse(LauncherAccountStore.isExpired("2026-09-11T12:00:00"))
        assertFalse(LauncherAccountStore.isExpired("1757606400"))
    }

    @Test
    fun `an offset expiry is still readable`() {
        assertFalse(LauncherAccountStore.isExpired(Instant.now().plus(Duration.ofHours(1)).toString().replace("Z", "+00:00")))
    }

    @Test
    fun `a real expiry still decides`() {
        assertTrue(LauncherAccountStore.isExpired(Instant.now().minus(Duration.ofMinutes(1)).toString()))
        assertTrue(LauncherAccountStore.isExpired(Instant.now().plusSeconds(30).toString()))
        assertFalse(LauncherAccountStore.isExpired(Instant.now().plus(Duration.ofHours(1)).toString()))
    }

    @Test
    fun `a signed-out or tokenless microsoft account needs a refresh even with a future expiry`() {
        val later = Instant.now().plus(Duration.ofHours(1)).toString()
        fun account(token: String = "t", signedOut: Boolean = false, kind: String = "microsoft", expires: String = later) =
            LauncherAccountStore.StoredAccount("id", "name", token, "r", expires, kind, signedOut)
        assertFalse(LauncherAccountStore.needsRefresh(account()))
        assertTrue(LauncherAccountStore.needsRefresh(account(signedOut = true)))
        assertTrue(LauncherAccountStore.needsRefresh(account(token = "")))
        assertTrue(LauncherAccountStore.needsRefresh(account(expires = Instant.now().minus(Duration.ofMinutes(1)).toString())))
        assertFalse(LauncherAccountStore.needsRefresh(account(token = "", kind = "offline")))
    }
}
