package org.polyfrost.polyplus.client.featured

import org.apache.logging.log4j.LogManager
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.Future

/**
 * Writes servers.dat on a background thread so saving the server list never blocks the render thread.
 * Writes run in submission order; [flush] waits for every queued write.
 */
object ServerListWriter {
    private val logger = LogManager.getLogger("PolyPlus/ServerListWriter")
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "PolyPlus server list writer").apply { isDaemon = true } }

    @Volatile
    private var last: Future<*> = CompletableFuture.completedFuture(null)

    init {
        Runtime.getRuntime().addShutdownHook(Thread(::flush, "PolyPlus server list flush"))
    }

    @JvmStatic
    @Synchronized
    fun submit(write: ThrowingRunnable) {
        last = executor.submit {
            try {
                write.run()
            } catch (e: Exception) {
                logger.error("Couldn't save server list", e)
            }
        }
    }

    @JvmStatic
    fun flush() {
        runCatching { last.get() }.onFailure { logger.warn("Waiting for the server list write failed", it) }
    }

    fun interface ThrowingRunnable {
        @Throws(Exception::class)
        fun run()
    }
}
