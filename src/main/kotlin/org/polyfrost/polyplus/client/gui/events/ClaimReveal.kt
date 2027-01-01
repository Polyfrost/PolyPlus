@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.events

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.Instant
import java.time.OffsetDateTime
import kotlinx.coroutines.launch
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.cosmetics.CosmeticService
import org.polyfrost.polyplus.client.events.EventTheme
import org.polyfrost.polyplus.client.events.SlotKey
import org.polyfrost.polyplus.client.events.eventStreak
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.gui.SocialSuccessColor
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.gui.lobbyshell.LocalRootSize
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.lobbyshell.popup
import org.polyfrost.polyplus.client.lobby.LobbyAdvent
import org.polyfrost.polyplus.client.lobby.LobbyCelebration
import org.polyfrost.polyplus.client.lobby.LobbyFraming
import org.polyfrost.polyplus.client.lobby.LobbyGift
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.EventReward
import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.RequirementType
import org.polyfrost.polyplus.client.network.http.responses.RewardType
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import org.polyfrost.polyplus.client.social.SocialErrors
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.client.utils.runSuspendCatching

private const val STREAK_ICON = "star-filled"
private const val GAP_MILLIS = 110
private const val OPEN_MILLIS = 180
private const val CLOSE_MILLIS = 120
private const val STAGE_MILLIS = 280
private const val ART_MILLIS = 420
private const val FILL_DELAY_MILLIS = 140
private const val COUNT_DELAY_MILLIS = 120
private const val COUNT_STEP_MILLIS = 70
private const val COUNT_MAX_MILLIS = 560
private const val MAX_INSET = 0.45f
private val Rise = 8.dp
private val ArtRise = 16.dp

private enum class EquipState { Idle, Working, Done }

private class RevealTimeline(days: Int) {
    val label = 120
    val art = label + GAP_MILLIS
    val name = art + GAP_MILLIS
    val progress = name + GAP_MILLIS
    val streak = progress + GAP_MILLIS
    val actions = if (days >= 2) streak + GAP_MILLIS else streak
    val fill = progress + FILL_DELAY_MILLIS
    val count = streak + COUNT_DELAY_MILLIS
    val step = if (days > 1) minOf(COUNT_STEP_MILLIS, COUNT_MAX_MILLIS / (days - 1)) else COUNT_STEP_MILLIS
    val end = maxOf(actions + STAGE_MILLIS, art + ART_MILLIS, count + step * (days - 1).coerceAtLeast(0))
}

@Composable
internal fun BoxScope.ClaimReveal(event: PlayerEvent, slot: EventSlot, theme: EventTheme, page: LobbyPage, onBrowse: (() -> Unit)?, onClose: () -> Unit) {
    val opened = remember(event.id, slot.slot) { Instant.now() }
    val total = event.slots.size
    val claimed = event.slots.count { it.statusAt(opened) == SlotStatus.Claimed }
    val streak = remember(event.id, slot.slot) { eventStreak(event.slots, opened) }
    val timeline = remember(streak) { RevealTimeline(streak) }
    val clock = remember(event.id, slot.slot) { Animatable(if (Motion.reduced) timeline.end.toFloat() else 0f) }
    val exit = remember(event.id, slot.slot) { Animatable(1f) }
    var closing by remember(event.id, slot.slot) { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(event.id, slot.slot) {
        val key = SlotKey(event.id, slot.slot)
        when {
            LobbyAdvent.open(key) -> Unit
            LobbyGift.anchor != null -> LobbyGift.open(key)
            else -> LobbyCelebration.celebrate()
        }
        if (clock.value < timeline.end) clock.animateTo(timeline.end.toFloat(), tween(timeline.end - clock.value.toInt(), easing = LinearEasing))
    }

    val close: () -> Unit = {
        if (!closing) {
            closing = true
            scope.launch {
                if (!Motion.reduced) exit.animateTo(0f, tween(CLOSE_MILLIS, easing = FastOutSlowInEasing))
                onClose()
            }
        }
    }
    EscapeCloses(close)
    val openedOn = remember(event.id, slot.slot) { page }
    LaunchedEffect(page) { if (page != openedOn) close() }

    val fade: () -> Float = { exit.value * eased(clock.value, 0, OPEN_MILLIS) }
    val root = LocalRootSize.current
    val marginPx = with(LocalDensity.current) { LobbyLayout.Margin.toPx() }
    DisposableEffect(event.id, slot.slot) { onDispose { LobbyFraming.panelInset = 0f } }
    Column(
        Modifier
            .align(Alignment.TopEnd)
            .padding(end = LobbyLayout.Margin, top = LobbyLayout.Top, bottom = LobbyLayout.RightColumnBottom)
            .width(LobbyLayout.UnitWidth)
            .fillMaxHeight()
            .onGloballyPositioned { if (root.width > 0f) LobbyFraming.panelInset = ((it.size.width + marginPx) / root.width).coerceIn(0f, MAX_INSET) }
            .graphicsLayer { alpha = fade() }
            .popup(PolyTheme.shape(20.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val muted = PolyTheme.current.mutedText
        val small = PolyTheme.current.typography.small
        val shown = remember(slot) { shownReward(slot.reward, slot.granted) }
        Text(slot.label(), Modifier.stage(clock, timeline.label), color = muted, style = small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        Box(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .stage(clock, timeline.art, ART_MILLIS, ArtRise)
                .card(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            RewardArt(shown, Modifier.fillMaxSize().padding(8.dp))
        }
        Column(Modifier.fillMaxWidth().stage(clock, timeline.name), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(shown?.let { rewardTitle(it) } ?: "Reward", style = PolyTheme.current.typography.title, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
            revealNote(slot.granted)?.let { Text(it, color = muted, style = small, maxLines = 2, textAlign = TextAlign.Center) }
        }
        val finished = remember(slot) { slot.requirements.filter { it.type != RequirementType.Unknown } }
        if (finished.isNotEmpty()) {
            Row(Modifier.fillMaxWidth().stage(clock, timeline.name + GAP_MILLIS / 2), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(TICK_ICON, null, Modifier.size(12.dp), SocialSuccessColor)
                Text("You finished: ${finished.joinToString { it.label().replaceFirstChar(Char::lowercaseChar) }}", Modifier.weight(1f), style = small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        val filled by remember(timeline) { derivedStateOf { clock.value >= timeline.fill } }
        val count = if (filled) claimed else (claimed - 1).coerceAtLeast(0)
        Row(Modifier.fillMaxWidth().stage(clock, timeline.progress), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("$count of $total ${if (theme == EventTheme.Advent) "opened" else "claimed"}", color = muted, style = small, maxLines = 1, softWrap = false)
            ProgressBar(if (total == 0) 0f else count.toFloat() / total, Modifier.weight(1f))
        }
        if (streak >= 2) {
            val shown by remember(timeline) {
                derivedStateOf {
                    val elapsed = clock.value - timeline.count
                    if (elapsed < 0f) 1 else minOf(streak, 1 + (elapsed / timeline.step).toInt())
                }
            }
            Row(Modifier.stage(clock, timeline.streak), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(STREAK_ICON, null, Modifier.size(14.dp), PolyTheme.accent)
                Text(if (theme == EventTheme.Advent) "${plural(shown.toLong(), "day")} in a row" else "$shown in a row", style = PolyTheme.current.typography.body, maxLines = 1, softWrap = false)
            }
        }
        RevealActions(shown, slot.granted, theme, onBrowse?.let { browse -> { close(); browse() } }, close, Modifier.fillMaxWidth().stage(clock, timeline.actions))
    }
}

@Composable
private fun RevealActions(reward: EventReward?, grant: EventGrant?, theme: EventTheme, onBrowse: (() -> Unit)?, onDone: () -> Unit, modifier: Modifier) {
    val pieces = grant?.let { equipCandidates(reward, it) }.orEmpty()
    val emotes = grant?.emoteIds.orEmpty()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val code = grant?.code
        if (grant?.type == RewardType.Coupon && code != null) CouponCode(code)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (grant?.type == RewardType.Cosmetic && (pieces.isNotEmpty() || emotes.isNotEmpty())) {
                var state by remember(grant) { mutableStateOf(EquipState.Idle) }
                TextButton(
                    when (state) {
                        EquipState.Idle -> "Equip now"
                        EquipState.Working -> "Equipping..."
                        EquipState.Done -> "Equipped"
                    },
                    {
                        state = EquipState.Working
                        val emote = reward?.cosmeticId?.takeIf { it in emotes } ?: emotes.firstOrNull()
                        equipReward(pieces, emote) { ok -> state = if (ok) EquipState.Done else EquipState.Idle }
                    },
                    Modifier.weight(1f),
                    style = ControlStyle.Primary,
                    size = ControlSize.Large,
                    enabled = state == EquipState.Idle,
                    fillWidth = true,
                )
                TextButton("Done", onDone, Modifier.weight(1f), style = ControlStyle.Secondary, size = ControlSize.Large, fillWidth = true)
            } else {
                TextButton("Done", onDone, Modifier.weight(1f), style = ControlStyle.Primary, size = ControlSize.Large, fillWidth = true)
                if (onBrowse != null) TextButton(if (theme == EventTheme.Advent) "See all doors" else "See all", onBrowse, Modifier.weight(1f), style = ControlStyle.Secondary, size = ControlSize.Large, fillWidth = true)
            }
        }
    }
}

private fun revealNote(grant: EventGrant?): String? = when (grant?.type) {
    RewardType.Cosmetic -> "It's in your wardrobe now."

    RewardType.Coupon -> grant.expiresAt?.let { runCatching { OffsetDateTime.parse(it).toInstant() }.getOrNull() }
        ?.let { "Use it at checkout before ${shortDate(it)}." } ?: "Use it at checkout."

    RewardType.External -> grant.message ?: "We'll get this one to you outside the game."

    RewardType.Unknown -> "Update PolyPlus to see what you got."

    null -> null
}

private fun shownReward(reward: EventReward?, grant: EventGrant?): EventReward? {
    if (grant == null) return reward
    val granted = grant.cosmeticIds + grant.emoteIds
    val matches = reward != null && reward.type == grant.type && (reward.cosmeticId == null || granted.isEmpty() || reward.cosmeticId in granted) &&
        (grant.name == null || grant.name == reward.name) && (grant.previewUrl == null || grant.previewUrl == reward.previewUrl)
    return if (matches) reward else EventReward(type = grant.type, cosmeticId = granted.firstOrNull(), name = grant.name, message = grant.message, previewUrl = grant.previewUrl)
}

private fun equipCandidates(reward: EventReward?, grant: EventGrant): List<Int> {
    val preferred = reward?.cosmeticId
    val granted = grant.cosmeticIds.filter { it !in grant.emoteIds }
    return when {
        granted.isEmpty() -> listOfNotNull(preferred?.takeIf { it !in grant.emoteIds })
        preferred != null && preferred in granted -> listOf(preferred) + granted.filter { it != preferred }
        else -> granted
    }
}

private fun equipReward(pieces: List<Int>, emote: Int?, onResult: (Boolean) -> Unit) {
    val owner = ClientPlatform.localPlayerUuid()
    PolyPlusClient.SCOPE.launch {
        val result = runSuspendCatching {
            CosmeticCatalog.refreshPlayer()
            check(ClientPlatform.localPlayerUuid() == owner) { "Account changed" }
            val slim = ClientPlatform.awaitLocalSkinSlim() ?: ClientPlatform.localSkinSlim()
            val bySlot = pieces.mapNotNull { id ->
                val definition = CosmeticCatalog.getCosmeticDefinition(id) ?: return@mapNotNull null
                CosmeticService.equipTarget(definition, slim).getOrNull()?.let { (slot, _) -> slot to id }
            }.distinctBy { it.first }.map { it.second }
            val emoteId = emote ?: pieces.firstOrNull { CosmeticCatalog.getEmoteDefinition(it) != null }
            check(bySlot.isNotEmpty() || emoteId != null) { "Nothing to equip" }
            if (bySlot.isNotEmpty()) CosmeticService.equipPieces(bySlot).getOrThrow()
            if (emoteId != null) CosmeticService.equipEmote(emoteId).getOrThrow()
        }
        ClientPlatform.runOnMain {
            if (ClientPlatform.localPlayerUuid() != owner) {
                onResult(false)
                return@runOnMain
            }
            result.exceptionOrNull()?.let { SocialErrors.emit("Couldn't equip it. Try again from your wardrobe.", it) }
            onResult(result.isSuccess)
        }
    }
}

private fun eased(clock: Float, start: Int, length: Int): Float =
    FastOutSlowInEasing.transform(((clock - start) / length).coerceIn(0f, 1f))

private fun Modifier.stage(clock: Animatable<Float, AnimationVector1D>, start: Int, length: Int = STAGE_MILLIS, rise: Dp = Rise): Modifier =
    graphicsLayer {
        val shown = eased(clock.value, start, length)
        alpha = shown
        translationY = (1f - shown) * rise.toPx()
    }
