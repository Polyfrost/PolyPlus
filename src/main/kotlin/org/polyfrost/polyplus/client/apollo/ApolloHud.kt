package org.polyfrost.polyplus.client.apollo

import kotlinx.serialization.json.JsonPrimitive
import org.apache.commons.lang3.time.DurationFormatUtils
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloHudPosition
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.Cooldown
import org.polyfrost.polyplus.server.apollo.ModuleOptions
import org.polyfrost.polyplus.server.apollo.Stopwatch
import org.polyfrost.polyplus.server.apollo.Title
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * State for the Apollo HUD modules: cooldowns, stopwatches and timers. Titles go straight to the vanilla title display
 * through [ApolloTitles]. Time is read from [clock] so tests can drive it.
 */
object ApolloHud {
    private const val MAX_ITEMS = 64
    private const val MS_PER_TICK = 50
    private const val LEGACY_STOPWATCH = "STOPWATCH_APOLLO"
    // Lunar Client drops a cooldown whose resource location does not parse as an identifier
    private val LOCATION = Regex("([a-z0-9_.-]+:)?[a-z0-9_./-]*")

    @JvmStatic
    var clock: () -> Long = System::currentTimeMillis

    class ShownCooldown(val name: String, val icon: ApolloIcon?, val style: Cooldown.Style?, val startMs: Long, val durationMs: Long)

    /** The opaque bar colour with [left] (1 to 0) of the cooldown to go: the start colour fading to the end colour. */
    fun barColor(style: Cooldown.Style?, left: Float): Int {
        val start = style?.circleStart ?: -1
        val end = style?.circleEnd ?: start
        val rgb = listOf(16, 8, 0).fold(0) { color, shift ->
            val to = end ushr shift and 0xFF
            color or ((to + ((start ushr shift and 0xFF) - to) * left).toInt() shl shift)
        }
        return rgb or 0xFF000000.toInt()
    }

    /** A stopwatch counts up from zero; a timer counts down from its duration. Both start stopped. */
    class Clock(
        val id: String,
        val name: String,
        val timer: Boolean,
        val durationMs: Long,
        val loop: Boolean,
        val resetOnStart: Boolean,
        val hideWhenStopped: Boolean,
        val notifyAtEnd: Boolean,
        val titleJson: String?,
        val format: String?,
        val textArgb: Int?,
        val position: ApolloHudPosition?,
    ) {
        var running = false
        var startedAt = 0L
        var accumulated = 0L

        fun elapsed(now: Long) = accumulated + if (running) now - startedAt else 0L

        /** What the clock shows, in milliseconds: elapsed time, or the time left on a timer. */
        fun shown(now: Long): Long = if (timer) maxOf(0L, durationMs - elapsed(now)) else elapsed(now)
    }

    private val cooldowns = ConcurrentHashMap<String, ShownCooldown>()
    // a stopwatch and a timer may share an id
    private val clocks = ConcurrentHashMap<Pair<Boolean, String>, Clock>()

    /** Called when a timer ends, before it starts over (looping) or stops at its full length. */
    @JvmStatic
    var onTimerEnd: (Clock) -> Unit = {}

    fun initialize() {
        ApolloFeatures.on<Cooldown.Display> {
            val icon = it.icon ?: return@on
            if (icon is ApolloIcon.Resource && !LOCATION.matches(icon.location)) return@on
            // Lunar Client drops a cooldown whose item does not exist, and keeps the one it would have replaced
            if (icon is ApolloIcon.Item && ApolloHudRenderer.item(icon) == null) return@on
            if (cooldowns.size >= MAX_ITEMS && !cooldowns.containsKey(it.name)) return@on
            cooldowns[it.name] = ShownCooldown(it.name, it.icon, it.style, clock(), it.durationMs.coerceAtLeast(0))
        }
        ApolloFeatures.on<Cooldown.Remove> { cooldowns.remove(it.name) }
        ApolloFeatures.on<Cooldown.Reset> { cooldowns.clear() }

        ApolloFeatures.on<Stopwatch.AddStopwatch> {
            put(Clock(it.id, it.name, false, 0, false, it.resetOnStart, it.hideWhenStopped, false, null, it.displayFormat, it.textArgb, it.position))
        }
        ApolloFeatures.on<Stopwatch.AddTimer> {
            put(
                Clock(
                    it.id, it.name, true, timerMs(it.durationMs), it.loop, false, it.hideWhenStopped,
                    it.inGameNotification, it.titleJson, it.displayFormat, it.textArgb, it.position,
                ),
            )
        }
        ApolloFeatures.on<Stopwatch.Control> { control(it) }
        ApolloFeatures.on<Stopwatch.ResetAll> { message -> clocks.values.removeIf { it.timer == (message.target == Stopwatch.Target.TIMER) } }

        ApolloFeatures.on<Title.Display> { ApolloTitles.show(it) }
        ApolloFeatures.on<Title.Reset> { ApolloTitles.clear() }
        ApolloFeatures.on<ModuleOptions> {
            if (it.module == "title") {
                ApolloTitles.clearOnServerSwitch = (it.properties["clear-title-on-server-switch"] as? JsonPrimitive)?.content == "true"
            }
        }
        ApolloFeatures.onReset {
            cooldowns.clear()
            clocks.clear()
            if (ApolloTitles.clearOnServerSwitch) ApolloTitles.clear()
            ApolloTitles.clearOnServerSwitch = false
        }
    }

    private fun put(clock: Clock) {
        val key = clock.timer to clock.id
        if (clocks.size >= MAX_ITEMS && !clocks.containsKey(key)) return
        clocks.putIfAbsent(key, clock)
    }

    private fun control(message: Stopwatch.Control) {
        val now = clock()
        val timer = message.target == Stopwatch.Target.TIMER
        // an empty id is the single stopwatch older servers use
        val target = if (message.id.isEmpty() && !timer) legacyStopwatch() else clocks[timer to message.id] ?: return
        when (message.op) {
            Stopwatch.Op.START -> if (!target.running) {
                if (target.resetOnStart) target.accumulated = 0
                target.running = true
                target.startedAt = now
            }
            Stopwatch.Op.STOP -> if (target.running) {
                target.accumulated = target.elapsed(now)
                target.running = false
            }
            Stopwatch.Op.RESET -> {
                target.accumulated = 0
                target.running = false
            }
            Stopwatch.Op.REMOVE -> clocks.remove(timer to target.id)
        }
    }

    private fun legacyStopwatch(): Clock = clocks.getOrPut(false to LEGACY_STOPWATCH) {
        Clock(LEGACY_STOPWATCH, "Server Stopwatch", false, 0, false, true, false, false, null, null, null, null)
    }

    /** A timer's length as Lunar Client keeps it: whole seconds, at most 23:59:59 and at least one second. */
    fun timerMs(ms: Long): Long {
        val s = ms.coerceAtLeast(0) / 1000
        return maxOf(minOf(s / 3600, 23) * 3600 + minOf(s % 3600 / 60, 59) * 60 + s % 60, 1) * 1000
    }

    /** Advances timers: an ended timer goes back to its full length, stopped, and starts over when looping. */
    fun tick() {
        ApolloTitles.tick()
        val now = clock()
        cooldowns.values.removeIf { now - it.startMs >= it.durationMs }
        for (c in clocks.values) {
            if (!c.timer || !c.running || c.durationMs <= 0 || c.elapsed(now) < c.durationMs) continue
            c.accumulated = 0
            c.running = c.loop
            c.startedAt = now
            onTimerEnd(c)
        }
    }

    fun cooldowns(): Collection<ShownCooldown> = cooldowns.values

    fun clocks(): Collection<Clock> = clocks.values

    /** Cooldown time left as Lunar Client shows it: 9.5s under a minute, then 1m59s, 2h5m or 1d3h. Or in whole [ticks]. */
    fun cooldownText(ms: Long, ticks: Boolean = false): String {
        if (ticks) return "${(ms + MS_PER_TICK - 1) / MS_PER_TICK}t"
        if (ms < 60_000) return "${Math.round(ms / 1000.0 * 10) / 10.0}s"
        val s = ms / 1000
        val days = s / 86_400
        val hours = s / 3600 % 24
        val minutes = s / 60 % 60
        return when {
            days > 0 -> "${days}d${hours}h"
            hours > 0 -> "${hours}h${minutes}m"
            else -> "${minutes}m${s % 60}s"
        }
    }

    /** Whether any of [names] is in the comma separated [filter]. Case, namespaces, and `_` or `-` for a space don't matter. */
    fun matchesFilter(filter: String, vararg names: String?): Boolean {
        val entries = filter.split(',').map(::filterKey).filter { it.isNotEmpty() }
        return names.any { it != null && filterKey(it) in entries }
    }

    private fun filterKey(name: String): String =
        name.substringAfter(':').replace('_', ' ').replace('-', ' ').trim().lowercase(Locale.ROOT)

    /** Clock text as Lunar Client shows it: h:mm:ss, or the server's DurationFormatUtils pattern. */
    fun format(ms: Long, pattern: String?): String {
        val total = maxOf(0L, ms)
        if (pattern.isNullOrEmpty()) return "%d:%02d:%02d".format(total / 3_600_000 % 24, total / 60_000 % 60, total / 1000 % 60)
        return try {
            DurationFormatUtils.formatDuration(total, pattern)
        } catch (e: Exception) {
            "Format Error"
        }
    }
}
