package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.REFERRAL_CODE
import org.polyfrost.polyplus.client.gui.canRedeem
import org.polyfrost.polyplus.client.network.http.responses.ReferralInfo
import java.time.OffsetDateTime

class ReferralCodeTest {
    private val later = OffsetDateTime.now().plusDays(1).toString()

    @Test
    fun `a code can be used only inside the window and only once`() {
        assertTrue(ReferralInfo("AAAAAAAA", redeemableUntil = later).canRedeem())
        assertFalse(ReferralInfo("AAAAAAAA", redeemableUntil = OffsetDateTime.now().minusDays(1).toString()).canRedeem())
        assertFalse(ReferralInfo("AAAAAAAA", referredBy = "someone", redeemableUntil = later).canRedeem())
        assertFalse(ReferralInfo("AAAAAAAA").canRedeem())
    }

    @Test
    fun `gift codes with other shapes are not referral codes`() {
        assertTrue(REFERRAL_CODE.matches("DVQ7ER2S"))
        assertFalse(REFERRAL_CODE.matches("XMAS-2026"))
        assertFalse(REFERRAL_CODE.matches("DVQ7ER2"))
    }
}
