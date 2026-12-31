package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.stats.PitLines

class PitLinesTest {
    @Test
    fun `own kill lines give the victim`() {
        assertEquals("ASVW", PitLines.killVictim("KILL! on [42] ASVW +22XP +23.10g"))
        assertEquals("9yk", PitLines.killVictim("DOUBLE KILL! on [34] 9yk +17XP +15.40g"))
        assertEquals("Dracolgnis", PitLines.killVictim("TRIPLE KILL! on [50] Dracolgnis +12XP +11.00g"))
        assertEquals("Bob_1", PitLines.killVictim("MULTI KILL! (6) on [120] Bob_1 +5XP"))
    }

    @Test
    fun `other lines are not own kills`() {
        assertNull(PitLines.killVictim("ASSIST! 53% on [43] athari_ +4XP +9.71g"))
        assertNull(PitLines.killVictim("STREAK! of 220 kills by [55] asacat"))
        assertNull(PitLines.killVictim("BOUNTY CLAIMED! [71] Virus82846 killed [104] lowmilesnanyo for 100g"))
        assertNull(PitLines.killVictim("[120] [MVP+] QueenOrange0: KILL! on [42] ASVW"))
        assertNull(PitLines.killVictim("Bob was killed by Me. FINAL KILL!"))
    }

    @Test
    fun `own death lines`() {
        assertTrue(PitLines.isDeath("DEATH! by [98] Starvae VIEW RECAP"))
        assertTrue(PitLines.isDeath("DEATH!"))
        assertFalse(PitLines.isDeath("[120] [MVP+] Bob: DEATH! by me"))
        assertFalse(PitLines.isDeath("STREAK! of 5 kills by [105] lowmilesnanyo"))
    }
}
