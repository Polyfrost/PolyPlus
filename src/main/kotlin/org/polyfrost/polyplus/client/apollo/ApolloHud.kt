package org.polyfrost.polyplus.client.apollo

import kotlinx.serialization.json.JsonPrimitive
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloHudPosition
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.Cooldown
import org.polyfrost.polyplus.server.apollo.ModuleOptions
import org.polyfrost.polyplus.server.apollo.Stopwatch
import org.polyfrost.polyplus.server.apollo.Title
import java.util.concurrent.ConcurrentHashMap

/**
 * State for the Apollo HUD modules: cooldowns, stopwatches and timers. Titles go straight to the vanilla title display
 * through [ApolloTitles]. Time is read from [clock] so tests can drive it.
 */
object ApolloHud {
    private const val MAX_ITEMS = 64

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
        var finished = false

        fun elapsed(now: Long) = accumulated + if (running) now - startedAt else 0L

        /** What the clock shows, in milliseconds: elapsed time, or the time left on a timer. */
        fun shown(now: Long): Long = if (timer) maxOf(0L, durationMs - elapsed(now)) else elapsed(now)
    }

    private val cooldowns = ConcurrentHashMap<String, ShownCooldown>()
    // a stopwatch and a timer may share an id
    private val clocks = ConcurrentHashMap<Pair<Boolean, String>, Clock>()

    /** Called with the title text when a timer that asked for an in-game notification ends. */
    @JvmStatic
    var onTimerEnd: (Clock) -> Unit = {}

    fun initialize() {
        ApolloFeatures.on<Cooldown.Display> {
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
                    it.id, it.name, true, it.durationMs.coerceAtLeast(0), it.loop, false, it.hideWhenStopped,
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
        clocks[key] = clock
    }

    private fun control(message: Stopwatch.Control) {
        val now = clock()
        val timer = message.target == Stopwatch.Target.TIMER
        // an empty id is the single stopwatch older servers use
        val target = if (message.id.isEmpty() && !timer) legacyStopwatch() else clocks[timer to message.id] ?: return
        when (message.op) {
            Stopwatch.Op.START -> if (!target.running) {
                if (target.resetOnStart || target.finished) {
                    target.accumulated = 0
                    target.finished = false
                }
                target.running = true
                target.startedAt = now
            }
            Stopwatch.Op.STOP -> if (target.running) {
                target.accumulated = target.elapsed(now)
                target.running = false
            }
            Stopwatch.Op.RESET -> {
                target.accumulated = 0
                target.finished = false
                if (target.running) target.startedAt = now
            }
            Stopwatch.Op.REMOVE -> clocks.remove(timer to target.id)
        }
    }

    private fun legacyStopwatch(): Clock = clocks.getOrPut(false to "") {
        Clock("", "", false, 0, false, false, false, false, null, null, null, null)
    }

    /** Advances timers: a looping timer starts over, others stop and notify once. */
    fun tick() {
        val now = clock()
        cooldowns.values.removeIf { now - it.startMs >= it.durationMs }
        for (c in clocks.values) {
            if (!c.timer || !c.running || c.durationMs <= 0 || c.elapsed(now) < c.durationMs) continue
            if (c.loop) {
                c.accumulated = c.elapsed(now) % c.durationMs
                c.startedAt = now
            } else {
                c.accumulated = c.durationMs
                c.running = false
                c.finished = true
            }
            if (c.notifyAtEnd) onTimerEnd(c)
        }
    }

    fun cooldowns(): Collection<ShownCooldown> = cooldowns.values

    fun clocks(): Collection<Clock> = clocks.values

    /**
     * Formats [ms] with a pattern such as "mm:ss" or "HH:mm:ss.SSS" (H hours, m minutes, s seconds, S fraction).
     * Without a pattern: m:ss, or h:mm:ss from an hour up.
     */
    fun format(ms: Long, pattern: String?): String {
        val total = maxOf(0L, ms)
        val hours = total / 3_600_000
        val minutes = total / 60_000 % 60
        val seconds = total / 1000 % 60
        val millis = total % 1000
        if (pattern.isNullOrBlank()) {
            return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%d:%02d".format(total / 60_000, seconds)
        }
        val hasHours = 'H' in pattern
        val out = StringBuilder()
        var i = 0
        while (i < pattern.length) {
            val c = pattern[i]
            var run = 1
            while (i + run < pattern.length && pattern[i + run] == c) run++
            when (c) {
                'H' -> out.append(hours.toString().padStart(run, '0'))
                'm' -> out.append((if (hasHours) minutes else total / 60_000).toString().padStart(run, '0'))
                's' -> out.append(seconds.toString().padStart(run, '0'))
                'S' -> out.append(millis.toString().padStart(3, '0').take(run))
                else -> out.append(c.toString().repeat(run))
            }
            i += run
        }
        return out.toString()
    }
}
