@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbyshell

import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.polyplus.client.gui.PlayerFace
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.window.PopupPositionProvider
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.compose.host.controller.ControllerButton
import org.polyfrost.compose.host.controller.Controllers
import org.polyfrost.compose.host.controller.controllerAction
import org.polyfrost.compose.host.controller.focusWhenShown
import org.polyfrost.design.ui.components.EscapeCloses
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.a11y.Announce
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.SocialDangerColor
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.polyplus.client.gui.SocialSuccessColor
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.PresenceDot
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.SocialBorderColor
import org.polyfrost.polyplus.client.gui.SocialControlBackground
import org.polyfrost.polyplus.client.gui.SocialFieldShape
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.ThemedIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.InvitePicker
import org.polyfrost.polyplus.client.gui.lobbysocial.MemberPopoverContent
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyCardText
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyCell
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyIcons
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyInviteCard
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyMenu
import org.polyfrost.polyplus.client.gui.lobbysocial.PartyPopoverWidth
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialHost
import org.polyfrost.polyplus.client.gui.lobbysocial.partyCells
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberAbove
import org.polyfrost.polyplus.client.gui.lobbysocial.seedOf
import org.polyfrost.polyplus.client.gui.lobbysocial.socialHover
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PartyVoiceMode
import org.polyfrost.polyplus.client.party.HostJoinRequests
import org.polyfrost.polyplus.client.party.LeaderFollow
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.party.PartyVoiceSettings
import org.polyfrost.polyplus.client.gui.lobbysocial.memberMenuItems
import org.polyfrost.design.ui.components.Text
import kotlinx.coroutines.launch
import androidx.compose.ui.text.style.TextOverflow

private val EntryHead = 30.dp
private val EntryHeadRoom = EntryHead / 16 + 4.dp
private val OverflowWidth = 32.dp
private val TagInviteSize = 22.dp
private val SeatHeight = 60.dp
private val PartyPopupGap = 14.dp
private val PartyActionGap = 6.dp
private val CaptionMinWidth = 40.dp
private const val MAX_INVITE_CARDS = 3
private val CardStackMargin = 24.dp
private val CardStackMinHeight = 96.dp

private const val LEAVE_VOICE = SOCIAL_ASSETS + "log-out-04.svg"
private const val WARNING = "alert-circle"
private const val JOIN_VOICE = "Join voice"

private enum class RosterTier(val width: Dp, val gap: Dp) {
    Full(124.dp, 8.dp),
    Compact(76.dp, 6.dp),
    Heads(EntryHead + EntryHeadRoom * 2, 6.dp),
    ;

    fun span(count: Int): Dp = width * count + gap * (count - 1).coerceAtLeast(0)
}

@Composable
internal fun PartyRoster(host: SocialHost, party: Party, width: Dp) {
    val cells = partyCells(party)
    val tier = RosterTier.entries.firstOrNull { it.span(cells.size) <= width } ?: RosterTier.Heads
    val slot = tier.width + tier.gap
    val shown = if (tier.span(cells.size) <= width) cells else cells.take(((width - OverflowWidth + tier.gap) / slot).toInt().coerceAtLeast(1))
    Row(Modifier.centerVerticallyExact(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(tier.gap)) {
        shown.forEach { cell -> key(cell.id) { PartyEntry(host, party, cell, tier) } }
        if (shown.size < cells.size) Text("+${cells.size - shown.size}", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
    }
}

@Composable
internal fun PartySeats(host: SocialHost, party: Party, columns: Int, inviteSeat: Boolean = false) {
    val cells = partyCells(party)
    val free = inviteSeat && PartyRepository.canInvite(party) && cells.size % columns != 0
    val seats: List<PartyCell?> = if (free) cells + null else cells
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        seats.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { cell ->
                    if (cell == null) {
                        InviteSeat(party, Modifier.weight(1f))
                    } else {
                        key(cell.id) {
                            Box(Modifier.weight(1f).clip(SocialFieldShape).background(SocialControlBackground).padding(10.dp)) {
                                PartyEntry(host, party, cell, RosterTier.Full, Modifier.fillMaxWidth())
                            }
                        }
                    }
                }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun InviteSeat(party: Party, modifier: Modifier) {
    val hover = rememberHoverState()
    AnchoredPopupButton(
        "Invite to party",
        { _, toggle, triggerModifier ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(triggerModifier)
                    .height(SeatHeight)
                    .rowFrame(false, hover.hovered, SocialFieldShape)
                    .border(1.dp, SocialBorderColor, SocialFieldShape)
                    .hoverable(hover.interactionSource)
                    .control("Invite to party", toggle),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            ) {
                ThemedIcon(PartyIcons.INVITE, PolyTheme.current.mutedText, 16.dp)
                Text("Invite", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
        },
        modifier,
        placement = Placement.AboveStart,
        gap = PartyPopupGap,
    ) { InvitePicker(party) }
}

@Composable
private fun PartyEntry(host: SocialHost, party: Party, cell: PartyCell, tier: RosterTier, modifier: Modifier = Modifier.widthIn(max = tier.width)) {
    val compact = tier == RosterTier.Compact
    val hover = rememberHoverState()
    val label = if (cell.leader) "${cell.name}, leader, ${cell.detail}" else "${cell.name}, ${cell.detail}"
    AnchoredPopupButton(
        label,
        { _, toggle, triggerModifier ->
            Row(
                modifier
                    .then(triggerModifier)
                    .height(IntrinsicSize.Max)
                    .rowFrame(false, hover.hovered, PolyTheme.shape(8.dp))
                    .contextMenu { memberMenuItems(host, party, cell) }
                    .hoverable(hover.interactionSource)
                    .then(socialHover(cell.focusName))
                    .control(label, toggle, shape = PolyTheme.shape(8.dp)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
            ) {
                EntryHead(cell, Modifier.centerVerticallyExact().padding(EntryHeadRoom))
                if (tier != RosterTier.Heads) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(cell.name, color = if (cell.speaking) SocialSuccessText else SocialTextPrimary, style = PolyTheme.current.typography.body.copy(fontSize = if (compact) 12.sp else 14.sp, fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                        if (!compact) Text(if (cell.leader) "Leader · ${cell.detail}" else cell.detail, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                    }
                }
            }
        },
        placement = Placement.AboveStart,
        gap = PartyPopupGap,
    ) { close -> MemberPopoverContent(host, party, cell, close) }
}

@Composable
private fun EntryHead(cell: PartyCell, modifier: Modifier) {
    Box(modifier) {
        PlayerFace(playerId = seedOf(cell.id), size = EntryHead, shape = headShape(EntryHead), ring = SocialSuccessColor.takeIf { cell.speaking })
        if (cell.muted) {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 4.dp, y = 4.dp)
                    .size(16.dp)
                    .clip(PolyTheme.shape(5.dp))
                    .background(PolyTheme.current.popupBackground),
                contentAlignment = Alignment.Center,
            ) {
                LobbyIcon("microphone-off-01", SocialDangerText, 11.dp)
            }
        } else {
            PresenceDot(
                cell.self || cell.member?.online == true,
                10.dp,
                Modifier.align(Alignment.BottomEnd).offset(x = 3.dp, y = 3.dp),
                ring = PolyTheme.current.componentBackground,
            )
        }
    }
}

@Composable
internal fun PartyControls(party: Party?, onVoice: (() -> Unit)? = null, popupClearance: Dp = 0.dp) {
    val slot = remember { PartyPopupSlot() }
    val voice by PartyVoice.ui.collectAsState()
    val scope = rememberCoroutineScope()
    Box(Modifier.centerVerticallyExact()) {
        CompositionLocalProvider(LocalPartyPopupSlot provides slot) { PartyActions(party, onVoice) }
        val open = slot.open
        if (open != null) {
            val close = { slot.open = null }
            DisposableEffect(open) {
                onDispose {
                    val trigger = slot.returnFocus
                    slot.returnFocus = null
                    if (trigger != null) scope.launch { runCatching { trigger.requestFocus() } }
                }
            }
            EscapeCloses(close)
            Popup(
                popupPositionProvider = rememberAnchoredPosition(Placement.End, PartyPopupGap + popupClearance),
                onDismissRequest = close,
                properties = PopupProperties(focusable = true),
            ) {
                Announce(
                    when (open) {
                        PartyPopup.Mic -> if (voice.micBlocked) "Can't talk" else "No sound yet"
                        PartyPopup.Invite -> "Invite to party"
                        PartyPopup.Menu -> "Party"
                    },
                )
                when (open) {
                    PartyPopup.Mic -> MicBlockedPopup(voice.blockedNotice.orEmpty(), voice.micBlocked, close)
                    PartyPopup.Invite -> InvitePicker(party)
                    PartyPopup.Menu -> if (party != null) PartyMenu(party, onVoice, close)
                }
            }
        }
    }
}

private enum class PartyPopup { Mic, Invite, Menu }

private class PartyPopupSlot {
    var open by mutableStateOf<PartyPopup?>(null)
    var returnFocus: FocusRequester? = null
}

private val LocalPartyPopupSlot = staticCompositionLocalOf<PartyPopupSlot?> { null }

internal fun partyRosterMinWidth(party: Party?): Dp {
    val heads = RosterTier.Heads
    return if (party != null && PartyRepository.others(party).isNotEmpty()) heads.width + heads.gap + OverflowWidth else heads.width
}

@Composable
internal fun PartyBarLayout(modifier: Modifier, gap: Dp, rosterMin: Dp, roster: @Composable () -> Unit, controls: @Composable () -> Unit) {
    Layout({
        Box { roster() }
        Box { controls() }
    }, modifier) { measurables, constraints ->
        val gapPx = gap.roundToPx()
        val bounded = constraints.hasBoundedWidth
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val controlsMax = if (bounded) maxOf(constraints.maxWidth - rosterMin.roundToPx() - gapPx, measurables[1].minIntrinsicWidth(constraints.maxHeight)).coerceAtMost(constraints.maxWidth) else Constraints.Infinity
        val controlsPlaced = measurables[1].measure(loose.copy(maxWidth = controlsMax))
        val rosterMax = if (bounded) (constraints.maxWidth - controlsPlaced.width - gapPx).coerceAtLeast(0) else Constraints.Infinity
        val rosterPlaced = measurables[0].measure(loose.copy(maxWidth = rosterMax))
        val width = constraints.constrainWidth(rosterPlaced.width + gapPx + controlsPlaced.width)
        val height = constraints.constrainHeight(maxOf(rosterPlaced.height, controlsPlaced.height))
        layout(width, height) {
            rosterPlaced.place(0, (height - rosterPlaced.height) / 2)
            controlsPlaced.place(width - controlsPlaced.width, (height - controlsPlaced.height) / 2)
        }
    }
}

@Composable
internal fun PartyActions(party: Party?, onVoice: (() -> Unit)? = null) {
    val inVoice = party != null && PartyVoice.ui.collectAsState().value.inVoice
    val joinShown = party != null && !inVoice && PartyVoiceSettings.voiceAvailable()
    val policy = remember(joinShown) { PartyActionsPolicy(joinShown) }
    Layout({
        Box { if (party?.settings?.voiceMode == PartyVoiceMode.Proximity) Text("Proximity", Modifier.padding(end = 4.dp), color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false) }
        Box { VoiceButtons(party) }
        Box { if (joinShown) NavIconButton(PartyIcons.MIC, JOIN_VOICE, PartyVoice::join) }
        Box { PartyButtons(party, onVoice) }
    }, measurePolicy = policy)
}

private class PartyActionsPolicy(private val joinShown: Boolean) : MeasurePolicy {
    override fun MeasureScope.measure(measurables: List<Measurable>, constraints: Constraints): MeasureResult {
        val gap = PartyActionGap.roundToPx()
        val loose = constraints.copy(minWidth = 0)
        val bounded = constraints.hasBoundedWidth
        fun room(used: Int) = if (bounded) (constraints.maxWidth - used).coerceAtLeast(0) else Constraints.Infinity
        val buttons = measurables[3].measure(loose)
        val buttonsSpent = if (buttons.width > 0) buttons.width + gap else 0
        val full = measurables[1].measure(loose)
        val voice = if (joinShown && full.width > room(buttonsSpent)) measurables[2].measure(loose) else full
        val captionRoom = room(buttonsSpent + if (voice.width > 0) voice.width + gap else 0)
        val caption = if (captionRoom >= CaptionMinWidth.roundToPx()) measurables[0].measure(loose.copy(maxWidth = captionRoom)) else null
        val row = listOfNotNull(caption, voice, buttons).filter { it.width > 0 }
        val width = constraints.constrainWidth(row.sumOf { it.width } + gap * (row.size - 1).coerceAtLeast(0))
        val height = constraints.constrainHeight(row.maxOfOrNull { it.height } ?: 0)
        return layout(width, height) {
            var x = 0
            row.forEach {
                it.place(x, (height - it.height) / 2)
                x += it.width + gap
            }
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(measurables: List<IntrinsicMeasurable>, height: Int): Int {
        val gap = PartyActionGap.roundToPx()
        val buttons = measurables[3].maxIntrinsicWidth(height)
        val voice = measurables[if (joinShown) 2 else 1].maxIntrinsicWidth(height)
        return listOf(voice, buttons).filter { it > 0 }.let { parts -> parts.sum() + gap * (parts.size - 1).coerceAtLeast(0) }
    }
}

@Composable
internal fun LeaveVoiceButton() {
    NavIconButton(LEAVE_VOICE, "Leave voice", PartyVoice::leave)
}

@Composable
internal fun VoiceButtons(party: Party?, leave: Boolean = true) {
    val voice by PartyVoice.ui.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (party != null && voice.inVoice) {
            if (voice.micBlocked || voice.micSilent) MicBlockedButton(voice.blockedNotice.orEmpty(), voice.micBlocked)
            NavIconButton(
                icon = if (voice.muted) PartyIcons.MIC_OFF else PartyIcons.MIC,
                contentDescription = if (voice.muted) "Unmute" else "Mute",
                onClick = PartyVoice::toggleMute,
                tint = when {
                    voice.muted -> SocialDangerColor
                    voice.talking -> SocialSuccessColor
                    else -> Color.Unspecified
                },
            )
            NavIconButton(
                icon = if (voice.deafened) PartyIcons.HEADPHONES_OFF else PartyIcons.HEADPHONES,
                contentDescription = if (voice.deafened) "Undeafen" else "Deafen",
                onClick = PartyVoice::toggleDeafen,
                tint = if (voice.deafened) SocialDangerColor else Color.Unspecified,
            )
            if (leave) LeaveVoiceButton()
        } else if (party != null && PartyVoiceSettings.voiceAvailable()) {
            TextButton(text = JOIN_VOICE, icon = PartyIcons.MIC, onClick = PartyVoice::join, size = ControlSize.Large, style = ControlStyle.Secondary)
        }
    }
}

@Composable
internal fun PartyButtons(party: Party?, onVoice: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PartyActionGap)) {
        InviteButton(party)
        if (party != null) PartyMenuButton(party, onVoice)
    }
}

@Composable
private fun MicBlockedButton(notice: String, blocked: Boolean) {
    val warning = if (blocked) "Can't talk" else "No sound yet"
    PartyPopupButton(PartyPopup.Mic, WARNING, warning, SocialDangerColor) { close -> MicBlockedPopup(notice, blocked, close) }
}

@Composable
private fun MicBlockedPopup(notice: String, blocked: Boolean, close: () -> Unit) {
    Column(Modifier.width(PartyPopoverWidth).popup().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(if (blocked) "Your microphone is blocked" else "We can't hear your microphone", style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        Text(notice, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
        TextButton(text = "Try again", modifier = Modifier.fillMaxWidth(), size = ControlSize.Large, onClick = {
            close()
            PartyVoice.retryMic()
        })
    }
}

@Composable
internal fun InviteButton(party: Party?) {
    if (!PartyRepository.canInvite(party)) return
    PartyPopupButton(PartyPopup.Invite, PartyIcons.INVITE, "Invite to party") { InvitePicker(party) }
}

@Composable
internal fun SceneTagInvite(player: String) {
    val party by PartyRepository.party.collectAsState()
    val outgoing by PartyRepository.outgoingInvites.collectAsState()
    val current = party
    if (current != null && (current.members.any { PartyRepository.samePlayer(it.player, player) } || !PartyRepository.canInvite(current))) return
    if (outgoing.any { PartyRepository.samePlayer(it.recipient, player) }) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ThemedIcon("check-circle", SocialSuccessColor, 14.dp)
            Text("Invited", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
    } else {
        NavIconButton(PartyIcons.INVITE, "Invite to party", { PartyRepository.invite(player) }, frameSize = TagInviteSize)
    }
}

@Composable
private fun PartyMenuButton(party: Party, onVoice: (() -> Unit)?) {
    PartyPopupButton(PartyPopup.Menu, PartyIcons.MORE, "Party") { close -> PartyMenu(party, onVoice, close) }
}

@Composable
private fun PartyPopupButton(popup: PartyPopup, icon: String, contentDescription: String, tint: Color = Color.Unspecified, content: @Composable (close: () -> Unit) -> Unit) {
    val slot = LocalPartyPopupSlot.current
    if (slot != null) {
        val trigger = remember { FocusRequester() }
        var focused by remember { mutableStateOf(false) }
        DisposableEffect(slot, popup) { onDispose { if (slot.open == popup) slot.open = null } }
        val open = slot.open == popup
        NavIconButton(icon, contentDescription, {
            slot.returnFocus = if (!open && focused) trigger else null
            slot.open = if (open) null else popup
        }, Modifier.focusRequester(trigger).onFocusChanged { focused = it.hasFocus }, tint = tint, active = open, tooltip = if (open) null else contentDescription)
        return
    }
    AnchoredPopupButton(
        contentDescription,
        { open, toggle, triggerModifier ->
            NavIconButton(icon, contentDescription, toggle, triggerModifier, tint = tint, active = open, tooltip = if (open) null else contentDescription)
        },
        placement = Placement.AboveEnd,
        gap = PartyPopupGap,
        content = content,
    )
}

@Composable
internal fun PartyInviteCards(host: SocialHost) {
    val invites by PartyRepository.incomingInvites.collectAsState()
    val hosted = leaderHostedWorld()?.takeUnless { it.dismissed }
    val rejoin = rejoinableWorld()?.takeUnless { hosted?.sessionId == it.sessionId }
    val requests = HostJoinRequests.pending
    if (invites.isEmpty() && LeaderFollow.card == null && rejoin == null && hosted == null && requests.isEmpty()) return
    val shownRequests = requests.takeLast(MAX_INVITE_CARDS)
    val shownInvites = invites.takeLast(MAX_INVITE_CARDS)
    var responding by remember { mutableStateOf(false) }
    var inside by remember { mutableStateOf(false) }
    val controller = Controllers.isActive
    LaunchedEffect(controller) { if (!controller) responding = false }
    if (responding) EscapeCloses { responding = false }
    var space by remember { mutableStateOf<Int?>(null) }
    val above = rememberAbove(alignEnd = true)
    val position = remember(above) { SpaceTrackingPosition(above) { space = it } }
    val density = LocalDensity.current
    val maxHeight = space?.let { with(density) { (it.toDp() - CardStackMargin).coerceAtLeast(CardStackMinHeight) } }
    Popup(
        popupPositionProvider = position,
        onDismissRequest = { responding = false },
        properties = PopupProperties(focusable = responding),
    ) {
        val focus = LocalFocusManager.current
        LaunchedEffect(responding) { if (!responding) focus.clearFocus(force = true) }
        ScrollContainer(
            modifier = if (maxHeight != null) Modifier.heightIn(max = maxHeight) else Modifier,
            scrollbar = false,
            fadingEdges = true,
        ) {
            Column(
                Modifier
                    .controllerAction(ControllerButton.Y, PartyCardText.RESPOND, enabled = !responding, requireFocus = false) { responding = true }
                    .onFocusChanged { inside = it.hasFocus }
                    .focusWhenShown(responding && !inside),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                shownRequests.forEach { request ->
                    key(request.id) { HostJoinRequestCard(request) }
                }
                hosted?.let { LeaderHostingCard(it) }
                rejoin?.let { RejoinWorldCard(it) }
                LeaderMovedCard(host)
                shownInvites.forEach { invite ->
                    key(invite.id) { PartyInviteCard(invite) }
                }
            }
        }
    }
}

private class SpaceTrackingPosition(private val base: PopupPositionProvider, private val onSpace: (Int) -> Unit) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        onSpace(maxOf(anchorBounds.top, windowSize.height - anchorBounds.bottom))
        return base.calculatePosition(anchorBounds, windowSize, layoutDirection, popupContentSize)
    }
}
