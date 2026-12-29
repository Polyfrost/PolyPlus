package org.polyfrost.polyplus.client.network.eos

object EosTickHealth {
    const val THREAD_NAME = "polyplus-eos"
    const val STALL_THRESHOLD_MS = 10_000L

    const val OBSERVER_GAP_TOLERANCE_MS = 2_000L

    // longer than any EOS call may take to answer
    private const val QUIET_AFTER_MS = 30_000L
    private const val MAX_SLEEP_NANOS = 8_000_000L
    private const val QUIET_SLEEP_NANOS = 50_000_000L

    fun monotonicMs(): Long = System.nanoTime() / 1_000_000

    fun isStalled(ticking: Boolean, lastTickMs: Long, nowMs: Long): Boolean =
        ticking && lastTickMs != 0L && nowMs - lastTickMs > STALL_THRESHOLD_MS

    // without a session, connection or voice room, ticks only keep the EOS login alive
    fun maxSleepNanos(connected: Boolean, lastBusyMs: Long, nowMs: Long): Long =
        if (connected || nowMs - lastBusyMs < QUIET_AFTER_MS) MAX_SLEEP_NANOS else QUIET_SLEEP_NANOS

    fun isObservationTrustworthy(lastCheckMs: Long, nowMs: Long): Boolean =
        lastCheckMs != 0L && nowMs - lastCheckMs <= OBSERVER_GAP_TOLERANCE_MS
}
