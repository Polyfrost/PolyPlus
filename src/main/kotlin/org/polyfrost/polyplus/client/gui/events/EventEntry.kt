@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.events

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
import org.polyfrost.oneconfig.api.ui.v1.components.Badge
import org.polyfrost.oneconfig.api.ui.v1.components.BadgeStyle
import org.polyfrost.oneconfig.api.ui.v1.components.BadgeTone
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.oneConfigClickable
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.events.EventTheme
import org.polyfrost.polyplus.client.events.EventsRepository
import org.polyfrost.polyplus.client.events.SlotKey
import androidx.compose.ui.graphics.Color
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import org.polyfrost.polyplus.client.events.day
import org.polyfrost.polyplus.client.events.readyAt
import org.polyfrost.polyplus.client.events.runningAt
import org.polyfrost.polyplus.client.events.theme
import org.polyfrost.polyplus.client.gui.SocialFieldShape
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.fadeSpec
import org.polyfrost.polyplus.client.gui.motionDistance
import org.polyfrost.polyplus.client.gui.lobbyshell.DockTile
import org.polyfrost.polyplus.client.gui.lobbyshell.DockTileWidth
import org.polyfrost.polyplus.client.gui.lobbyshell.sceneFrost
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import java.time.Instant

private const val PILL_TICK_MS = 30_000L
private const val PILL_APPEAR_MS = 260
private const val PILL_RISE_DP = 6
private const val BREATH_MS = 1_400
private const val BREATH_LOW = 0.35f
private const val BADGE_MAX = 9
private const val ARROW_ICON = "right-arrow"
private const val STAR_ICON = "star"
private const val STAR_READY_ICON = "star-filled"

internal fun eventPillText(events: List<PlayerEvent>, now: Instant): String? {
    val ready = events.filter { it.runningAt(now) }.flatMap { event -> event.slots.filter { it.readyAt(now) }.map { event to it } }
    if (ready.isEmpty()) return null
    val advent = ready.all { (event, _) -> event.theme == EventTheme.Advent }
    val door = ready.singleOrNull()?.second?.day
    return when {
        advent && door != null -> "Door ${door.dayOfMonth} is ready"
        advent && ready.size > 1 -> "${ready.size} doors are ready"
        ready.size == 1 -> "A reward is ready"
        else -> "${ready.size} rewards are ready"
    }
}

internal fun tasksPillText(events: List<PlayerEvent>, now: Instant): String? {
    val waiting = events.filter { it.runningAt(now) }
        .flatMap { event -> event.slots.filter { it.statusAt(now) == SlotStatus.Claimable && it.tasksLeft() > 0 }.map { event to it } }
    if (waiting.isEmpty()) return null
    val advent = waiting.all { (event, _) -> event.theme == EventTheme.Advent }
    val single = waiting.singleOrNull()?.second
    val door = single?.day
    return when {
        advent && single != null && door != null -> "Door ${door.dayOfMonth} needs ${plural(single.tasksLeft().toLong(), "task")}"
        advent && waiting.size > 1 -> "${waiting.size} doors need tasks"
        single != null -> "A reward needs ${plural(single.tasksLeft().toLong(), "task")}"
        else -> "${waiting.size} rewards need tasks"
    }
}

internal fun nextPillText(events: List<PlayerEvent>, now: Instant): String? {
    val (event, slot) = events.filter { it.runningAt(now) }
        .flatMap { event -> event.slots.filter { it.statusAt(now) == SlotStatus.Upcoming }.map { event to it } }
        .minByOrNull { (_, slot) -> slot.opensAt } ?: return null
    val day = slot.day
    return if (event.theme == EventTheme.Advent && day != null) "Door ${day.dayOfMonth} opens in ${span(now, slot.opensAt)}" else "Next reward in ${span(now, slot.opensAt)}"
}

internal fun pillSlot(events: List<PlayerEvent>, now: Instant): SlotKey? {
    val slots = events.filter { it.runningAt(now) }.flatMap { event -> event.slots.map { event to it } }
    val pick = slots.filter { (_, slot) -> slot.readyAt(now) }.maxByOrNull { (_, slot) -> slot.opensAt }
        ?: slots.firstOrNull { (_, slot) -> slot.statusAt(now) == SlotStatus.Claimable && slot.tasksLeft() > 0 }
        ?: slots.filter { (_, slot) -> slot.statusAt(now) == SlotStatus.Upcoming }.minByOrNull { (_, slot) -> slot.opensAt }
    return pick?.let { (event, slot) -> SlotKey(event.id, slot.slot) }
}

internal enum class PillKind { Ready, Tasks, Next }

internal class PillCopy(val text: String, val kind: PillKind)

internal fun pillCopy(events: List<PlayerEvent>, now: Instant, idle: Boolean): PillCopy? {
    eventPillText(events, now)?.let { return PillCopy(it, PillKind.Ready) }
    tasksPillText(events, now)?.let { return PillCopy(it, PillKind.Tasks) }
    if (!idle) return null
    return nextPillText(events, now)?.let { PillCopy(it, PillKind.Next) }
}

@Composable
internal fun EventTagPill(allowed: Boolean, idle: Boolean = false, onOpen: () -> Unit) {
    val now = rememberNow(PILL_TICK_MS)
    val events = EventsRepository.running(now)
    val pill = if (allowed) pillCopy(events, now, idle) else null
    val text = pill?.text
    val last = remember { mutableStateOf(pill) }
    SideEffect { if (pill != null) last.value = pill }
    val appear = remember { Animatable(0f) }
    val shown by remember { derivedStateOf { appear.value > 0f } }
    LaunchedEffect(text != null) {
        val target = if (text != null) 1f else 0f
        appear.animateTo(target, fadeSpec(tween(PILL_APPEAR_MS, easing = FastOutSlowInEasing)))
    }
    val shownPill = pill ?: last.value?.takeIf { shown } ?: return
    val copy = shownPill.text
    val live = shownPill.kind == PillKind.Ready
    val tasks = shownPill.kind == PillKind.Tasks
    val accent = OneConfigTheme.accent
    val shape = SocialFieldShape
    val breath by Motion.animateInfiniteFloat(1f, BREATH_LOW, infiniteRepeatable(tween(BREATH_MS, easing = FastOutSlowInEasing), RepeatMode.Reverse), "eventBreath")
    Row(
        Modifier
            .graphicsLayer {
                alpha = appear.value
                translationY = motionDistance((1f - appear.value) * PILL_RISE_DP.dp.toPx())
            }
            .height(26.dp)
            .sceneFrost(shape, floating = false, layout = false)
            .clip(shape)
            .background(OneConfigTheme.current.popupBackground)
            .border(1.dp, if (live) accent else OneConfigTheme.current.borderColor, shape)
            .oneConfigClickable("$copy. Open events", onOpen, enabled = text != null, shape = shape)
            .padding(start = 10.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (live) Box(Modifier.size(6.dp).graphicsLayer { alpha = breath }.background(accent, OneConfigTheme.current.circleShape))
        if (tasks) Icon(TASK_ICON, null, Modifier.size(12.dp), OneConfigTheme.current.warning)
        Text(copy, color = if (live || tasks) Color.Unspecified else OneConfigTheme.current.mutedText, style = OneConfigTheme.current.typography.small.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        Icon(ARROW_ICON, null, Modifier.size(12.dp), OneConfigTheme.current.mutedText)
    }
}

@Composable
internal fun EventDockTile(first: Boolean, last: Boolean, onOpen: () -> Unit) {
    val ready = EventsRepository.readyCount()
    DockTile("Events", DockTileWidth, first = first, last = last, onClick = onOpen) {
        EventDockGlyph(ready)
    }
}

@Composable
private fun BoxScope.EventDockGlyph(ready: Int) {
    val tint = if (ready > 0) OneConfigTheme.accent else SocialTextPrimary
    Icon(if (ready > 0) STAR_READY_ICON else STAR_ICON, null, Modifier.size(18.dp), tint)
    if (ready > 0) {
        Badge(
            if (ready > BADGE_MAX) "$BADGE_MAX+" else ready.toString(),
            Modifier.align(Alignment.TopEnd).padding(top = 3.dp, end = 3.dp),
            tone = BadgeTone.Accent,
            style = BadgeStyle.Solid,
            contentDescription = if (ready == 1) "1 reward ready" else "$ready rewards ready",
        )
    }
}
