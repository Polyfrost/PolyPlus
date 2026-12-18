package org.polyfrost.polyplus.client.features

import com.sun.management.GarbageCollectionNotificationInfo
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.metadata.ModOrigin
import java.lang.management.ManagementFactory
import java.nio.file.Path
import java.nio.file.Paths
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.locks.LockSupport
import javax.management.NotificationEmitter
import javax.management.openmbean.CompositeData

/**
 * Finds what the render thread is doing during slow frames. The render thread only publishes its
 * frame start; a watchdog thread sleeps until that frame would count as slow and samples the
 * render thread's stack only while it stays stuck, so normal frames pay one volatile write.
 */
object LagSpikes {
    const val THRESHOLD_NANOS = 50_000_000L
    private const val SAMPLE_NANOS = 20_000_000L
    private const val IDLE_NANOS = 250_000_000L
    // Bounds the stack sampling cost of a whole report window on a machine that is always slow
    private const val MAX_SAMPLES = 600
    // 26.2+ skips the frame callback while the surface is unacquired (minimized), so one frame can look stuck for minutes
    private const val MAX_FRAME_SAMPLES = 50
    // Longer gaps are a minimized window or a suspended machine, not a freeze anyone sat through
    private const val MAX_SPIKE_NANOS = 30_000_000_000L
    private const val MAX_CAUSES = 32
    private const val REPORTED_CAUSES = 5
    private const val STACK_DEPTH = 24
    private const val GC_PAUSE_MILLIS = 20L

    @Volatile
    private var frameStart = 0L

    @Volatile
    private var renderThread: Thread? = null

    private var watchdog: Thread? = null

    private val lock = Any()
    private var slowFrames = 0
    private var slowNanos = 0L
    private var worstNanos = 0L
    private var lastSlowAt = 0L
    private var samples = 0
    private var gcPauses = 0
    private var gcPauseMillis = 0L
    private val causes = HashMap<String, Cause>()

    private class Cause(val mod: String, val stack: List<String>) {
        var samples = 0
    }

    fun initialize() {
        for (bean in ManagementFactory.getGarbageCollectorMXBeans()) {
            // ZGC and Shenandoah also expose a "Cycles" bean that times concurrent work, not pauses
            if (bean !is NotificationEmitter || "Cycles" in bean.name) continue
            bean.addNotificationListener({ notification, _ ->
                if (notification.type != GarbageCollectionNotificationInfo.GARBAGE_COLLECTION_NOTIFICATION || frameStart == 0L) return@addNotificationListener
                val millis = runCatching { GarbageCollectionNotificationInfo.from(notification.userData as CompositeData).gcInfo.duration }.getOrDefault(0L)
                if (millis < GC_PAUSE_MILLIS) return@addNotificationListener
                synchronized(lock) {
                    gcPauses++
                    gcPauseMillis += millis
                }
            }, null, null)
        }
    }

    /** Called by the render thread at the end of each sampled frame. */
    fun frameEnded(now: Long, delta: Long) {
        if (watchdog == null) start()
        frameStart = now
        // delta 0 marks the first frame after a pause; the watchdog may be in a long idle park
        if (delta == 0L) {
            LockSupport.unpark(watchdog)
            return
        }
        if (delta < THRESHOLD_NANOS || delta >= MAX_SPIKE_NANOS) return
        synchronized(lock) {
            slowFrames++
            slowNanos += delta
            if (delta > worstNanos) worstNanos = delta
            lastSlowAt = now
        }
    }

    fun pause() {
        frameStart = 0L
    }

    private fun start() {
        renderThread = Thread.currentThread()
        watchdog = Thread(::watch, "PolyPlus Lag Watchdog").apply {
            isDaemon = true
            priority = Thread.MIN_PRIORITY
            start()
        }
    }

    private fun watch() {
        var sampledFrame = 0L
        var frameSamples = 0
        while (true) {
            val start = frameStart
            if (start == 0L) {
                LockSupport.parkNanos(IDLE_NANOS)
                continue
            }
            val wait = start + THRESHOLD_NANOS - System.nanoTime()
            if (wait > 0L) {
                LockSupport.parkNanos(wait)
                continue
            }
            if (frameStart != start) continue
            if (start != sampledFrame) {
                sampledFrame = start
                frameSamples = 0
            }
            val sampled = frameSamples < MAX_FRAME_SAMPLES && sample()
            if (sampled) frameSamples++
            LockSupport.parkNanos(if (sampled) SAMPLE_NANOS else IDLE_NANOS)
        }
    }

    private fun sample(): Boolean {
        val thread = renderThread ?: return false
        if (synchronized(lock) { samples >= MAX_SAMPLES }) return false
        val stack = thread.stackTrace
        if (stack.isEmpty()) return true
        val culprit = culprit(stack, ::modOf)
        val key = culprit?.let { "${it.second}|${frameName(it.first)}" } ?: "unknown|${frameName(stack[0])}"
        synchronized(lock) {
            samples++
            val cause = causes[key] ?: if (causes.size < MAX_CAUSES) {
                Cause(culprit?.second ?: "unknown", stack.take(STACK_DEPTH).map(::frameName)).also { causes[key] = it }
            } else return true
            cause.samples++
        }
        return true
    }

    @Serializable
    class Report(
        @SerialName("threshold_ms") val thresholdMs: Int,
        @SerialName("slow_frames") val slowFrames: Int,
        @SerialName("slow_ms") val slowMs: Long,
        @SerialName("worst_ms") val worstMs: Long,
        @SerialName("gc_pauses") val gcPauses: Int,
        @SerialName("gc_pause_ms") val gcPauseMs: Long,
        val samples: Int,
        val causes: List<ReportedCause>,
    )

    @Serializable
    class ReportedCause(val mod: String, val samples: Int, val stack: List<String>)

    /** Render thread only. Returns null when the window had no slow frames. */
    fun drain(): Report? {
        val report = snapshot()
        clear()
        return report
    }

    fun clear() {
        synchronized(lock) {
            slowFrames = 0
            slowNanos = 0L
            worstNanos = 0L
            samples = 0
            gcPauses = 0
            gcPauseMillis = 0L
            causes.clear()
        }
    }

    private fun snapshot(): Report? = synchronized(lock) {
        if (slowFrames == 0) null else Report(
            thresholdMs = (THRESHOLD_NANOS / 1_000_000L).toInt(),
            slowFrames = slowFrames,
            slowMs = slowNanos / 1_000_000L,
            worstMs = worstNanos / 1_000_000L,
            gcPauses = gcPauses,
            gcPauseMs = gcPauseMillis,
            samples = samples,
            causes = causes.values.sortedByDescending { it.samples }.take(REPORTED_CAUSES)
                .map { ReportedCause(it.mod, it.samples, it.stack) },
        )
    }

    /** For crash reports, so a crash after a lag spike does not lose the unsent window. Any thread. */
    fun crashSummary(): String? {
        val since = synchronized(lock) { lastSlowAt }.takeIf { it != 0L } ?: return null
        val report = runCatching { snapshot() }.getOrNull() ?: return null
        return buildString {
            append("last slow frame ${(System.nanoTime() - since) / 1_000_000_000L}s ago; ")
            append("${report.slowFrames} slow frames, ${report.slowMs} ms, worst ${report.worstMs} ms; ")
            append("${report.gcPauses} gc pauses, ${report.gcPauseMs} ms; ${report.samples} samples\n")
            for (cause in report.causes.take(3)) {
                append("\n${cause.mod} (${cause.samples} samples):\n\tat ")
                append(cause.stack.take(12).joinToString("\n\tat "))
                append('\n')
            }
        }
    }

    private fun frameName(frame: StackTraceElement): String =
        if (frame.lineNumber >= 0) "${frame.className}.${frame.methodName}:${frame.lineNumber}" else "${frame.className}.${frame.methodName}"

    private val platformPackages = listOf("java.", "javax.", "jdk.", "sun.", "com.sun.", "kotlin.", "kotlinx.", "org.lwjgl.")
    // "unknown" covers game libraries (fastutil, joml, netty) and jar-in-jar mods, so the mod calling them wins
    private val vanillaMods = setOf("minecraft", "java", "fabricloader", "unknown")

    /**
     * The first frame from the top that belongs to a mod, with that mod's id. Falls back to the first
     * frame outside the JDK and LWJGL, attributed to [modOf] of it (usually minecraft).
     *
     * A MixinExtras `@WrapMethod`/`@WrapOperation` handler that is only running the wrapped code through
     * its `Operation` is skipped: the stack goes handler -> lambda proxy (shown on Java 8 only) ->
     * `mixinextras$bridge$...` -> wrapped code, and the wrapped code is what is slow.
     */
    @JvmStatic
    fun culprit(stack: Array<StackTraceElement>, modOf: (StackTraceElement) -> String?): Pair<StackTraceElement, String>? {
        var fallback: Pair<StackTraceElement, String>? = null
        var bridged = false
        for (frame in stack) {
            if ("\$\$Lambda" in frame.className) continue
            val forwarding = bridged
            bridged = frame.methodName.startsWith(BRIDGE_PREFIX)
            if (forwarding && mixinMod(frame.methodName) != null) continue
            if (platformPackages.any { frame.className.startsWith(it) }) continue
            val mod = modOf(frame) ?: continue
            if (mod !in vanillaMods) return frame to mod
            if (fallback == null) fallback = frame to mod
        }
        return fallback
    }

    private const val BRIDGE_PREFIX = "mixinextras\$bridge\$"
    private val mixinMethod = Regex("""^[A-Za-z]+\$[a-z0-9]{6}\$([a-z0-9_-]+)\$""")

    /**
     * Mixin merges handlers into the target class and names them `handler$zza000$modid$method`.
     * MixinExtras bridges (`mixinextras$bridge$render$12`) fit the same shape but hold the wrapped code.
     */
    @JvmStatic
    fun mixinMod(methodName: String): String? =
        if (methodName.startsWith(BRIDGE_PREFIX)) null else mixinMethod.find(methodName)?.groupValues?.get(1)

    private val classMods = ConcurrentHashMap<String, String>()

    private val modsByPath: Map<Path, String> by lazy {
        val map = HashMap<Path, String>()
        for (mod in FabricLoader.getInstance().allMods) {
            val origin = runCatching { mod.origin }.getOrNull() ?: continue
            if (origin.kind != ModOrigin.Kind.PATH) continue
            for (path in origin.paths) map[path.toAbsolutePath().normalize()] = mod.metadata.id
        }
        map
    }

    private fun modOf(frame: StackTraceElement): String? {
        mixinMod(frame.methodName)?.let { return it }
        return classMods.getOrPut(frame.className) { lookupMod(frame.className) ?: "unknown" }
    }

    private fun lookupMod(className: String): String? = runCatching {
        // Hidden classes (lambdas) cannot be loaded by name
        val name = className.substringBefore("$$")
        val type = Class.forName(name, false, renderThread?.contextClassLoader ?: LagSpikes::class.java.classLoader)
        val location = type.protectionDomain?.codeSource?.location ?: return@runCatching "java"
        val path = Paths.get(location.toURI()).toAbsolutePath().normalize()
        modsByPath[path] ?: modsByPath.entries.firstOrNull { path.startsWith(it.key) }?.value
    }.getOrNull()
}
