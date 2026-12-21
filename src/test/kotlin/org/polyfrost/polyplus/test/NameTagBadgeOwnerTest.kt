package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.PolyPlusBadge

class NameTagBadgeOwnerTest {
    @Test
    fun `a team formatted armor stand name belongs to the player`() {
        assertTrue(PolyPlusBadge.namesPlayer("\u00a7c\uE123 \u00a78[\u00a77Member\u00a78] \u00a7fwyd9", "wyd9"))
        assertTrue(PolyPlusBadge.namesPlayer("\u00a77[Member] \u00a7fKarimle100papi3r \u00a7c\u2764 20", "karimle100papi3r"))
    }

    @Test
    fun `a name inside a longer name is not a match`() {
        assertFalse(PolyPlusBadge.namesPlayer("\u00a77[Member] \u00a7fKarimle100papi3r", "Karim"))
        assertFalse(PolyPlusBadge.namesPlayer("\u00a76Top Kills", "wyd9"))
    }
}
