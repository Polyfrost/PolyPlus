@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.events

import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import java.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.PanelHeader
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.events.EventTheme
import org.polyfrost.polyplus.client.events.EventsRepository
import org.polyfrost.polyplus.client.events.SlotKey
import org.polyfrost.polyplus.client.events.readyAt
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.events.theme
import org.polyfrost.polyplus.client.gui.SocialSuccessColor
import org.polyfrost.polyplus.client.gui.lobbyshell.BackButton
import org.polyfrost.polyplus.client.gui.lobbyshell.EmptyState
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.LocalRootSize
import org.polyfrost.polyplus.client.gui.lobbyshell.PageGrid
import org.polyfrost.polyplus.client.gui.lobbyshell.PageScrim
import org.polyfrost.polyplus.client.gui.lobbyshell.PanelTitle
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.lobbyshell.pageTitleStyle
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.gui.lobbyshell.rightColumn
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberSignInProblem
import org.polyfrost.polyplus.client.lobby.LobbyAdvent
import org.polyfrost.polyplus.client.lobby.LobbyFraming
import org.polyfrost.polyplus.client.network.http.PolyAuthorization
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.RequirementProgress
import org.polyfrost.polyplus.client.network.http.responses.RequirementType
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import org.polyfrost.polyplus.client.social.DiscordLink

private const val PAGE_TICK_MS = 30_000L
private const val PROGRESS_POLL_MS = 60_000L
private const val ARROW_ICON = "right-arrow"
private const val MAX_PANEL_INSET = 0.45f

@Composable
internal fun BoxScope.EventsPage(onBack: () -> Unit, onWardrobe: () -> Unit, onMarketplace: () -> Unit, onLinkAccount: () -> Unit) {
    LaunchedEffect(Unit) {
        EventsRepository.refresh(force = true)
        while (true) {
            delay(PROGRESS_POLL_MS)
            val now = Instant.now()
            val waiting = EventsRepository.running(now).any { event -> event.slots.any { it.statusAt(now) == SlotStatus.Claimable && (!it.requirementsMet || it.reward == null) } }
            if (waiting) EventsRepository.refresh(force = true)
        }
    }
    val now = rememberNow(PAGE_TICK_MS)
    val events = EventsRepository.running(now)
    val focus = EventsStage.focus
    var eventId by remember { mutableStateOf(focus?.eventId) }
    val event = events.firstOrNull { it.id == eventId } ?: events.firstOrNull()
    var slotKey by remember { mutableStateOf(focus) }
    LaunchedEffect(focus) {
        if (focus == null) return@LaunchedEffect
        eventId = focus.eventId
        slotKey = focus
        EventsStage.focus = null
    }
    val slot = event?.let { current -> current.slots.firstOrNull { SlotKey(current.id, it.slot) == slotKey } ?: defaultSlot(current, now) }
    val theme = event?.theme ?: EventTheme.Standard
    val held = EventsStage.held
    val world = event != null && theme == EventTheme.Advent && LobbyAdvent.present
    val root = LocalRootSize.current
    val margin = with(LocalDensity.current) { LobbyLayout.Margin.toPx() }
    DisposableEffect(Unit) {
        onDispose {
            EventsStage.boardEvent = null
            LobbyAdvent.focused = false
            LobbyAdvent.selected = null
            LobbyFraming.panelInset = 0f
        }
    }
    LaunchedEffect(world) { if (!world) LobbyFraming.panelInset = 0f }
    val selected = if (event != null && slot != null) SlotKey(event.id, slot.slot) else null
    SideEffect {
        LobbyAdvent.selected = selected
        EventsStage.boardEvent = if (world) event?.id else null
        LobbyAdvent.focused = world
    }
    if (world) {
        val counted = event.slots.filter { held == null || SlotKey(event.id, it.slot) != held }
        val nudge = taskNudge(counted, true, now)
        Column(Modifier.padding(start = LobbyLayout.Margin, top = LobbyLayout.Top), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            WorldHeader(event, events, now, onBack) { eventId = it }
            if (nudge != null) Box(Modifier.panel(12.dp).padding(4.dp)) { TaskLine(nudge) { slotKey = SlotKey(event.id, nudge.slot.slot) } }
        }
    } else {
        PageScrim()
        Column(
            Modifier
                .padding(start = LobbyLayout.Margin, end = LobbyLayout.BarEnd, top = LobbyLayout.Top, bottom = LobbyLayout.PageBottom)
                .fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(PageGrid.Gap),
        ) {
            EventsHeader(event, events, now, onBack) { eventId = it }
            if (event == null) {
                EventsStatus(Modifier.fillMaxWidth().weight(1f).panel())
            } else {
                SlotGrid(event, theme, slot, now, held, { picked -> slotKey = SlotKey(event.id, picked.slot) }, Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
    if (event != null && slot != null) {
        val inset = if (world) Modifier.onGloballyPositioned { if (root.width > 0f) LobbyFraming.panelInset = ((root.width - it.boundsInRoot().left + margin) / root.width).coerceIn(0f, MAX_PANEL_INSET) } else Modifier
        SlotDetail(event, slot, theme, onWardrobe, onMarketplace, onLinkAccount, rightColumn().then(inset))
    }
}

private fun defaultSlot(event: PlayerEvent, now: Instant): EventSlot? {
    val slots = event.slots.sortedBy { it.opensAt }
    return slots.firstOrNull { it.readyAt(now) }
        ?: slots.lastOrNull { it.statusAt(now) == SlotStatus.Claimable }
        ?: slots.lastOrNull { !it.opensAt.isAfter(now) }
        ?: slots.firstOrNull()
}

@Composable
private fun EventsHeader(event: PlayerEvent?, events: List<PlayerEvent>, now: Instant, onBack: () -> Unit, onPick: (Int) -> Unit) {
    PanelHeader(
        event?.name ?: "Events",
        Modifier.height(54.dp).panel(16.dp).padding(horizontal = 12.dp),
        titleStyle = pageTitleStyle(),
        leading = { BackButton(onBack) },
        spacing = 8.dp,
        actions = {
            if (events.size > 1) {
                Row(Modifier.widthIn(max = CHIPS_MAX_WIDTH).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    events.forEach { option -> Chip(option.name, option.id == event?.id, { onPick(option.id) }) }
                }
            }
            event?.let {
                Text("Ends in ${span(now, it.endsAt)}", Modifier.padding(horizontal = 8.dp), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, softWrap = false)
            }
        },
    )
}

@Composable
private fun EventsStatus(modifier: Modifier) {
    val signInProblem = rememberSignInProblem()
    when {
        !EventsRepository.enabled -> EmptyState("Events are off", modifier, "Turn on online features to join events.")
        EventsRepository.loading && !EventsRepository.loaded -> EmptyState("Loading events", modifier)
        EventsRepository.failed -> EmptyState(signInProblem?.title ?: "Couldn't load events", modifier, signInProblem?.text ?: "Check your connection and try again.") {
            if (signInProblem?.canRetry != false) {
                TextButton(
                    "Try again",
                    {
                        PolyAuthorization.resumeSignIn()
                        EventsRepository.refresh(force = true)
                    },
                    style = ControlStyle.Primary,
                    size = ControlSize.Large,
                )
            }
        }
        else -> EmptyState("No events right now", modifier, "New events show up here when they start.")
    }
}

@Composable
private fun SlotDetail(event: PlayerEvent, slot: EventSlot, theme: EventTheme, onWardrobe: () -> Unit, onMarketplace: () -> Unit, onLinkAccount: () -> Unit, modifier: Modifier) {
    val now = rememberNow(1_000L)
    val status = slot.statusAt(now)
    val ready = slot.readyAt(now)
    val reward = slot.reward
    val advent = theme == EventTheme.Advent
    val claiming = EventsRepository.claiming == SlotKey(event.id, slot.slot)
    Column(modifier.panel().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            PanelTitle(slot.label())
            Text(detailStatus(slot, status, now), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 2)
        }
        if (slot.requirements.isNotEmpty() && (status == SlotStatus.Claimable || status == SlotStatus.Upcoming)) {
            Box(Modifier.fillMaxWidth().heightIn(max = CHECKLIST_MAX_HEIGHT).verticalScroll(rememberScrollState())) {
                Checklist(slot.requirements, status, advent, onLinkAccount)
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f).card(16.dp), contentAlignment = Alignment.Center) {
            if (reward == null || status == SlotStatus.Upcoming) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(LOCK_ICON, null, Modifier.size(20.dp), PolyTheme.current.mutedText)
                    Text("Revealed when it opens", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1)
                }
            } else {
                RewardArt(reward, Modifier.fillMaxSize().padding(8.dp))
            }
        }
        if (reward != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(rewardTitle(reward), style = PolyTheme.current.typography.heading.copy(fontWeight = FontWeight.Medium), maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (status != SlotStatus.Claimed) RewardBlurb(reward)
            }
        }
        val grant = slot.granted
        when {
            status == SlotStatus.Claimed && grant != null -> GrantDetails(grant, onWardrobe, onMarketplace)
            status == SlotStatus.Claimable -> TextButton(
                claimButtonText(slot, advent, claiming),
                { EventsRepository.claim(event, slot) },
                Modifier.fillMaxWidth(),
                style = ControlStyle.Primary,
                size = ControlSize.Large,
                enabled = ready && EventsRepository.claiming == null,
                fillWidth = true,
            )
            else -> Unit
        }
    }
}

private val CHECKLIST_MAX_HEIGHT = 168.dp
private val CHIPS_MAX_WIDTH = 420.dp

private fun detailStatus(slot: EventSlot, status: SlotStatus, now: Instant): String = when (status) {
    SlotStatus.Claimed -> "Claimed"
    SlotStatus.Claimable -> "Open for another ${span(now, slot.closesAt)}"
    SlotStatus.Missed -> "Closed on ${shortDate(slot.closesAt)}"
    SlotStatus.Upcoming -> "Opens on ${shortDate(slot.opensAt)} at ${localTime(slot.opensAt)}"
    SlotStatus.Unknown -> "Unavailable"
}

@Composable
private fun Checklist(requirements: List<RequirementProgress>, status: SlotStatus, advent: Boolean, onLinkAccount: () -> Unit) {
    val theme = PolyTheme.current
    val open = status == SlotStatus.Claimable
    val done = requirements.count { it.met }
    val finished = open && done == requirements.size
    Column(Modifier.fillMaxWidth().card(16.dp).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (finished) Icon(TICK_ICON, null, Modifier.size(14.dp), SocialSuccessColor) else Icon(TASK_ICON, null, Modifier.size(14.dp), theme.warning)
            Text(if (advent) "To open this door" else "To claim this reward", Modifier.weight(1f), style = theme.typography.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            Text(if (open) "$done of ${requirements.size} done" else plural(requirements.size.toLong(), "task"), color = theme.mutedText, style = theme.typography.small, maxLines = 1, softWrap = false)
        }
        requirements.forEach { RequirementRow(it, open, onLinkAccount) }
        if (requirements.any { it.type == RequirementType.Referrals || it.type == RequirementType.TotalReferrals }) ReferralCodeHint()
        if (requirements.any { it.type != RequirementType.Friends && it.type != RequirementType.LinkedAccount && it.type != RequirementType.TotalReferrals }) {
            Text(
                if (open) "Only progress since it opened counts." else "Only progress made after it opens will count.",
                color = theme.mutedText,
                style = theme.typography.small,
            )
        }
    }
}

@Composable
private fun ReferralCodeHint() {
    var code by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) {
        code = withContext(Dispatchers.IO) { SocialApi.referral() }.getOrNull()?.code
    }
    val theme = PolyTheme.current
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Only friends new to OneClient can use your code. They enter it in Social → Add friend, or under Redeem code in the Marketplace.", Modifier.weight(1f), color = theme.mutedText, style = theme.typography.small)
        code?.let { TextButton(it, { copyCode(it) }, size = ControlSize.Compact) }
    }
}

@Composable
private fun LinkDiscordAction(onOpenAccounts: () -> Unit) {
    val state by DiscordLink.state.collectAsState()
    val online = DiscordLink.available()
    LaunchedEffect(online) { if (online) DiscordLink.refresh() }
    LaunchedEffect(state.link) { if (state.link != null) EventsRepository.refresh(force = true) }
    when {
        state.link != null -> Unit
        online && !state.loaded -> Unit
        state.waiting -> TextButton("Cancel", DiscordLink::cancelLink, size = ControlSize.Compact)
        else -> TextButton(
            "Link Discord",
            { if (online) DiscordLink.startLink() else onOpenAccounts() },
            size = ControlSize.Compact,
            style = ControlStyle.Primary,
        )
    }
}

@Composable
private fun RequirementRow(requirement: RequirementProgress, open: Boolean, onLinkAccount: () -> Unit) {
    val theme = PolyTheme.current
    val met = requirement.met
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (met) {
                Icon(TICK_ICON, "Done", Modifier.size(14.dp), SocialSuccessColor)
            } else {
                Box(
                    Modifier
                        .size(14.dp)
                        .semantics { contentDescription = "Not done" }
                        .border(1.5.dp, if (open) theme.warning else theme.mutedText, theme.circleShape),
                )
            }
            Text(
                requirement.label(),
                Modifier.weight(1f),
                color = if (met) theme.mutedText else theme.textColor,
                style = theme.typography.body.copy(fontWeight = if (met) FontWeight.Normal else FontWeight.Medium),
                maxLines = 2,
            )
            if (!met && requirement.type == RequirementType.LinkedAccount) {
                if (requirement.provider.equals("discord", ignoreCase = true)) {
                    LinkDiscordAction(onLinkAccount)
                } else if (open) {
                    TextButton("Link", onLinkAccount, size = ControlSize.Compact, style = ControlStyle.Primary)
                }
            } else requirement.progressText()?.let {
                Text(it, color = if (met) theme.mutedText else theme.textColor, style = theme.typography.small, maxLines = 1, softWrap = false)
            }
        }
        requirement.share()?.let { share ->
            ProgressBar(share, Modifier.fillMaxWidth().padding(start = 22.dp), tint = if (met) SocialSuccessColor else Color.Unspecified)
        }
    }
}
