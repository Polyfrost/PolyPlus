package org.polyfrost.polyplus.client.party

import gg.sona.eos.EosPlatform
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import org.lwjgl.system.MemoryUtil
import org.lwjgl.system.jemalloc.MallocMessageCallback

class LwjglRenderTap private constructor(private val sink: EosRenderTap.Sink, private val audio: Long) : EosRenderTap {
    @Volatile
    private var notification = 0L

    @Volatile
    private var removed = false

    @Volatile
    private var failed = false
    private val callback = MallocMessageCallback.create { data, _ -> onRender(data) }
    private var samples = ShortArray(0)

    private fun open(localUser: Long, room: String) {
        try {
            notification = EosRenderNative.register(audio, localUser, room, callback.address())
            check(notification != 0L) { "EOS refused the render notification" }
        } catch (error: Throwable) {
            removed = true
            callback.free()
            throw error
        }
    }

    override fun remove() {
        if (removed) return
        removed = true
        try {
            EosRenderNative.unregister(audio, notification)
        } finally {
            CompletableFuture.delayedExecutor(FREE_DELAY_SECONDS, TimeUnit.SECONDS).execute(callback::free)
        }
    }

    private fun onRender(data: Long) {
        try {
            if (removed || failed || data == 0L) return
            val buffer = MemoryUtil.memGetAddress(data + EosRenderNative.BUFFER_OFFSET)
            if (buffer == 0L) return
            val frames = MemoryUtil.memGetAddress(buffer + EosRenderNative.FRAMES_OFFSET)
            val count = MemoryUtil.memGetInt(buffer + EosRenderNative.COUNT_OFFSET)
            val rate = MemoryUtil.memGetInt(buffer + EosRenderNative.RATE_OFFSET)
            val channels = MemoryUtil.memGetInt(buffer + EosRenderNative.CHANNELS_OFFSET)
            if (!EosRenderNative.valid(frames, count, channels)) {
                sink.accept(ShortArray(0), count, channels, rate)
                return
            }
            val total = count * channels
            if (samples.size < total) samples = ShortArray(total)
            MemoryUtil.memShortBuffer(frames, total).get(samples, 0, total)
            sink.accept(samples, count, channels, rate)
        } catch (_: Throwable) {
            failed = true
            val _ = runCatching { sink.accept(ShortArray(0), 0, 0, 0) }
        }
    }

    companion object {
        private const val FREE_DELAY_SECONDS = 5L

        // EosRenderTap calls this reflectively
        @JvmStatic
        fun register(platform: EosPlatform, localUser: Long, room: String, sink: EosRenderTap.Sink): EosRenderTap =
            LwjglRenderTap(sink, EosRenderNative.audioInterface(platform)).also { it.open(localUser, room) }
    }
}
