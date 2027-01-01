package org.polyfrost.polyplus.client.gui.events

import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay
import org.polyfrost.polyplus.client.events.day
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.network.http.responses.EventReward
import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.RequirementProgress
import org.polyfrost.polyplus.client.network.http.responses.RequirementType
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Currency
import java.util.Locale

private val DAY_FORMAT = DateTimeFormatter.ofPattern("MMMM d", Locale.ENGLISH)
private val SHORT_DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val TIME_FORMAT = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(Locale.ENGLISH)

@Composable
internal fun rememberNow(periodMillis: Long): Instant =
    produceState(Instant.now(), periodMillis) {
        while (true) {
            delay(periodMillis - System.currentTimeMillis() % periodMillis)
            value = Instant.now()
        }
    }.value

internal fun EventSlot.label(): String = day?.format(DAY_FORMAT) ?: slot

internal fun shortDate(at: Instant): String = at.atZone(ZoneId.systemDefault()).format(SHORT_DAY_FORMAT)

internal fun localTime(at: Instant): String = at.atZone(ZoneId.systemDefault()).format(TIME_FORMAT).replace(' ', ' ').replace(' ', ' ')

internal fun span(from: Instant, to: Instant): String {
    val duration = Duration.between(from, to)
    if (duration.isNegative || duration.toMinutes() < 1) return "less than a minute"
    val days = duration.toDays()
    val hours = duration.toHours() % 24
    val minutes = duration.toMinutes() % 60
    return when {
        days > 0 -> if (hours > 0) "${days}d ${hours}h" else "${days}d"
        hours > 0 -> if (minutes > 0) "${hours}h ${minutes}m" else "${hours}h"
        else -> "${minutes}m"
    }
}

internal fun windowText(slot: EventSlot): String {
    val hours = Duration.between(slot.opensAt, slot.closesAt).toHours()
    return when {
        hours % 24 == 0L && hours >= 24 -> plural(hours / 24, "day")
        else -> plural(hours, "hour")
    }
}

internal fun plural(count: Long, noun: String): String = if (count == 1L) "1 $noun" else "$count ${noun}s"

private fun seconds(value: Long): String {
    val minutes = (value + 59) / 60
    val hours = minutes / 60
    val rest = minutes % 60
    return when {
        hours == 0L -> plural(minutes, "minute")
        rest == 0L -> plural(hours, "hour")
        else -> "${plural(hours, "hour")} ${plural(rest, "minute")}"
    }
}

private fun shortSeconds(value: Long): String {
    val minutes = value / 60
    return if (minutes >= 60) "${minutes / 60}h ${minutes % 60}m" else "${minutes}m"
}

private fun providerName(provider: String?): String =
    provider?.replaceFirstChar { it.titlecase(Locale.ENGLISH) } ?: "external"

internal fun RequirementProgress.label(): String = when (type) {
    RequirementType.Playtime -> "Play for ${seconds(target)} in game"
    RequirementType.ChatMessages -> "Send ${plural(target, "message")} in DMs, groups or parties"
    RequirementType.Friends -> "Have ${plural(target, "friend")}"
    RequirementType.HostWorld -> "Host a world for ${seconds(target)}"
    RequirementType.LinkedAccount -> "Link your ${providerName(provider)} account"
    RequirementType.Referrals -> "Get ${plural(target, "friend")} to use your referral code"
    RequirementType.TotalReferrals -> "Have ${plural(target, "friend")} use your referral code"
    RequirementType.Unknown -> "Update PolyPlus to see this task"
}

internal fun RequirementProgress.progressText(): String? {
    val done = current ?: return null
    return when (type) {
        RequirementType.LinkedAccount -> if (met) "Linked" else "Not linked"
        RequirementType.Playtime, RequirementType.HostWorld -> "${shortSeconds(done.coerceAtMost(target))} of ${shortSeconds(target)}"
        else -> "${done.coerceAtMost(target)} of $target"
    }
}

internal fun RequirementProgress.share(): Float? {
    val done = current ?: return null
    if (target <= 0) return if (met) 1f else 0f
    return (done.toFloat() / target).coerceIn(0f, 1f)
}

internal fun EventReward.discountText(): String? {
    percentOff?.let { return "$it% off" }
    val minor = amountOffMinor ?: return null
    val currency = currency?.let { runCatching { Currency.getInstance(it.uppercase(Locale.ROOT)) }.getOrNull() }
    val digits = currency?.defaultFractionDigits?.coerceAtLeast(0) ?: 2
    var divisor = 1.0
    repeat(digits) { divisor *= 10 }
    val amount = String.format(Locale.ENGLISH, "%.${digits}f", minor / divisor)
    val symbol = currency?.getSymbol(Locale.ENGLISH)
    return when {
        symbol != null && symbol.length == 1 -> "$symbol$amount off"
        currency != null -> "$amount ${currency.currencyCode} off"
        else -> "$amount off"
    }
}

internal fun EventSlot.tasksLeft(): Int = requirements.count { !it.met }

internal fun doorTaskText(slot: EventSlot, status: SlotStatus): String? {
    if (slot.requirements.isEmpty()) return null
    return when (status) {
        SlotStatus.Upcoming -> plural(slot.requirements.size.toLong(), "task")
        SlotStatus.Claimable -> slot.tasksLeft().takeIf { it > 0 }?.let { "${plural(it.toLong(), "task")} left" }
        else -> null
    }
}

internal class TaskNudge(val text: String, val slot: EventSlot)

internal fun taskNudge(slots: List<EventSlot>, advent: Boolean, now: Instant): TaskNudge? {
    val waiting = slots.filter { it.statusAt(now) == SlotStatus.Claimable && it.tasksLeft() > 0 }
    val first = waiting.minByOrNull { it.closesAt } ?: return null
    val door = first.day?.dayOfMonth?.takeIf { advent }
    val left = plural(first.tasksLeft().toLong(), "more task")
    val text = when {
        waiting.size > 1 && advent -> "${waiting.size} doors need tasks first"
        waiting.size > 1 -> "${waiting.size} rewards need tasks first"
        door != null -> "Door $door needs $left"
        else -> "A reward needs $left"
    }
    return TaskNudge(text, first)
}

internal fun claimButtonText(slot: EventSlot, advent: Boolean, claiming: Boolean): String {
    val left = slot.tasksLeft()
    return when {
        claiming -> if (advent) "Opening..." else "Claiming..."
        left > 0 -> "Finish ${plural(left.toLong(), "task")} to ${if (advent) "open" else "claim"}"
        advent -> "Open door"
        else -> "Claim reward"
    }
}
