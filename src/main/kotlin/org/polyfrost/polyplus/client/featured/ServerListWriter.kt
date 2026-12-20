package org.polyfrost.polyplus.client.featured

//? if > 1.8.9 {
import net.minecraft.nbt.CompoundTag
//?} else {
/*import net.minecraft.nbt.NbtCompound as CompoundTag
*///?}
import org.apache.logging.log4j.LogManager
import java.util.concurrent.CompletableFuture
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicReference

/**
 * Writes servers.dat on a background thread so saving the server list never blocks the render thread.
 * Writes run in submission order; [pending] is the newest tag that is not on disk yet.
 */
object ServerListWriter {
    private val logger = LogManager.getLogger("PolyPlus/ServerListWriter")
    private val executor = Executors.newSingleThreadExecutor { Thread(it, "PolyPlus server list writer").apply { isDaemon = true } }
    private val queued = AtomicReference<CompoundTag?>()

    @Volatile
    private var last: Future<*> = CompletableFuture.completedFuture(null)

    init {
        Runtime.getRuntime().addShutdownHook(Thread(::flush, "PolyPlus server list flush"))
    }

    @JvmStatic
    @Synchronized
    fun submit(tag: CompoundTag, write: ThrowingRunnable) {
        queued.set(tag)
        last = executor.submit {
            try {
                write.run()
            } catch (e: Exception) {
                logger.error("Couldn't save server list", e)
            } finally {
                queued.compareAndSet(tag, null)
            }
        }
    }

    @JvmStatic
    fun pending(): CompoundTag? = queued.get()

    private fun flush() {
        runCatching { last.get() }.onFailure { logger.warn("Waiting for the server list write failed", it) }
    }

    fun interface ThrowingRunnable {
        @Throws(Exception::class)
        fun run()
    }
}
