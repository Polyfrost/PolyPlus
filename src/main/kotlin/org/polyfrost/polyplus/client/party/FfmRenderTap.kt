package org.polyfrost.polyplus.client.party

import gg.sona.eos.EosPlatform
import java.lang.foreign.Arena
import java.lang.foreign.FunctionDescriptor
import java.lang.foreign.Linker
import java.lang.foreign.MemorySegment
import java.lang.foreign.ValueLayout
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit

class FfmRenderTap private constructor(private val sink: EosRenderTap.Sink, private val audio: Long) : EosRenderTap {
    @Volatile
    private var notification = 0L

    @Volatile
    private var removed = false

    @Volatile
    private var failed = false
    private val arena = Arena.ofShared()
    private var samples = ShortArray(0)

    private fun open(localUser: Long, room: String) {
        // the lookup has to happen in this class, because onRender is private
        val target = MethodHandles.lookup()
            .findVirtual(FfmRenderTap::class.java, "onRender", MethodType.methodType(Void.TYPE, MemorySegment::class.java))
            .bindTo(this)
        try {
            val callback = Linker.nativeLinker().upcallStub(target, FunctionDescriptor.ofVoid(ValueLayout.ADDRESS), arena)
            notification = EosRenderNative.register(audio, localUser, room, callback.address())
            check(notification != 0L) { "EOS refused the render notification" }
        } catch (error: Throwable) {
            removed = true
            arena.close()
            throw error
        }
    }

    override fun remove() {
        if (removed) return
        removed = true
        try {
            EosRenderNative.unregister(audio, notification)
        } finally {
            CompletableFuture.delayedExecutor(FREE_DELAY_SECONDS, TimeUnit.SECONDS).execute(arena::close)
        }
    }

    // open finds this method reflectively
    @Suppress("UnusedPrivateFunction", "unused")
    private fun onRender(data: MemorySegment) {
        try {
            if (removed || failed || data.address() == 0L) return
            val info = data.reinterpret(EosRenderNative.INFO_SIZE)
            val pointer = info.get(ValueLayout.ADDRESS, EosRenderNative.BUFFER_OFFSET)
            if (pointer.address() == 0L) return
            val buffer = pointer.reinterpret(EosRenderNative.BUFFER_SIZE)
            val frames = buffer.get(ValueLayout.ADDRESS, EosRenderNative.FRAMES_OFFSET)
            val count = buffer.get(ValueLayout.JAVA_INT, EosRenderNative.COUNT_OFFSET)
            val rate = buffer.get(ValueLayout.JAVA_INT, EosRenderNative.RATE_OFFSET)
            val channels = buffer.get(ValueLayout.JAVA_INT, EosRenderNative.CHANNELS_OFFSET)
            if (!EosRenderNative.valid(frames.address(), count, channels)) {
                sink.accept(ShortArray(0), count, channels, rate)
                return
            }
            val total = count * channels
            if (samples.size < total) samples = ShortArray(total)
            MemorySegment.copy(frames.reinterpret(total * 2L), ValueLayout.JAVA_SHORT, 0L, samples, 0, total)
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
            FfmRenderTap(sink, EosRenderNative.audioInterface(platform)).also { it.open(localUser, room) }
    }
}
