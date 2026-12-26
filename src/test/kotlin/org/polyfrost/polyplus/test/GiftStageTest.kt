package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.GiftPiece
import org.polyfrost.polyplus.client.lobby.GiftPoint
import org.polyfrost.polyplus.client.lobby.GiftShape
import org.polyfrost.polyplus.client.lobby.GiftStage
import org.polyfrost.polyplus.client.lobby.LobbyGlass

class GiftStageTest {
    private val dock = LobbyGlass.Panel(0.1f, 0.9f, 0.05f, 0.04f, 0.01f)
    private val play = LobbyGlass.Panel(0.8f, 0.7f, 0.15f, 0.2f, 0.01f)

    @Test
    fun `panels registered in another order keep the same signature`() {
        assertEquals(GiftStage.signature(listOf(dock, play)), GiftStage.signature(listOf(play, dock)))
    }

    @Test
    fun `a moved, added or removed panel changes the signature`() {
        val before = GiftStage.signature(listOf(dock, play))
        assertNotEquals(before, GiftStage.signature(listOf(dock, play.copy(centerY = 0.6f))))
        assertNotEquals(before, GiftStage.signature(listOf(dock)))
        assertNotEquals(before, GiftStage.signature(listOf(dock, play, play.copy(centerX = 0.2f))))
    }

    @Test
    fun `only a board or a first tree is worth moving placed gifts for`() {
        val pile = GiftPiece(null, emptyList(), 0.4, 0.9)
        val tree = GiftPiece(GiftShape(0.4, 0.4, 0.9, GiftPoint(0.0, 0.7, 0.0), GiftPoint(0.0, 0.9, 0.0)), emptyList(), 0.4, 0.9)
        assertFalse(GiftStage.improves(pile, pile, board = false))
        assertFalse(GiftStage.improves(tree, tree, board = false))
        assertFalse(GiftStage.improves(tree, pile, board = false))
        assertTrue(GiftStage.improves(pile, tree, board = false))
        assertTrue(GiftStage.improves(tree, tree, board = true))
    }
}
