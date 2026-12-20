package org.polyfrost.polyplus.client.events

import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import java.time.Instant
import java.time.LocalDate
import java.time.Month

internal enum class EventTheme {
    Advent,
    Standard,
    ;

    companion object {
        private const val MIN_DAYS = 3
        private const val LAST_DOOR = 24

        fun advent(days: List<LocalDate>?): Boolean {
            if (days == null || days.size < MIN_DAYS || days.toSet().size != days.size) return false
            val year = days.first().year
            return days.all { it.month == Month.DECEMBER && it.year == year && it.dayOfMonth <= LAST_DOOR }
        }
    }
}

internal val PlayerEvent.theme: EventTheme
    get() {
        val days = slots.mapNotNull { it.day }.takeIf { it.size == slots.size }
        return if (EventTheme.advent(days)) EventTheme.Advent else EventTheme.Standard
    }

internal val EventSlot.day: LocalDate?
    get() = runCatching { LocalDate.parse(slot) }.getOrNull()

internal fun EventSlot.statusAt(now: Instant): SlotStatus {
    if (status == SlotStatus.Claimed || granted != null) return SlotStatus.Claimed
    val local = when {
        now.isBefore(opensAt) -> SlotStatus.Upcoming
        now.isBefore(closesAt) -> SlotStatus.Claimable
        else -> SlotStatus.Missed
    }
    return if (status.stage() > local.stage()) status else local
}

private fun SlotStatus.stage(): Int = when (this) {
    SlotStatus.Upcoming -> 0
    SlotStatus.Claimable -> 1
    SlotStatus.Missed -> 2
    SlotStatus.Claimed, SlotStatus.Unknown -> -1
}

internal fun EventSlot.readyAt(now: Instant): Boolean =
    statusAt(now) == SlotStatus.Claimable && reward != null && requirementsMet

internal fun PlayerEvent.runningAt(now: Instant): Boolean = !now.isBefore(startsAt) && now.isBefore(endsAt)
