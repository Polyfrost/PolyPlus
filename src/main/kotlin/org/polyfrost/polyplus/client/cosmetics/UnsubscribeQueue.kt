package org.polyfrost.polyplus.client.cosmetics

import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.polyfrost.polyplus.client.PolyPlusClient
import java.time.Duration

/**
 * Merges unsubscribes into one packet per [interval], since a server that churns its tab list would otherwise use up the
 * backend's packet limit. Hold this object's lock to keep a subscription change and its place in the queue in step.
 */
internal class UnsubscribeQueue(private val interval: Duration, private val send: (List<String>) -> Unit) {
    private val pending = LinkedHashSet<String>()
    private var scheduled = false

    @Synchronized
    fun add(players: Collection<String>) {
        pending.addAll(players)
        if (scheduled || pending.isEmpty()) return
        scheduled = true
        PolyPlusClient.SCOPE.launch {
            delay(interval.toMillis())
            flushScheduled()
        }
    }

    @Synchronized
    fun flush() {
        if (pending.isEmpty()) return
        val players = pending.toList()
        pending.clear()
        send(players)
    }

    @Synchronized
    private fun flushScheduled() {
        scheduled = false
        flush()
    }
}
