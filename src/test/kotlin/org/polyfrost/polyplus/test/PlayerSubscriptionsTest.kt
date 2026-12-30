package org.polyfrost.polyplus.test

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.CosmeticSync
import org.polyfrost.polyplus.client.network.websocket.ServerboundPacket
import java.util.UUID

class PlayerSubscriptionsTest {
    private val sent = Channel<ServerboundPacket>(Channel.UNLIMITED)
    private val sender = CosmeticSync.subscriptionSender

    @BeforeEach
    fun capture() {
        CosmeticSync.subscriptionSender = { packet ->
            sent.trySend(packet).getOrThrow()
            Result.success(Unit)
        }
    }

    @AfterEach
    fun restore() {
        CosmeticSync.subscriptionSender = sender
    }

    @Test
    fun `players removed one by one go out as one packet`() = runBlocking {
        val players = subscribed(40)
        for (player in players) CosmeticSync.unsubscribePlayers(listOf(player))

        assertEquals(players.toSet(), unsubscribed(withTimeout(5_000) { sent.receive() }).toSet())
        assertNothingMore()
    }

    @Test
    fun `a player added again right after leaving ends up subscribed`() = runBlocking {
        val (player, other) = subscribed(2)
        CosmeticSync.unsubscribePlayers(listOf(player))
        CosmeticSync.unsubscribePlayers(listOf(other))
        CosmeticSync.subscribePlayers(listOf(player))

        assertEquals(setOf(player, other), unsubscribed(next()).toSet())
        assertEquals(listOf(player), subscribed(next()))
        assertNothingMore()
    }

    @Test
    fun `a removed friend is watched again`() = runBlocking {
        val (friend) = subscribed(1)
        CosmeticSync.watchFriends(listOf(friend))
        CosmeticSync.unsubscribePlayers(listOf(friend))

        assertEquals(listOf(friend), unsubscribed(next()))
        assertEquals(listOf(friend), subscribed(next()))
        assertNothingMore()

        CosmeticSync.watchFriends(emptyList())
        assertEquals(listOf(friend), unsubscribed(withTimeout(5_000) { sent.receive() }))
    }

    private fun subscribed(count: Int): List<String> {
        val players = List(count) { UUID.randomUUID().toString() }
        CosmeticSync.subscribePlayers(players)
        assertEquals(players, subscribed(next()))
        return players
    }

    private fun next(): ServerboundPacket = sent.tryReceive().getOrThrow()

    private fun subscribed(packet: ServerboundPacket) = (packet as ServerboundPacket.SubscribePlayers).players

    private fun unsubscribed(packet: ServerboundPacket) = (packet as ServerboundPacket.UnsubscribePlayers).players

    private suspend fun assertNothingMore() {
        delay(500)
        assertTrue(sent.tryReceive().isFailure)
    }
}
