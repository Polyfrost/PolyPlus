package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.AccountsPage

class AccountsPageTest {
    @Test
    fun `an outside click closes the list pages`() {
        for (page in listOf(AccountsPage.Home, AccountsPage.OnlineServices)) {
            assertTrue(page.closesOnOutsideClick(idle = true, offlineName = ""))
            assertTrue(page.closesOnOutsideClick(idle = false, offlineName = ""))
        }
    }

    @Test
    fun `an outside click keeps a running sign-in`() {
        assertFalse(AccountsPage.AddMicrosoft.closesOnOutsideClick(idle = false, offlineName = ""))
        assertTrue(AccountsPage.AddMicrosoft.closesOnOutsideClick(idle = true, offlineName = ""))
    }

    @Test
    fun `an outside click keeps a typed offline name`() {
        assertFalse(AccountsPage.AddOffline.closesOnOutsideClick(idle = true, offlineName = "Play"))
        assertFalse(AccountsPage.AddOffline.closesOnOutsideClick(idle = false, offlineName = ""))
        assertTrue(AccountsPage.AddOffline.closesOnOutsideClick(idle = true, offlineName = " "))
    }
}
