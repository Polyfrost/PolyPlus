@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbyshell

import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipPlacement
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.AnimationVector2D
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.constrain
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.polyplus.client.emoji.EmojiRegistry
import org.polyfrost.polyplus.client.gui.EmojiPickerButton
import org.polyfrost.polyplus.client.gui.ConversationEdit
import org.polyfrost.polyplus.client.gui.HeldDraftEffect
import org.polyfrost.polyplus.client.gui.MessageContext
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.TOO_FAST_TEXT
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.ThemedIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.ChatLines
import org.polyfrost.polyplus.client.gui.lobbysocial.ConversationChip
import org.polyfrost.polyplus.client.gui.lobbysocial.InlineNote
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialPageState
import org.polyfrost.polyplus.client.gui.lobbysocial.directLock
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialChatLink
import org.polyfrost.polyplus.client.gui.lobbysocial.cooldownReason
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberPartyConversation
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import kotlinx.coroutines.launch
import org.polyfrost.design.ui.components.Text
import androidx.compose.ui.text.style.TextOverflow

private const val MESSAGE_LIMIT = 500

private val BarPadding = 12.dp
private val BarGap = 12.dp
private val BarHeadSize = 30.dp
private val DockCloseSize = 28.dp

@Composable
internal fun PlayerBar(lobby: LobbyShell, modifier: Modifier, fill: Boolean = false) {
    val party by PartyRepository.party.collectAsState()
    Row(
        modifier.height(LobbyLayout.BarHeight).panel().padding(start = (LobbyLayout.BarHeight - BarHeadSize) / 2, end = BarPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PartyBarLayout(
            Modifier.weight(1f, fill = fill),
            BarGap,
            partyRosterMinWidth(party),
            roster = {
                BoxWithConstraints {
                    val current = party
                    if (current != null) PartyRoster(lobby, current, maxWidth) else SoloRoster()
                }
            },
            controls = { PartyControls(party) },
        )
        PartyInviteCards(lobby)
    }
}

@Composable
private fun SoloRoster() {
    BarEntry(ClientPlatform.localPlayerName(), "You") { PlayerHead(playerId = ClientPlatform.localPlayerUuid(), size = BarHeadSize, modifier = Modifier.centerVerticallyExact(), shape = headShape(BarHeadSize)) }
}

@Composable
private fun BarEntry(name: String, detail: String, head: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxHeight(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        head()
        Column(lobbyHover(name).weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            Text(detail, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
    }
}

@Composable
internal fun ChatPanel(open: Boolean, width: Dp, fill: Boolean, onOpenSocial: () -> Unit) {
    val party by PartyRepository.party.collectAsState()
    val partyChat = party?.chatGroupId?.let { rememberPartyConversation(it) }
    val active = SocialChatLink.active ?: partyChat
    val conversation = active.takeIf { open }
    val draftId = active?.id
    val draft = draftId?.let(GroupsRepository::draft).orEmpty()
    val setDraft = { text: String -> if (draftId != null) GroupsRepository.setDraft(draftId, text) }
    HeldDraftEffect(conversation?.id, draft, setDraft)
    val lines = conversation?.lines().orEmpty()
    val resize = Motion.spec(spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow, IntSize.VisibilityThreshold))
    val size = if (conversation != null) {
        Modifier.width(width).height(LobbyLayout.ChatHeight)
    } else {
        Modifier.then(if (fill) Modifier.width(width) else Modifier.widthIn(max = width)).height(LobbyLayout.BarHeight)
    }
    Column(
        Modifier.panel().springResize(resize, followWidth = fill).then(size).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (conversation == null) {
            Row(Modifier.fillMaxHeight(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemedIcon("text", PolyTheme.current.mutedText, 16.dp)
                Text("Press Enter to open Social", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
            return@Column
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConversationChip(conversation)
            if (conversation !== partyChat) {
                Spacer(Modifier.weight(1f))
                DockCloseButton()
            }
        }
        val groups by GroupsRepository.groups.collectAsState()
        val group = groups.firstOrNull { it.id == conversation.id }
            ?: party?.takeIf { it.chatGroupId == conversation.id }?.let { current -> GroupSummary(conversation.id, GroupKind.Party, members = current.members.map { it.player }) }
        val selfId = ChatIdentity.selfId()
        val edit = remember(conversation.id) { ConversationEdit() }
        val context = group?.let { remember(it, selfId, edit) { MessageContext(it, selfId, edit) } }
        ChatLines(lines, conversation.id, context, Modifier.weight(1f).fillMaxWidth())
        val lock = group?.let { directLock(it, selfId) }
        if (lock != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TextField(
                    value = "",
                    onValueChange = { },
                    modifier = Modifier.weight(1f),
                    placeholder = lock.text,
                    enabled = false,
                    size = ControlSize.Large,
                    fontSize = 14.sp,
                )
                val action = lock.action
                if (lock.actionLabel != null && action != null) {
                    val act = {
                        action()
                        if (SocialPageState.dialogOpen) onOpenSocial()
                    }
                    val icon = lock.actionIcon
                    if (icon != null) TextButton(lock.actionLabel, SOCIAL_ASSETS + "$icon.svg", act) else TextButton(lock.actionLabel, act)
                }
            }
            return@Column
        }
        val cooldown = cooldownReason(conversation.id)
        val tooFastHeld by GroupsRepository.tooFast.collectAsState()
        val tooFast = conversation.id in tooFastHeld
        if (tooFast) InlineNote("clock", TOO_FAST_TEXT)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            TextField(
                value = draft,
                onValueChange = { if (cooldown == null) setDraft(it) },
                modifier = Modifier.weight(1f),
                placeholder = cooldown ?: "Message ${conversation.title}",
                invalid = tooFast,
                maxLength = MESSAGE_LIMIT,
                size = ControlSize.Large,
                fontSize = 14.sp,
                onSubmit = {
                    val text = draft.trim()
                    if (cooldown == null && !tooFast && text.isNotEmpty()) {
                        conversation.send(EmojiRegistry.toShortcodes(text))
                        setDraft("")
                    }
                },
            )
            EmojiPickerButton { alias ->
                val insert = ":$alias:"
                if (cooldown == null && draft.length + insert.length <= MESSAGE_LIMIT) setDraft(draft + insert)
            }
        }
    }
}

private class PanelSize {
    var anim: Animatable<IntSize, AnimationVector2D>? = null
}

@Composable
private fun Modifier.springResize(spec: AnimationSpec<IntSize>, followWidth: Boolean): Modifier {
    val scope = rememberCoroutineScope()
    val state = remember { PanelSize() }
    return clipToBounds().layout { measurable, constraints ->
        val targetWidth = constraints.constrainWidth(measurable.maxIntrinsicWidth(constraints.maxHeight))
        val anim = state.anim
        val shownWidth = if (followWidth) targetWidth else constraints.constrainWidth(anim?.value?.width ?: targetWidth)
        val placeable = measurable.measure(constraints.copy(minWidth = shownWidth, maxWidth = shownWidth))
        val target = IntSize(if (followWidth) 0 else targetWidth, placeable.height)
        val current = if (anim == null) {
            state.anim = Animatable(target, IntSize.VectorConverter, IntSize.VisibilityThreshold)
            IntSize(shownWidth, placeable.height)
        } else {
            if (anim.targetValue != target) scope.launch { anim.animateTo(target, spec) }
            IntSize(shownWidth, anim.value.height)
        }
        val shown = constraints.constrain(current)
        layout(shown.width, shown.height) { placeable.place(0, shown.height - placeable.height) }
    }
}

@Composable
private fun DockCloseButton() {
    IconButton(
        icon = LobbyIcons.CLOSE,
        contentDescription = "Close conversation",
        onClick = SocialChatLink::close,
        style = IconButtonStyle.Framed,
        danger = true,
        dangerColor = SocialDangerText,
        tooltipPlacement = TooltipPlacement.BelowStart,
        restTint = SocialTextPrimary,
        frameSize = DockCloseSize,
    )
}
