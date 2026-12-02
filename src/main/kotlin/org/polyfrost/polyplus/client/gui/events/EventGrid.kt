@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalLayoutApi::class)

package org.polyfrost.polyplus.client.gui.events

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.Instant
import java.time.ZoneId
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
import org.polyfrost.oneconfig.api.ui.v1.components.Badge
import org.polyfrost.oneconfig.api.ui.v1.components.BadgeStyle
import org.polyfrost.oneconfig.api.ui.v1.components.BadgeTone
import org.polyfrost.oneconfig.api.ui.v1.components.Icon
import org.polyfrost.oneconfig.api.ui.v1.components.ProgressBar
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.oneConfigClickable
import org.polyfrost.oneconfig.api.ui.v1.components.rememberHoverState
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.events.EventTheme
import org.polyfrost.polyplus.client.events.EventsRepository
import org.polyfrost.polyplus.client.events.SlotKey
import org.polyfrost.polyplus.client.events.day
import org.polyfrost.polyplus.client.events.daily
import org.polyfrost.polyplus.client.events.eventStreak
import org.polyfrost.polyplus.client.events.readyAt
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.gui.SocialSuccessColor
import org.polyfrost.polyplus.client.gui.lobbyshell.cardFrame
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.gui.lobbyshell.rowFrame
import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus

private const val REVEAL_MILLIS = 360
private const val ENTRANCE_MILLIS = 260
private const val ENTRANCE_STAGGER_MILLIS = 18
private const val BREATHE_MILLIS = 1600
private const val BREATHE_LOW = 0.2f
private const val BREATHE_HIGH = 0.75f
private const val STREAK_ICON = "star-filled"
private const val ARROW_ICON = "right-arrow"
private const val TODAY_LABEL = "Today"
private val TaskIconMin = 84.dp
private val TileGap = 10.dp
private val MaxTile = 132.dp
private val MinTile = 52.dp
private val RevealRise = 6.dp
private val EntranceRise = 8.dp

@Composable
internal fun SlotGrid(event: PlayerEvent, theme: EventTheme, selected: EventSlot?, now: Instant, held: SlotKey?, onSelect: (EventSlot) -> Unit, modifier: Modifier) {
    val slots = remember(event.slots) { event.slots.sortedBy { it.opensAt } }
    val entrance = remember { Animatable(if (Motion.reduced) Float.MAX_VALUE else 0f) }
    val entranceEnd = (slots.size - 1).coerceAtLeast(0) * ENTRANCE_STAGGER_MILLIS + ENTRANCE_MILLIS
    LaunchedEffect(slots.isNotEmpty()) {
        if (slots.isNotEmpty() && entrance.value < entranceEnd) {
            entrance.animateTo(entranceEnd.toFloat(), tween(entranceEnd, easing = LinearEasing))
            entrance.snapTo(Float.MAX_VALUE)
        }
    }
    val counted = if (held == null || held.eventId != event.id) slots else slots.filter { it.slot != held.slot }
    val nudge = taskNudge(counted, theme == EventTheme.Advent, now)
    Column(modifier.panel().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GridSummary(slots.size, counted, theme, now, nudge) { onSelect(it) }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            val next = slots.firstOrNull { it.statusAt(now) == SlotStatus.Upcoming }
            val zone = ZoneId.systemDefault()
            val date = now.atZone(zone).toLocalDate()
            val today = slots.lastOrNull { !it.opensAt.isAfter(now) && it.statusAt(now) != SlotStatus.Upcoming }?.takeIf { it.opensAt.atZone(zone).toLocalDate() == date }
            val marks: (EventSlot) -> TileMarks = { slot -> TileMarks(slot.slot == selected?.slot, slot === next, slot === today, held == SlotKey(event.id, slot.slot)) }
            val entering: (Int) -> Modifier = { index ->
                val start = index * ENTRANCE_STAGGER_MILLIS
                Modifier.graphicsLayer {
                    val shown = FastOutSlowInEasing.transform(((entrance.value - start) / ENTRANCE_MILLIS).coerceIn(0f, 1f))
                    alpha = shown
                    translationY = (1f - shown) * EntranceRise.toPx()
                }
            }
            val packed = fitGrid(slots.size, maxWidth, maxHeight, TileGap, MaxTile)
            val crowded = packed.cell < MinTile
            val fit = if (crowded) wrapGrid(maxWidth, TileGap, MinTile) else packed
            val scroll = rememberScrollState()
            Column(if (crowded) Modifier.fillMaxSize().verticalScroll(scroll) else Modifier, verticalArrangement = Arrangement.spacedBy(TileGap)) {
                slots.chunked(fit.columns).forEachIndexed { rowIndex, row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(TileGap)) {
                        row.forEachIndexed { column, slot ->
                            SlotTile(event, slot, theme, now, marks(slot), fit.cell, entering(rowIndex * fit.columns + column)) { onSelect(slot) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GridSummary(total: Int, slots: List<EventSlot>, theme: EventTheme, now: Instant, nudge: TaskNudge?, onSelect: (EventSlot) -> Unit) {
    val claimed = slots.count { it.statusAt(now) == SlotStatus.Claimed }
    val streak = eventStreak(slots, now)
    val advent = theme == EventTheme.Advent
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        if (nudge != null) TaskLine(nudge) { onSelect(nudge.slot) }
        val first = slots.firstOrNull()
        Text(
            when {
                first == null -> ""
                advent && daily(slots) -> "A new door opens every day at ${localTime(first.opensAt)} and stays open for ${windowText(first)}."
                advent -> "Each door opens at ${localTime(first.opensAt)} and stays open for ${windowText(first)}."
                else -> "Each reward stays open for ${windowText(first)} once it opens."
            },
            Modifier.weight(1f),
            color = OneConfigTheme.current.mutedText,
            style = OneConfigTheme.current.typography.small,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (streak >= 2) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(STREAK_ICON, null, Modifier.size(12.dp), OneConfigTheme.accent)
                Text(if (advent) "$streak-day streak" else "$streak in a row", style = OneConfigTheme.current.typography.small, maxLines = 1, softWrap = false)
            }
        }
        Text(
            "$claimed of $total ${if (advent) "opened" else "claimed"}",
            color = OneConfigTheme.current.mutedText,
            style = OneConfigTheme.current.typography.small,
            maxLines = 1,
            softWrap = false,
        )
        ProgressBar(if (total == 0) 0f else claimed.toFloat() / total, Modifier.width(96.dp))
    }
}

@Composable
internal fun TaskLine(nudge: TaskNudge, onSelect: () -> Unit) {
    val hover = rememberHoverState()
    val shape = OneConfigTheme.shape(8.dp)
    Row(
        Modifier
            .rowFrame(false, hover.hovered, shape)
            .hoverable(hover.interactionSource)
            .oneConfigClickable(nudge.text, onSelect, shape = shape)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(TASK_ICON, null, Modifier.size(14.dp), OneConfigTheme.current.warning)
        Text(nudge.text, style = OneConfigTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        Icon(ARROW_ICON, null, Modifier.size(12.dp), OneConfigTheme.current.mutedText)
    }
}

private class TileMarks(val selected: Boolean, val next: Boolean, val today: Boolean, val held: Boolean)

private class DoorState(
    val key: SlotKey,
    val status: SlotStatus,
    val ready: Boolean,
    val claiming: Boolean,
    val reveal: Animatable<Float, AnimationVector1D>,
    val breathe: State<Float>?,
)

@Composable
private fun rememberDoorState(event: PlayerEvent, slot: EventSlot, now: Instant, marks: TileMarks): DoorState {
    val key = remember(event.id, slot.slot) { SlotKey(event.id, slot.slot) }
    val status = slot.statusAt(now)
    val ready = slot.readyAt(now)
    val opening = EventsRepository.justOpened == key
    val claiming = EventsRepository.claiming == key || marks.held
    val reveal = remember(key) { Animatable(if (status == SlotStatus.Claimed && !opening) 1f else 0f) }
    LaunchedEffect(status, opening, marks.held) {
        if (status != SlotStatus.Claimed || marks.held) {
            reveal.snapTo(0f)
            return@LaunchedEffect
        }
        if (opening && !Motion.reduced) reveal.animateTo(1f, tween(REVEAL_MILLIS, easing = FastOutSlowInEasing)) else reveal.snapTo(1f)
        EventsRepository.settle(key)
    }
    val breathe = if (ready && !marks.selected && !claiming) {
        Motion.animateInfiniteFloat(BREATHE_LOW, BREATHE_HIGH, infiniteRepeatable(tween(BREATHE_MILLIS, easing = FastOutSlowInEasing), RepeatMode.Reverse), "readyBreathe")
    } else {
        null
    }
    return DoorState(key, status, ready, claiming, reveal, breathe)
}

@Composable
private fun SlotTile(event: PlayerEvent, slot: EventSlot, theme: EventTheme, now: Instant, marks: TileMarks, size: Dp, modifier: Modifier, onSelect: () -> Unit) {
    val state = rememberDoorState(event, slot, now, marks)
    val status = state.status
    val reveal = state.reveal
    val advent = theme == EventTheme.Advent
    val hover = rememberHoverState()
    val accent = OneConfigTheme.accent
    val shape = OneConfigTheme.shape(16.dp)
    val breathe = state.breathe

    Box(
        modifier
            .size(size)
            .cardFrame(marks.selected, hover.hovered)
            .drawWithContent {
                drawContent()
                if (breathe != null) drawOutline(shape.createOutline(this.size, layoutDirection, this), accent, alpha = breathe.value, style = Stroke(2.dp.toPx()))
            }
            .hoverable(hover.interactionSource)
            .oneConfigClickable(tileDescription(slot, status, state.ready, advent, marks.today, now), {
                onSelect()
                if (state.ready) EventsRepository.claim(event, slot)
            }, selected = marks.selected, shape = shape),
    ) {
        if (status == SlotStatus.Claimed) {
            Box(
                Modifier.matchParentSize().graphicsLayer {
                    alpha = reveal.value
                    translationY = (1f - reveal.value) * RevealRise.toPx()
                },
            ) {
                RewardArt(slot.reward, Modifier.fillMaxSize().padding(start = 10.dp, top = 26.dp, end = 10.dp, bottom = 10.dp))
                Text(
                    if (marks.today) TODAY_LABEL else tileLabel(slot, advent),
                    Modifier.align(Alignment.TopStart).padding(10.dp),
                    color = if (marks.today) accent else OneConfigTheme.current.mutedText,
                    style = OneConfigTheme.current.typography.small.copy(fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                Icon(TICK_ICON, "Claimed", Modifier.align(Alignment.TopEnd).padding(10.dp).size(14.dp), SocialSuccessColor)
            }
        }
        if (reveal.value < 1f) {
            TileFace(slot, state, marks, advent, now, size, Modifier.matchParentSize().graphicsLayer { alpha = 1f - reveal.value })
        }
    }
}

@Composable
private fun TileFace(slot: EventSlot, state: DoorState, marks: TileMarks, advent: Boolean, now: Instant, width: Dp, modifier: Modifier) {
    val theme = OneConfigTheme.current
    val status = state.status
    val missed = status == SlotStatus.Missed
    val upcoming = status == SlotStatus.Upcoming
    val badge = state.ready && !state.claiming
    val task = if (state.claiming || state.ready) null else doorTaskText(slot, status)
    val timing = when {
        state.claiming -> if (advent) "Opening..." else "Claiming..."
        missed -> "Missed"
        upcoming && marks.next -> "In ${span(now, slot.opensAt)}"
        else -> null
    }
    Box(modifier.graphicsLayer { alpha = if (missed) theme.disabledAlpha else 1f }.padding(10.dp)) {
        when {
            upcoming -> Icon(LOCK_ICON, null, Modifier.align(Alignment.TopEnd).size(14.dp), theme.mutedText)
            marks.today -> Text(TODAY_LABEL, Modifier.align(Alignment.TopStart), color = OneConfigTheme.accent, style = theme.typography.small.copy(fontWeight = FontWeight.Medium), maxLines = 1, softWrap = false)
        }
        Text(
            tileLabel(slot, advent),
            Modifier.align(Alignment.Center),
            color = if (upcoming || missed) theme.mutedText else theme.textColor,
            style = if (advent && slot.day != null) theme.typography.title.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold) else theme.typography.body.copy(fontWeight = FontWeight.Medium),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Column(Modifier.align(Alignment.BottomCenter), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (badge) Badge("Ready", tone = BadgeTone.Accent, style = BadgeStyle.Solid)
            task?.let {
                Badge(
                    it,
                    tone = BadgeTone.Warning,
                    style = if (upcoming) BadgeStyle.Hairline else BadgeStyle.Tint,
                    icon = TASK_ICON.takeIf { upcoming || width >= TaskIconMin },
                )
            }
            timing?.let { Text(it, color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false) }
        }
    }
}

private fun tileLabel(slot: EventSlot, advent: Boolean): String =
    if (advent) slot.day?.dayOfMonth?.toString() ?: slot.label() else slot.label()

private fun tileDescription(slot: EventSlot, status: SlotStatus, ready: Boolean, advent: Boolean, today: Boolean, now: Instant): String {
    val tasks = doorTaskText(slot, status)
    val state = when {
        ready -> if (advent) "ready to open" else "ready to claim"
        status == SlotStatus.Claimable -> if (tasks != null) "open, $tasks" else "open"
        status == SlotStatus.Claimed -> "claimed"
        status == SlotStatus.Missed -> "missed"
        status == SlotStatus.Upcoming -> if (tasks != null) "opens in ${span(now, slot.opensAt)}, $tasks" else "opens in ${span(now, slot.opensAt)}"
        else -> "unavailable"
    }
    return if (today) "${slot.label()}, today, $state" else "${slot.label()}, $state"
}

internal class GridFit(val columns: Int, val cell: Dp)

internal fun wrapGrid(width: Dp, gap: Dp, min: Dp): GridFit {
    val columns = ((width + gap) / (min + gap)).toInt().coerceAtLeast(1)
    return GridFit(columns, ((width - gap * (columns - 1)) / columns).coerceAtLeast(0.dp))
}

internal fun fitGrid(count: Int, width: Dp, height: Dp, gap: Dp, max: Dp): GridFit {
    if (count <= 0) return GridFit(1, 0.dp)
    var best = GridFit(1, 0.dp)
    for (columns in 1..count) {
        val rows = (count + columns - 1) / columns
        val cell = minOf((width - gap * (columns - 1)) / columns, (height - gap * (rows - 1)) / rows, max)
        if (cell > best.cell) best = GridFit(columns, cell)
    }
    return GridFit(best.columns, best.cell.coerceAtLeast(0.dp))
}
