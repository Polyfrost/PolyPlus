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
        assertFalse(PolyPlusBadge.namesPlayer("Karimle100papi3rs", "Karimle100papi3r"))
        assertFalse(PolyPlusBadge.namesPlayer("\u00a76Top Kills", "wyd9"))
    }

    @Test
    fun `a rank in brackets is not the player`() {
        assertFalse(PolyPlusBadge.namesPlayer("[Member] wyd9", "Member"))
        assertFalse(PolyPlusBadge.namesPlayer("wyd9 [Member]", "Member"))
        assertTrue(PolyPlusBadge.namesPlayer("[wyd9]", "wyd9"))
        assertTrue(PolyPlusBadge.namesPlayer("[wyd9] 100", "wyd9"))
    }

    @Test
    fun `something owned by the player is not their nametag`() {
        assertFalse(PolyPlusBadge.namesPlayer("\u00a7fwyd9's Wolf", "wyd9"))
        assertFalse(PolyPlusBadge.namesPlayer("wyd9\u2019s Island", "wyd9"))
        assertFalse(PolyPlusBadge.namesPlayer("James' Wolf", "James"))
        assertTrue(PolyPlusBadge.namesPlayer("'wyd9'", "wyd9"))
        assertTrue(PolyPlusBadge.namesPlayer("'wyd9' AFK", "wyd9"))
    }

    @Test
    fun `a leaderboard line is not a nametag`() {
        assertFalse(PolyPlusBadge.namesPlayer("\u00a7e1. \u00a7fwyd9", "wyd9"))
        assertFalse(PolyPlusBadge.namesPlayer("\u00a76#3 \u00a77[VIP] wyd9", "wyd9"))
        assertFalse(PolyPlusBadge.namesPlayer("wyd9 \u00a77- \u00a7e120 wins", "wyd9"))
        assertFalse(PolyPlusBadge.namesPlayer("wyd9: 120", "wyd9"))
        assertFalse(PolyPlusBadge.namesPlayer("1) wyd9", "wyd9"))
        assertTrue(PolyPlusBadge.namesPlayer("\u00a77[12\u272b] wyd9", "wyd9"))
        assertTrue(PolyPlusBadge.namesPlayer("(12) wyd9", "wyd9"))
    }

    @Test
    fun `a stand riding the player may show a number next to the name`() {
        assertTrue(PolyPlusBadge.namesPlayer("wyd9: 20", "wyd9", riding = true))
        assertTrue(PolyPlusBadge.namesPlayer("#3 wyd9", "wyd9", riding = true))
        assertFalse(PolyPlusBadge.namesPlayer("wyd9's Wolf", "wyd9", riding = true))
    }
}
