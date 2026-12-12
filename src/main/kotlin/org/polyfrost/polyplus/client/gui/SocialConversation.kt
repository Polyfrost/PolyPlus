@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonDefaults
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.emoji.EmojiRegistry
import org.polyfrost.polyplus.client.gui.lobbysocial.LocalSocialLook
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialTimeline
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.size
import org.polyfrost.design.ui.components.control
import org.polyfrost.polyplus.client.gui.lobbysocial.DISABLED_ALPHA
import org.polyfrost.polyplus.client.gui.lobbysocial.InlineNote
import org.polyfrost.polyplus.client.gui.lobbysocial.SHELL_ICONS
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellBusy
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellHead
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellLine
import org.polyfrost.polyplus.client.gui.lobbysocial.seedOf
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.gui.lobbysocial.shellText
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupMessage
import org.polyfrost.polyplus.client.network.http.responses.GroupMessageSessionInvite
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.http.responses.SessionInvite
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.SessionsRepository
import org.polyfrost.polyplus.client.social.SocialJump
import org.polyfrost.polyplus.client.social.SocialJumps
import org.polyfrost.polyplus.client.social.SocialOverlay
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAccessor
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

private const val CHAT_VISIBILITY_POLL_MILLIS = 250L

private val TimelineBottomSlop = 12.dp

private val FlatTextStart = 66.dp

private val ComposerMaxHeight = 120.dp

private const val COMPOSER_MAX_LENGTH = 500

private const val EDIT_EDGE_ALPHA = 0.45f

private fun Modifier.openProfile(player: String): Modifier =
    pointerHoverIcon(PointerIcon.Hand).clickable { SocialJumps.go(SocialJump.Profile(player)) }

internal val LocalComposerFocus = staticCompositionLocalOf<FocusRequester?> { null }

@Composable
internal fun rememberCooldownRemaining(cooldownUntil: String): Long {
    var remaining by remember(cooldownUntil) { mutableStateOf(secondsUntil(cooldownUntil)) }
    LaunchedEffect(cooldownUntil) {
        while (true) {
            remaining = secondsUntil(cooldownUntil)
            if (remaining <= 0) break
            delay(1000)
        }
    }
    return remaining
}

private fun secondsUntil(instant: String): Long = runCatching {
    Duration.between(Instant.now(), Instant.parse(instant)).seconds
}.getOrDefault(0L).coerceAtLeast(0L)

internal fun formatCooldown(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    return when {
        hours > 0 -> "${hours}h ${minutes}m"
        minutes > 0 -> "${minutes}m"
        else -> "${totalSeconds}s"
    }
}

@Composable
internal fun WorldInviteBanner(invite: SessionInvite) {
    val warning = PolyTheme.current.warning
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .clip(SocialPanelShape)
            .background(warning.copy(alpha = 0.12f))
            .border(SocialBorderWidth, warning, SocialPanelShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SocialAvatar(invite.sender, 32.dp)
        Column(Modifier.weight(1f)) {
            Text("${PlayerNamesRepository.displayName(invite.sender)} invited you to their world", style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal))
            Text("Session invite", color = SocialTextSecondary, style = PolyTheme.current.typography.caption)
        }
        TextButton(text = "Decline", onClick = { SessionsRepository.decline(invite) }, modifier = Modifier.height(34.dp))
        TextButton(
            text = "Join",
            icon = SOCIAL_ASSETS + "log-in-04.svg",
            onClick = { SessionsRepository.accept(invite) },
            modifier = Modifier.height(34.dp),
            style = ControlStyle.Primary,
            enabled = true,
        )
    }
}

@Composable
internal fun MessageTimeline(
    modifier: Modifier,
    messages: List<GroupMessage>,
    selfId: String,
    conversationId: Int,
    incomingInvites: List<SessionInvite>,
    isGroup: Boolean,
    context: MessageContext,
) {
    val flat = LocalSocialLook.current.timeline == SocialTimeline.Rows
    val historyStarts by GroupsRepository.historyStarts.collectAsState()
    val showStart = flat && (messages.isEmpty() || conversationId in historyStarts)
    val notes by GroupsRepository.notes.collectAsState()
    val lines = notes[conversationId].orEmpty()
    if (messages.isEmpty() && flat) {
        Column(modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.Bottom) {
            ChatStart(context.group, selfId)
            AddedYouLine(context.group, selfId)
            lines.forEach { GroupNoteRow(it) }
        }
        return
    }
    if (messages.isEmpty()) {
        Column(modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("No messages yet. Say hello!", color = SocialTextSecondary, style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal))
            ChatIntroLine(inset = false)
            AddedYouLine(context.group, selfId)
            lines.forEach { GroupNoteRow(it) }
        }
        return
    }
    FriendsRepository.blocked.collectAsState().value
    FriendsRepository.blockedIds.collectAsState().value
    val failedSends by GroupsRepository.failedSends.collectAsState()
    val scrollState = remember(conversationId) { ScrollState(0) }
    var pinned by remember(conversationId) { mutableStateOf(true) }
    val bottomSlop = with(LocalDensity.current) { TimelineBottomSlop.roundToPx() }
    val maxScroll = scrollState.maxValue
    LaunchedEffect(scrollState) {
        snapshotFlow { scrollState.value }.drop(1).collect { value ->
            pinned = value >= scrollState.maxValue - bottomSlop
        }
    }
    LaunchedEffect(conversationId, maxScroll) {
        if (pinned || scrollState.value >= maxScroll - bottomSlop) {
            pinned = true
            scrollState.scrollTo(maxScroll)
        }
    }
    ConversationReadEffect(conversationId, messages, pinned)
    val density = LocalDensity.current
    var viewport by remember { mutableStateOf(0.dp) }
    ScrollContainer(scrollState, modifier.fillMaxWidth().onSizeChanged { viewport = with(density) { it.height.toDp() } }, scrollbar = false) {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (flat) viewport else 0.dp)
                .padding(horizontal = if (flat) 0.dp else 16.dp, vertical = if (flat) 0.dp else 10.dp)
                .padding(bottom = if (flat) 12.dp else 0.dp),
            verticalArrangement = if (flat) Arrangement.Bottom else Arrangement.spacedBy(4.dp),
        ) {
            if (!flat) ChatIntroLine(inset = false)
            if (showStart) ChatStart(context.group, selfId)
            AddedYouLine(context.group, selfId)
            var lastDate: String? = null
            var lastSender: String? = null
            var nextLine = 0
            messages.forEach { message ->
                val sent = runCatching { Instant.parse(message.sentAt) }.getOrNull()
                while (sent != null && nextLine < lines.size && lines[nextLine].at.isBefore(sent)) {
                    GroupNoteRow(lines[nextLine])
                    nextLine++
                    lastSender = null
                }
                val date = dateSeparatorFor(message.sentAt)
                if (date != lastDate) {
                    if (flat) DayLabel(message.sentAt) else DateSeparator(date)
                    lastDate = date
                    lastSender = null
                }
                val inset = flat || (isGroup && message.sender != selfId)
                val showSender = message.sender != lastSender
                when {
                    context.collapsed(message) -> BlockedLine(context, message, if (flat) FlatTextStart else if (inset) 42.dp else 0.dp)
                    else -> MessageActions(context, message) {
                        if (flat) {
                            MessageRow(message, message.sender == selfId, incomingInvites, showSender = showSender, failed = message.id in failedSends, groupId = conversationId)
                        } else {
                            MessageBubble(
                                message,
                                outgoing = message.sender == selfId,
                                incomingInvites = incomingInvites,
                                showSenderGutter = isGroup && message.sender != selfId,
                                showSender = showSender,
                                failed = message.id in failedSends,
                                groupId = conversationId,
                            )
                        }
                    }
                }
                lastSender = message.sender.takeUnless { context.collapsed(message) }
            }
            lines.drop(nextLine).forEach { GroupNoteRow(it) }
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun GroupNoteRow(note: GroupsRepository.GroupNote) {
    when (note) {
        is GroupsRepository.GroupNote.OwnerChanged -> SystemLineRow("${PlayerNamesRepository.displayName(note.owner)} is now the group owner.", SOCIAL_ASSETS + "users-01.svg")
        is GroupsRepository.GroupNote.NotAdded -> NotAddedBox(note.refused)
        is GroupsRepository.GroupNote.MemberLeft -> {
            val name = PlayerNamesRepository.displayName(note.player)
            val text = note.removedBy?.let { "${PlayerNamesRepository.displayName(it)} removed $name" } ?: "$name left the group"
            SystemLineRow(text, SOCIAL_ASSETS + "log-out-04.svg")
        }
    }
}

@Composable
internal fun ConversationReadEffect(groupId: Int, messages: List<GroupMessage>, atLatest: Boolean) {
    val showing by produceState(false) {
        while (true) {
            value = SocialOverlay.showsChat()
            delay(CHAT_VISIBILITY_POLL_MILLIS)
        }
    }
    val groups by GroupsRepository.groups.collectAsState()
    val seen = atLatest && showing
    val latest = messages.lastOrNull { !GroupsRepository.isPending(it.id) }?.id
    val unread = groups.any { it.id == groupId && it.hasUnread }
    DisposableEffect(groupId) {
        GroupsRepository.conversationShown(groupId)
        onDispose { GroupsRepository.conversationHidden(groupId) }
    }
    DisposableEffect(groupId, seen) {
        if (seen) GroupsRepository.readingStarted(groupId)
        onDispose { if (seen) GroupsRepository.readingStopped(groupId) }
    }
    LaunchedEffect(groupId, seen, latest, unread) {
        if (seen && latest != null) GroupsRepository.markRead(groupId, latest)
    }
}

@Composable
private fun DateSeparator(date: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Divider(Modifier.weight(1f))
        Text(date, color = SocialTextSecondary, style = PolyTheme.current.typography.caption)
        Divider(Modifier.weight(1f))
    }
}

@Composable
private fun DayLabel(sentAt: String) {
    Box(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), contentAlignment = Alignment.Center) {
        ShellLine(dayLabelFor(sentAt), 12.sp, color = shellPalette().faint)
    }
}

@Composable
private fun MessageRow(message: GroupMessage, outgoing: Boolean, incomingInvites: List<SessionInvite>, showSender: Boolean, failed: Boolean, groupId: Int) {
    val invite = message.sessionInvite
    if (invite != null && !message.deleted) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
            InviteMessageCard(message, invite, outgoing, incomingInvites)
            if (message.sentByStaff) StaffSentTag()
        }
        return
    }
    val palette = shellPalette()
    val pending = GroupsRepository.isPending(message.id)
    val hovered = LocalRowHover.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = if (showSender) 6.dp else 1.dp, bottom = if (showSender) 2.dp else 1.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(Modifier.width(36.dp)) {
            if (showSender) {
                ShellHead(seedOf(message.sender), 36.dp, Modifier.padding(top = 2.dp).openProfile(message.sender))
            } else if (hovered) {
                ShellLine(timeFor(message.sentAt), 10.sp, Modifier.fillMaxWidth().padding(top = 4.dp), color = palette.faint, align = TextAlign.End)
            }
        }
        Column(Modifier.weight(1f)) {
            if (showSender) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        PlayerNamesRepository.displayName(message.sender),
                        modifier = Modifier.openProfile(message.sender),
                        color = palette.text,
                        style = shellText(15.sp, 20.sp, FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                    )
                    ShellLine(timeFor(message.sentAt), 11.sp, color = palette.faint)
                }
            }
            if (message.deleted) {
                TombstoneText(message)
            } else {
                Row(Modifier.graphicsLayer { alpha = if (failed) FAILED_ALPHA else if (pending) PENDING_ALPHA else 1f }, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SocialEmojiText(message.content, fontSize = 15.sp, color = palette.text.copy(alpha = palette.text.alpha * BODY_ALPHA), modifier = Modifier.weight(1f, fill = false))
                    EditedMark(message)
                    if (pending && !failed) ShellLine("Sending", 11.sp, Modifier.padding(start = 2.dp, bottom = 3.dp), color = palette.faint)
                }
                if (message.sentByStaff) StaffSentTag()
                if (failed) FailedSendLine(groupId, message.id)
            }
        }
    }
}

internal const val PENDING_ALPHA = 0.5f
internal const val FAILED_ALPHA = 0.6f

@Composable
internal fun FailedSendLine(groupId: Int, messageId: Long) {
    val palette = shellPalette()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellIcon("alert-circle", palette.danger, 12.dp)
        ShellLine("Not sent.", 12.sp, color = palette.danger, line = 18.sp)
        ShellLine("Retry", 12.sp, Modifier.control("Retry", { GroupsRepository.retrySend(groupId, messageId) }), color = palette.link, line = 18.sp)
        ShellLine("·", 12.sp, color = palette.danger, line = 18.sp)
        ShellLine("Delete", 12.sp, Modifier.control("Delete", { GroupsRepository.discardFailedSend(groupId, messageId) }), color = palette.link, line = 18.sp)
    }
}
private const val BODY_ALPHA = 0.92f

@Composable
private fun MessageBubble(
    message: GroupMessage,
    outgoing: Boolean,
    incomingInvites: List<SessionInvite>,
    showSenderGutter: Boolean = false,
    showSender: Boolean = true,
    failed: Boolean = false,
    groupId: Int = 0,
) {
    val invite = message.sessionInvite
    if (invite != null && !message.deleted) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start) {
            InviteMessageCard(message, invite, outgoing, incomingInvites)
            if (message.sentByStaff) StaffSentTag()
        }
        return
    }

    val pending = GroupsRepository.isPending(message.id)
    val pendingAlpha = PolyTheme.current.disabledAlpha
    Row(
        modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = if (pending) pendingAlpha else 1f },
        horizontalArrangement = if (outgoing) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (showSenderGutter) {
            Box(Modifier.width(28.dp).padding(top = if (showSender) 14.dp else 0.dp)) {
                if (showSender) SocialAvatar(message.sender, 28.dp, Modifier.openProfile(message.sender))
            }
            Spacer(Modifier.width(8.dp))
        }
        Column(
            modifier = Modifier.widthIn(max = 340.dp),
            horizontalAlignment = if (outgoing) Alignment.End else Alignment.Start,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (showSenderGutter && showSender) {
                    Text(
                        PlayerNamesRepository.displayName(message.sender),
                        style = PolyTheme.current.typography.small.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                Text(if (pending && !failed) "Sending..." else timeFor(message.sentAt), color = SocialTextSecondary, style = PolyTheme.current.typography.body.copy(fontSize = 10.sp))
                if (!message.deleted) EditedMark(message)
            }
            val shape = ppShapeOf(topStart = 14.dp, topEnd = 14.dp, bottomStart = if (outgoing) 14.dp else 3.dp, bottomEnd = if (outgoing) 3.dp else 14.dp)
            if (message.deleted) {
                Box(Modifier.clip(shape).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 12.dp, vertical = 8.dp)) {
                    TombstoneText(message)
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(shape)
                        .background(if (outgoing) PolyTheme.accent.copy(alpha = 0.85f) else SocialCardBackground),
                ) {
                    Box(Modifier.matchParentSize().border(SocialBorderWidth, if (outgoing) PolyTheme.accent else SocialBorderColor, shape))
                    Box(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        SocialEmojiText(message.content, fontSize = 14.sp, color = if (outgoing) PolyTheme.current.accentTextColor else SocialTextPrimary)
                    }
                }
                if (message.sentByStaff) StaffSentTag()
                if (failed) FailedSendLine(groupId, message.id)
            }
        }
    }
}

@Composable
private fun InviteMessageCard(
    message: GroupMessage,
    invite: GroupMessageSessionInvite,
    outgoing: Boolean,
    incomingInvites: List<SessionInvite>,
) {
    val live = incomingInvites.firstOrNull { it.id == invite.id }
    val warning = PolyTheme.current.warning

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(SocialPanelShape)
            .background(warning.copy(alpha = 0.12f))
            .border(SocialBorderWidth, warning, SocialPanelShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SocialAvatar(message.sender, 32.dp)
        Column(Modifier.weight(1f)) {
            Text(
                if (outgoing) "You invited them to your world" else "${PlayerNamesRepository.displayName(message.sender)} invited you to their world",
                style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal),
            )
            Text(
                when (invite.status) {
                    "accepted" -> "Accepted"
                    "declined" -> "Declined"
                    "expired" -> "Expired"
                    else -> "Session invite"
                },
                color = SocialTextSecondary,
                style = PolyTheme.current.typography.caption,
            )
        }
        if (!outgoing && live != null) {
            TextButton(text = "Decline", onClick = { SessionsRepository.decline(live) }, modifier = Modifier.height(34.dp))
            TextButton(
                text = if (live.status == "accepted") "Re-join" else "Join",
                icon = SOCIAL_ASSETS + "log-in-04.svg",
                onClick = { SessionsRepository.accept(live) },
                modifier = Modifier.height(34.dp),
                style = ControlStyle.Primary,
                enabled = true,
            )
        }
    }
}

@Composable
internal fun MessageComposer(
    placeholder: String,
    disabledReason: String? = null,
    context: MessageContext? = null,
    messages: List<GroupMessage> = emptyList(),
    lock: ComposerLock? = null,
    onSend: (String) -> Unit,
) {
    var draftValue by remember { mutableStateOf(TextFieldValue("")) }
    var editValue by remember { mutableStateOf(TextFieldValue("")) }
    val flat = LocalSocialLook.current.timeline == SocialTimeline.Rows
    if (lock != null) {
        LockedComposer(lock, flat)
        return
    }
    val disabled = disabledReason != null
    val edit = context?.edit
    val editing = edit?.editing
    fun composerValue() = if (editing != null) editValue else draftValue
    fun setComposerValue(next: TextFieldValue) {
        if (editing != null) editValue = next else draftValue = next
    }
    val ready = !disabled && composerValue().text.isNotBlank()
    val focus = LocalComposerFocus.current ?: remember { FocusRequester() }
    val groupId = context?.group?.id
    val tooFastHeld by GroupsRepository.tooFast.collectAsState()
    val tooFast = groupId?.let { tooFastHeld[it] }
    val actionErrors by GroupsRepository.actionErrors.collectAsState()
    val actionError = groupId?.let { actionErrors[it] }
    HeldDraftEffect(groupId, draftValue.text) { draftValue = TextFieldValue(it, TextRange(it.length)) }
    val loadText = edit?.loadText
    LaunchedEffect(loadText) {
        if (loadText != null) {
            editValue = TextFieldValue(loadText, TextRange(loadText.length))
            edit?.loadText = null
            runCatching { focus.requestFocus() }
        }
    }
    val clear = { setComposerValue(TextFieldValue("")) }
    val cancelEdit = {
        edit?.finish()
        clear()
    }
    val trySend = {
        if (!disabled && composerValue().text.isNotBlank() && (tooFast == null || editing != null)) {
            val text = EmojiRegistry.toShortcodes(composerValue().text.trim())
            if (editing != null && context != null) {
                when {
                    context.edit.windowClosed -> Unit
                    text == editing.content -> cancelEdit()
                    else -> submitEdit(context, editing, text, clear)
                }
            } else {
                onSend(text)
                clear()
            }
        }
    }
    val sendAsNew = {
        if (composerValue().text.isNotBlank()) onSend(EmojiRegistry.toShortcodes(composerValue().text.trim()))
        cancelEdit()
    }
    val insertNewline = {
        val current = composerValue()
        val selection = current.selection
        if (current.text.length - (selection.max - selection.min) < COMPOSER_MAX_LENGTH) {
            setComposerValue(TextFieldValue(current.text.replaceRange(selection.min, selection.max, "\n"), TextRange(selection.min + 1)))
        }
    }
    val enterKeys = Modifier.onPreviewKeyEvent { event ->
        val enter = event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)
        if (enter && !disabled) {
            if (event.isShiftPressed) insertNewline() else trySend()
        }
        val down = event.type == KeyEventType.KeyDown
        when {
            enter -> true
            down && event.key == Key.Escape && editing != null -> {
                cancelEdit()
                true
            }
            down && event.key == Key.DirectionUp && editing == null && composerValue().text.isEmpty() && context != null -> {
                lastEditable(messages, context)?.let(context.edit::start) != null
            }
            else -> false
        }
    }
    val emoji: @Composable () -> Unit = {
        EmojiPickerButton { alias ->
            if (!disabled) {
                val insert = ":$alias:"
                val text = composerValue().text + insert
                if (text.length <= COMPOSER_MAX_LENGTH) setComposerValue(TextFieldValue(text, TextRange(text.length)))
            }
        }
    }
    val fieldPlaceholder = if (disabled) "Message unavailable" else placeholder
    Column(Modifier.fillMaxWidth()) {
        if (disabledReason != null) {
            Text(disabledReason, modifier = Modifier.padding(horizontal = if (flat) 16.dp else 12.dp, vertical = 4.dp), color = SocialTextSecondary, style = PolyTheme.current.typography.caption)
        }
        if (actionError != null && groupId != null) {
            InlineNote("alert-circle", actionError, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp), onClose = { GroupsRepository.clearActionError(groupId) })
        }
        val held = tooFast != null && editing == null
        if (editing != null && edit != null) EditBanner(edit.windowClosed, flat, sendAsNew, cancelEdit) else if (held) TooFastBar()
        if (flat) {
            val palette = shellPalette()
            val editingShape = if (editing != null || held) ppShapeOf(bottomStart = 10.dp, bottomEnd = 10.dp) else PolyTheme.shape(10.dp)
            val edge = when {
                held -> ShellBusy.copy(alpha = EDIT_EDGE_ALPHA)
                editing == null -> palette.line
                edit?.windowClosed == true -> ShellBusy.copy(alpha = EDIT_EDGE_ALPHA)
                else -> palette.accent.copy(alpha = EDIT_EDGE_ALPHA)
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                    .heightIn(min = 46.dp)
                    .clip(editingShape)
                    .background(palette.raise)
                    .border(1.dp, edge, editingShape)
                    .padding(start = 12.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                EmojiPickerButton(icon = SHELL_ICONS + "face-smile.svg", tint = palette.faint, iconSize = 20.dp) { alias ->
                    if (!disabled) {
                        val text = composerValue().text + ":$alias:"
                        if (text.length <= COMPOSER_MAX_LENGTH) setComposerValue(TextFieldValue(text, TextRange(text.length)))
                    }
                }
                TextField(
                    value = composerValue(),
                    onValueChange = { if (!disabled) setComposerValue(it) },
                    modifier = Modifier.weight(1f).heightIn(max = ComposerMaxHeight).then(enterKeys),
                    placeholder = fieldPlaceholder,
                    singleLine = false,
                    maxLength = COMPOSER_MAX_LENGTH,
                    framed = false,
                    fontSize = 15.sp,
                    focusRequester = focus,
                )
                val goShape = PolyTheme.shape(7.dp)
                Box(
                    Modifier
                        .size(36.dp)
                        .graphicsLayer { alpha = if (disabled || held || (edit?.windowClosed == true && editing != null)) DISABLED_ALPHA else 1f }
                        .clip(goShape)
                        .background(palette.accent)
                        .control(if (editing != null) "Save" else "Send", trySend, shape = goShape),
                    contentAlignment = Alignment.Center,
                ) {
                    ShellIcon(if (editing != null) "check" else "chevron-right", Color.White, 16.dp)
                }
            }
            return@Column
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).padding(bottom = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            TextField(
                value = composerValue(),
                onValueChange = { if (!disabled) setComposerValue(it) },
                modifier = Modifier.weight(1f).heightIn(max = ComposerMaxHeight).then(enterKeys),
                size = ControlSize.Large,
                placeholder = fieldPlaceholder,
                leadingIcon = SOCIAL_ASSETS + "edit-02.svg",
                singleLine = false,
                maxLength = COMPOSER_MAX_LENGTH,
                fontSize = 14.sp,
                focusRequester = focus,
            )
            emoji()
            val sendShape = IconButtonDefaults.shape(IconButtonStyle.Ghost)
            IconButton(
                icon = SOCIAL_ASSETS + "chevron-right.svg",
                contentDescription = "Send",
                onClick = trySend,
                modifier = if (ready) Modifier.clip(sendShape).background(PolyTheme.accent.asSocialSelected) else Modifier,
                tooltipPlacement = TooltipPlacement.BelowStart,
                tint = if (ready) PolyTheme.accent else SocialTextSecondary,
                shape = sendShape,
                frameSize = 34.dp,
            )
        }
    }
}

@Composable
internal fun HeldDraftEffect(groupId: Int?, draft: String, restore: (String) -> Unit) {
    val heldDrafts by GroupsRepository.heldDrafts.collectAsState()
    val heldDraft = groupId?.let { heldDrafts[it] }
    var keepingDraft by remember(groupId) { mutableStateOf(false) }
    LaunchedEffect(groupId, heldDraft) {
        if (heldDraft == null) {
            keepingDraft = false
            return@LaunchedEffect
        }
        if (heldDraft != draft) restore(if (keepingDraft || draft.isBlank()) heldDraft else "$heldDraft\n$draft")
        keepingDraft = true
    }
    LaunchedEffect(groupId, draft, keepingDraft) {
        if (keepingDraft && groupId != null) GroupsRepository.updateHeldDraft(groupId, draft)
    }
}

internal inline fun conversationTitle(group: GroupSummary, selfId: String, nameOf: (String) -> String): String {
    if (group.kind == GroupKind.Party) return "Party"
    if (group.kind == GroupKind.Group) {
        val name = group.name
        if (name != null) return name
        val others = group.members.filterNot { it == selfId }
        if (others.isEmpty()) return "Group"
        val joined = StringBuilder()
        for (id in others) {
            if (joined.isNotEmpty()) joined.append(", ")
            joined.append(nameOf(id))
        }
        return joined.toString()
    }
    val other = group.members.firstOrNull { it != selfId } ?: return "You"
    return nameOf(other)
}

private val SAME_YEAR_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d")
private val OTHER_YEAR_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

private fun calendarDay(sent: ZonedDateTime): String =
    (if (sent.year == LocalDate.now(sent.zone).year) SAME_YEAR_DAY else OTHER_YEAR_DAY).format(sent)

private fun dateSeparatorFor(sentAt: String): String = runCatching {
    calendarDay(Instant.parse(sentAt).atZone(ZoneId.systemDefault()))
}.getOrDefault(sentAt.take(10))

private fun dayLabelFor(sentAt: String): String = runCatching {
    val sent = Instant.parse(sentAt).atZone(ZoneId.systemDefault())
    when (ChronoUnit.DAYS.between(sent.toLocalDate(), LocalDate.now(sent.zone))) {
        0L -> "Today"
        1L -> "Yesterday"
        else -> calendarDay(sent)
    }
}.getOrDefault(sentAt.take(10))

private val MESSAGE_CLOCK: DateTimeFormatter = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
    .withLocale(Locale.getDefault(Locale.Category.FORMAT))
    .withZone(ZoneId.systemDefault())

internal fun messageClock(time: TemporalAccessor): String =
    MESSAGE_CLOCK.format(time).replace('\u202F', ' ').replace('\u00A0', ' ')

internal fun timeFor(sentAt: String): String = runCatching { messageClock(Instant.parse(sentAt)) }.getOrDefault("")

internal fun editedLabel(editedAt: String): String {
    val day = when (val label = dayLabelFor(editedAt)) {
        "Today", "Yesterday" -> label.lowercase()
        else -> "on $label"
    }
    return "Edited $day at ${timeFor(editedAt)}"
}
