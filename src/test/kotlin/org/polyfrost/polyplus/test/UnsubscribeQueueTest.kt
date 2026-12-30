package org.polyfrost.polyplus.test

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.UnsubscribeQueue
import java.time.Duration

class UnsubscribeQueueTest {
    private val sent = Channel<List<String>>(Channel.UNLIMITED)

    @Test
    fun `removals close together go out as one packet`() = runBlocking {
        val queue = UnsubscribeQueue(Duration.ofMillis(100)) { sent.trySend(it) }
        synchronized(queue) {
            for (player in listOf("a", "b", "a", "c")) queue.add(listOf(player))
        }
        assertEquals(listOf("a", "b", "c"), withTimeout(5_000) { sent.receive() })

        queue.add(listOf("d"))
        assertEquals(listOf("d"), withTimeout(5_000) { sent.receive() })
        assertTrue(sent.tryReceive().isFailure)
    }

    @Test
    fun `a flush sends queued removals right away and only once`() {
        val queue = UnsubscribeQueue(Duration.ofHours(1)) { sent.trySend(it) }
        queue.add(listOf("a"))
        assertTrue(sent.tryReceive().isFailure)

        queue.flush()
        queue.flush()
        assertEquals(listOf("a"), sent.tryReceive().getOrNull())
        assertTrue(sent.tryReceive().isFailure)
    }
}
