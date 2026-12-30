package org.polyfrost.polyplus.client.utils

import org.polyfrost.polyplus.client.PolyPlusClient
import java.time.Duration
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock
import kotlinx.coroutines.launch

class Batcher(
    val delay: Duration,
    private val lock: ReentrantLock = ReentrantLock(),
    val onBatch: (Set<String>) -> Unit,
) {
    private val pending = HashSet<String>()
    private var scheduled = false

    fun add(item: String) = addAll(listOf(item))

    fun addAll(items: Collection<String>) {
        lock.withLock {
            pending.addAll(items)
            if (scheduled || pending.isEmpty()) return
            scheduled = true
        }

        PolyPlusClient.SCOPE.launch {
            kotlinx.coroutines.delay(delay.toMillis())
            lock.withLock {
                // reset before onBatch, not after, so a failing onBatch can't stall every later flush
                scheduled = false
                flush()
            }
        }
    }

    fun flush() = lock.withLock {
        if (pending.isEmpty()) return@withLock
        val batch = pending.toSet()
        pending.clear()
        onBatch(batch)
    }
}
