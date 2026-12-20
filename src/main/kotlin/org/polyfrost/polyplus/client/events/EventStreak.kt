package org.polyfrost.polyplus.client.events

import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import java.time.Instant
import java.time.LocalDate

internal fun eventStreak(slots: List<EventSlot>, now: Instant): Int {
    val opened = slots
        .filter { !it.opensAt.isAfter(now) && it.statusAt(now) != SlotStatus.Upcoming }
        .sortedByDescending { it.opensAt }
        .dropWhile { it.statusAt(now) == SlotStatus.Claimable }
    var streak = 0
    var previous: LocalDate? = null
    for (slot in opened) {
        if (slot.statusAt(now) != SlotStatus.Claimed) break
        val day = slot.day
        if (previous != null && day != null && day.plusDays(1) != previous) break
        previous = day
        streak++
    }
    return streak
}

internal fun daily(slots: List<EventSlot>): Boolean {
    val days = slots.mapNotNull { it.day }.sorted()
    return days.size == slots.size && days.zipWithNext().all { (a, b) -> a.plusDays(1) == b }
}
