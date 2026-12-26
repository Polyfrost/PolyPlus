package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.launcher.LauncherAccountStore.CredentialsStore
import org.polyfrost.polyplus.client.launcher.LauncherAccountStore.StoredAccount

class AccountRefreshTest {
    private val kept = StoredAccount("kept", "Kept", accessToken = "old")
    private val other = StoredAccount("other", "Other")
    private val refreshed = kept.copy(accessToken = "new")

    @Test
    fun `an account removed during its refresh stays removed`() {
        assertNull(CredentialsStore(mapOf("other" to other), "other").withRefreshed("kept", refreshed))
    }

    @Test
    fun `a refresh only replaces its own account`() {
        val store = CredentialsStore(mapOf("kept" to kept, "other" to other), "other")

        assertEquals(CredentialsStore(mapOf("kept" to refreshed, "other" to other), "other"), store.withRefreshed("kept", refreshed))
    }
}
