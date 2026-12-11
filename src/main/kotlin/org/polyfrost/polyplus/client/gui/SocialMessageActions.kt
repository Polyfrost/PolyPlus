@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.LinkText
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuEntry
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.MenuSeparator
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcon
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyUserTheme
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialChatLink
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialDialog
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialPageState
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellBusy
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButtonKind
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellHead
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellLine
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellMenu
import org.polyfrost.polyplus.client.gui.lobbysocial.ToolButton
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberHoverSource
import org.polyfrost.polyplus.client.gui.lobbysocial.seedOf
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.gui.lobbysocial.shellText
import org.polyfrost.polyplus.client.gui.lobbysocial.socialContextMenu
import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.responses.DEFAULT_EDIT_WINDOW_SECS
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupMessage
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.http.responses.MessageDeletedBy
import org.polyfrost.polyplus.client.network.http.responses.RefusedGroupAdd
import org.polyfrost.polyplus.client.network.http.socialFailure
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.time.Duration
import java.time.Instant
//? if = 1.8.9 {
/*import net.minecraft.client.gui.screens.Screen
*///?}

internal object EditWindow {
    @Volatile
    var seconds = DEFAULT_EDIT_WINDOW_SECS

    val minutes: Long
        get() = ((seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).coerceAtLeast(1)
}
private const val SECONDS_PER_MINUTE = 60L
private const val REPORTABLE_AFTER_DELETE_DAYS = 30L

internal class ConversationEdit {
    var editing by mutableStateOf<GroupMessage?>(null)
        private set
    var windowClosed by mutableStateOf(false)
    var loadText by mutableStateOf<String?>(null)

    fun start(message: GroupMessage) {
        editing = message
        windowClosed = false
        loadText = message.content
    }

    fun finish() {
        editing = null
        windowClosed = false
    }
}

internal enum class ChatModerator { None, Owner, PartyLeader }

internal class MessageContext(
    val group: GroupSummary,
    val selfId: String,
    val edit: ConversationEdit,
) {
    val moderator: ChatModerator
        get() = when {
            group.kind == GroupKind.Group && group.owner != null && PartyRepository.samePlayer(group.owner, selfId) -> ChatModerator.Owner
            group.kind == GroupKind.Party && PartyRepository.party.value?.let { it.chatGroupId == group.id && PartyRepository.samePlayer(it.leader, selfId) } == true ->
                ChatModerator.PartyLeader
            else -> ChatModerator.None
        }

    val revealed = mutableStateListOf<Long>()

    fun mine(message: GroupMessage): Boolean = PartyRepository.samePlayer(message.sender, selfId)

    fun collapsed(message: GroupMessage): Boolean =
        group.kind != GroupKind.Dm && message.id !in revealed && !mine(message) && FriendsRepository.isBlocked(message.sender)
}

internal fun editMinutesLeft(message: GroupMessage, now: Instant = Instant.now()): Long? {
    val sent = runCatching { Instant.parse(message.sentAt) }.getOrNull() ?: return null
    val left = Duration.ofSeconds(EditWindow.seconds).minus(Duration.between(sent, now))
    if (left.isNegative || left.isZero) return null
    return (left.toMinutes() + 1).coerceAtMost(EditWindow.minutes)
}

internal fun reportableAfterDelete(message: GroupMessage, now: Instant = Instant.now()): Boolean {
    val deleted = message.deletedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return true
    return Duration.between(deleted, now) < Duration.ofDays(REPORTABLE_AFTER_DELETE_DAYS)
}

internal fun lastEditable(messages: List<GroupMessage>, context: MessageContext): GroupMessage? =
    messages.lastOrNull { context.mine(it) && !it.deleted && it.sessionInvite == null && !GroupsRepository.isPending(it.id) }
        ?.takeIf { editMinutesLeft(it) != null }

internal fun messageMenuItems(context: MessageContext, message: GroupMessage): List<MenuEntry> {
    if (GroupsRepository.isPending(message.id)) return emptyList()
    val mine = context.mine(message)
    val entries = ArrayList<MenuEntry>()
    if (message.deleted) {
        if (!mine && reportableAfterDelete(message)) entries += reportItem(context, message)
        return entries
    }
    entries += MenuAction("Copy", { copyText(message.content) }, icon = SOCIAL_ASSETS + "copy-01.svg")
    if (mine && message.sessionInvite == null) {
        val left = editMinutesLeft(message)
        entries += MenuAction(
            "Edit",
            { context.edit.start(message) },
            icon = SOCIAL_ASSETS + "edit-02.svg",
            shortcutHint = if (left != null) "$left min left" else "Only for ${EditWindow.minutes} min",
            enabled = left != null,
            disabledReason = if (left == null) "You can only edit a message for ${EditWindow.minutes} minutes after sending it." else null,
        )
    }
    val moderator = context.moderator
    val deleteDetail = when {
        mine -> null
        moderator == ChatModerator.Owner -> "Owner"
        moderator == ChatModerator.PartyLeader -> "Leader"
        else -> return entries + MenuSeparator + reportItem(context, message)
    }
    if (mine) entries += MenuSeparator
    entries += MenuAction(
        "Delete",
        { confirmDelete(context, message, moderator, mine) },
        icon = SOCIAL_ASSETS + "trash-01.svg",
        shortcutHint = deleteDetail,
        danger = true,
        dangerColor = KitDangerColor,
    )
    if (!mine) {
        entries += MenuSeparator
        entries += reportItem(context, message)
    }
    return entries
}

private fun reportItem(context: MessageContext, message: GroupMessage): MenuAction =
    MenuAction("Report", { SocialPageState.open(SocialDialog.Report(ReportRequest(message.sender, context.group.id, setOf(message.id)))) }, icon = SOCIAL_ASSETS + "flag-01.svg")

private fun confirmDelete(context: MessageContext, message: GroupMessage, moderator: ChatModerator, mine: Boolean) {
    val group = context.group
    val name = PlayerNamesRepository.nameOr(message.sender)
    val request = when {
        mine -> DeleteRequest(group.id, message, MessageDeletedBy.Sender, "Delete message?", "It's removed for everyone in this chat.")
        moderator == ChatModerator.Owner -> DeleteRequest(
            group.id,
            message,
            MessageDeletedBy.Owner,
            "Delete $name's message?",
            "Everyone in ${group.name?.takeIf { it.isNotBlank() } ?: "this group"} will see that the group owner deleted it.",
        )
        moderator == ChatModerator.PartyLeader -> DeleteRequest(
            group.id,
            message,
            MessageDeletedBy.PartyLeader,
            "Delete $name's message?",
            "Everyone in the party will see that the party leader deleted it.",
        )
        else -> return
    }
    SocialPageState.open(SocialDialog.DeleteMessage(request))
}

internal class DeleteRequest(val groupId: Int, val message: GroupMessage, val by: MessageDeletedBy, val title: String, val text: String)

@Composable
internal fun DeleteMessageDialog(request: DeleteRequest, onDismiss: () -> Unit) {
    val message = request.message
    ModalDialog(
        onDismiss,
        width = 420.dp,
        title = { DialogTitle(request.title) },
        buttons = {
            ShellButton("Cancel", onDismiss)
            ShellButton(
                "Delete",
                {
                    GroupsRepository.deleteMessage(request.groupId, message.id, request.by)
                    onDismiss()
                },
                kind = ShellButtonKind.Danger,
            )
        },
    ) {
        val palette = shellPalette()
        val quoteShape = PolyTheme.shape(10.dp)
        Text(request.text, color = palette.sub, style = shellText(14.sp, 21.sp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(quoteShape)
                .background(palette.raise)
                .border(1.dp, palette.line, quoteShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShellHead(seedOf(message.sender), 40.dp)
            Column(Modifier.weight(1f)) {
                Text(PlayerNamesRepository.displayName(message.sender), color = palette.text, style = shellText(13.sp, 20.sp, FontWeight.SemiBold))
                Text(message.content, color = palette.text, style = shellText(14.sp, 20.sp), maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (request.by == MessageDeletedBy.Sender) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShellIcon("info", palette.sub, 14.dp, Modifier.padding(top = 1.dp))
                Text(
                    "Polyfrost keeps deleted messages for 30 days in case someone reports them, then erases them.",
                    color = palette.sub,
                    style = shellText(12.sp, 17.sp),
                )
            }
        }
    }
}

@Composable
internal fun BlockDialog(dialog: SocialDialog.Block, onDismiss: () -> Unit) {
    val name = dialog.name
    ModalDialog(
        onDismiss,
        width = 460.dp,
        title = { DialogTitle("Block $name?") },
        buttons = {
            ShellButton("Cancel", onDismiss)
            ShellButton(
                "Block",
                {
                    dialog.onBlock()
                    onDismiss()
                },
                kind = ShellButtonKind.Danger,
            )
        },
    ) {
        val palette = shellPalette()
        Text("We don't tell $name.", color = palette.sub, style = shellText(14.sp, 21.sp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (dialog.friend) BlockPoint("user-minus-01", "$name is removed from your friends.")
            BlockPoint("message-x-square", "Neither of you can message, call or invite the other.")
            BlockPoint("eye-off", "You won't see each other's profiles, pop-ups or Recently played with entries.")
        }
    }
}

@Composable
private fun BlockPoint(icon: String, text: String) {
    val palette = shellPalette()
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ShellIcon(icon, palette.sub, 16.dp, Modifier.padding(top = 1.dp))
        Text(text, color = palette.text, style = shellText(13.sp, 19.sp))
    }
}

@Composable
internal fun NoticeDialog(dialog: SocialDialog.Notice, onDismiss: () -> Unit) {
    ModalDialog(
        onDismiss,
        width = 400.dp,
        title = { DialogTitle(dialog.title) },
        buttons = { ShellButton("OK", onDismiss, kind = ShellButtonKind.Primary) },
    ) {
        Text(dialog.text, color = shellPalette().sub, style = shellText(14.sp, 21.sp))
    }
}

@Composable
internal fun UnblockDialog(dialog: SocialDialog.Unblock, onDismiss: () -> Unit) {
    val name = dialog.name
    ModalDialog(
        onDismiss,
        width = 460.dp,
        title = { DialogTitle("Unblock $name?") },
        buttons = {
            ShellButton("Cancel", onDismiss)
            ShellButton(
                "Unblock",
                {
                    dialog.onUnblock()
                    onDismiss()
                },
                kind = ShellButtonKind.Primary,
            )
        },
    ) {
        Text(
            "$name can see your profile and send you friend requests again. You won't be friends again unless one of you sends a request and the other accepts.",
            color = shellPalette().sub,
            style = shellText(14.sp, 21.sp),
        )
    }
}

private fun copyText(text: String) {
    runCatching {
        //? if > 1.8.9 {
        Minecraft.getInstance().keyboardHandler.setClipboard(text)
        //?} else {
        /*Screen.setClipboard(text)
        *///?}
    }
}

private val EDIT_BAR_WIDTH = 2.dp

internal val LocalRowHover = compositionLocalOf { false }

@Composable
internal fun MessageActions(context: MessageContext, message: GroupMessage, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val palette = shellPalette()
    val source = rememberHoverSource()
    val hovered by source.collectIsHoveredAsState()
    var menuOpen by remember { mutableStateOf(false) }
    val editing = context.edit.editing?.id == message.id
    val pending = GroupsRepository.isPending(message.id)
    val accent = palette.accent
    val fill = when {
        editing -> accent.copy(alpha = 0.10f)
        (hovered || menuOpen) && !pending -> palette.hover
        else -> Color.Transparent
    }
    val bar = if (editing) Modifier.drawBehind { drawRect(accent, size = Size(EDIT_BAR_WIDTH.toPx(), size.height)) } else Modifier
    Box(
        modifier
            .fillMaxWidth()
            .background(fill)
            .then(bar)
            .hoverable(source)
            .then(if (pending) Modifier else Modifier.socialContextMenu { messageMenuItems(context, message) }),
    ) {
        CompositionLocalProvider(LocalRowHover provides (hovered || menuOpen)) { content() }
        if ((hovered || menuOpen) && !pending && !message.deleted) {
            val toolShape = PolyTheme.shape(8.dp)
            Box(Modifier.matchParentSize()) {
                Row(
                    Modifier
                        .align(Alignment.TopEnd)
                        .wrapContentSize(Alignment.TopEnd, unbounded = true)
                        .offset(y = (-16).dp)
                        .padding(end = 16.dp)
                        .clip(toolShape)
                        .background(palette.popup)
                        .border(1.dp, palette.line, toolShape)
                        .padding(2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (context.mine(message) && editMinutesLeft(message) != null) {
                        ToolButton("edit-02", "Edit", { context.edit.start(message) }, size = 30.dp, iconSize = 16.dp)
                    }
                    Box {
                        ToolButton("dots-vertical", "Message options", { menuOpen = !menuOpen }, on = menuOpen, size = 30.dp, iconSize = 16.dp)
                        if (menuOpen) {
                            EscapeCloses { menuOpen = false }
                            Popup(
                                popupPositionProvider = rememberAnchoredPosition(Placement.AboveEnd, 4.dp),
                                onDismissRequest = { menuOpen = false },
                                properties = PopupProperties(focusable = true),
                            ) {
                                ShellMenu(messageMenuItems(context, message), { menuOpen = false }, Modifier.width(220.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TombstoneText(message: GroupMessage) {
    val faint = shellPalette().faint
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellIcon("trash-01", faint, 14.dp)
        Text((message.deletedBy ?: MessageDeletedBy.Sender).tombstone, color = faint, style = shellText(14.sp, 22.sp))
    }
}

@Composable
internal fun BlockedLine(context: MessageContext, message: GroupMessage, start: Dp) {
    Row(
        Modifier.fillMaxWidth().padding(start = start, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val palette = shellPalette()
        ShellIcon("slash-circle", palette.faint, 14.dp)
        Text("Message from someone you blocked", color = palette.faint, style = shellText(13.sp, 18.sp))
        Text(
            "Show",
            Modifier.control("Show", { context.revealed += message.id }),
            color = palette.link,
            style = shellText(13.sp, 18.sp),
        )
    }
}

@Composable
internal fun SystemLineRow(text: String, icon: String, centered: Boolean = false, content: @Composable () -> Unit = {}) {
    val palette = shellPalette()
    Row(
        Modifier.fillMaxWidth().padding(start = if (centered) 16.dp else 66.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = if (centered) Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally) else Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon(icon, palette.sub, 14.dp)
        Text(text, color = palette.sub, style = shellText(13.sp, 18.sp))
        content()
    }
}

@Composable
internal fun AddedYouLine(group: GroupSummary, selfId: String) {
    val adder = group.addedBy ?: return
    if (group.kind != GroupKind.Group || PartyRepository.samePlayer(adder, selfId)) return
    val palette = shellPalette()
    val name = PlayerNamesRepository.displayName(adder)
    val groupName = group.name?.takeIf { it.isNotBlank() } ?: "this group"
    Column(Modifier.fillMaxWidth()) {
        SystemLineRow("$name added you to this group.", "user-plus-01", centered = true) {
            ShellButton("Leave and block", {
                Confirm.ask(
                    "Leave $groupName and block $name?",
                    "You'll leave the group. $name is removed from your friends list and can't message you or add you to groups. We don't tell $name you blocked them.",
                    "Leave and block",
                    {
                        if (SocialChatLink.active?.id == group.id) SocialChatLink.close()
                        GroupsRepository.leaveAndBlock(group.id, adder)
                    },
                    icon = LobbyIcons.CLOSE,
                )
            }, small = true)
        }
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        ) {
            ShellIcon("eye", palette.faint, 12.dp)
            Text("Only you see this", color = palette.faint, style = shellText(12.sp, 16.sp))
        }
    }
}

@Composable
internal fun NotAddedBox(refused: List<RefusedGroupAdd>) {
    if (refused.isEmpty()) return
    val warning = PolyTheme.current.warning
    val shape = PolyTheme.shape(10.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(shape)
            .background(warning.copy(alpha = NOT_ADDED_FILL_ALPHA))
            .border(1.dp, warning.copy(alpha = NOT_ADDED_EDGE_ALPHA), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShellIcon("alert-triangle", warning, 14.dp)
            val title = if (refused.size == 1) "1 person wasn't added" else "${refused.size} people weren't added"
            Text(title, color = warning, style = shellText(13.sp, 18.sp, FontWeight.SemiBold))
        }
        refused.forEach { refusal ->
            Text(GroupsRepository.groupAddsRefusal(PlayerNamesRepository.displayName(refusal.player), refusal.groupAddsFrom), color = warning, style = shellText(13.sp, 19.sp))
        }
    }
}

private const val NOT_ADDED_FILL_ALPHA = 0.12f
private const val NOT_ADDED_EDGE_ALPHA = 0.35f

@Composable
internal fun StaffSentTag() {
    val palette = shellPalette()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        ShellIcon(SOCIAL_ASSETS + "shield-tick.svg", palette.faint, 12.dp)
        Text("Sent by Polyfrost staff", color = palette.faint, style = shellText(11.sp, 14.sp))
    }
}

@Composable
internal fun EditedMark(message: GroupMessage) {
    val at = message.editedAt ?: return
    TooltipBox(editedLabel(at)) {
        Text("(edited)", modifier = Modifier.padding(bottom = 3.dp), color = shellPalette().faint, style = shellText(11.sp, 14.sp))
    }
}

@Composable
internal fun ChatIntroLine(inset: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (inset) 8.dp else 0.dp, end = 8.dp, top = 4.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.Center,
    ) {
        Text(
            "Messages are stored encrypted. Staff only open a chat to handle a report or a support request, and each time is logged.",
            color = SocialTextSecondary,
            style = PolyTheme.current.typography.small,
        )
    }
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.Center) {
        LinkText("How messages are kept", onClick = { SocialPageState.open(SocialDialog.MessagesKept) })
    }
}

@Composable
internal fun ChatStart(group: GroupSummary, selfId: String) {
    val palette = shellPalette()
    val other = group.members.firstOrNull { !PartyRepository.samePlayer(it, selfId) }
    val dm = group.kind == GroupKind.Dm && other != null
    val title = if (dm) PlayerNamesRepository.displayName(other!!) else group.name?.takeIf { it.isNotBlank() } ?: "this group"
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        if (dm) ShellHead(seedOf(other!!), 64.dp)
        Text(title, Modifier.padding(top = 10.dp, bottom = 2.dp), color = palette.text, style = shellText(24.sp, 30.sp, FontWeight.Bold))
        ShellLine(if (dm) "This is the start of your chat with $title." else "This is the start of $title.", 14.sp, color = palette.sub, maxLines = 2)
        val noteShape = PolyTheme.shape(10.dp)
        val link = palette.link
        Row(
            Modifier
                .padding(top = 14.dp)
                .fillMaxWidth()
                .clip(noteShape)
                .background(palette.raise)
                .border(1.dp, palette.line, noteShape)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            ShellIcon("lock", palette.sub, 16.dp, Modifier.padding(top = 1.dp))
            val note = buildAnnotatedString {
                append("Messages are stored encrypted. Staff only open a chat to handle a report or a support request, and each time is logged. ")
                withLink(LinkAnnotation.Clickable("messages-kept", TextLinkStyles(SpanStyle(color = link, fontWeight = FontWeight.Medium))) { SocialPageState.open(SocialDialog.MessagesKept) }) {
                    append("How messages are kept")
                }
            }
            BasicText(note, Modifier.weight(1f), style = shellText(13.sp, 19.sp).copy(color = palette.sub))
        }
    }
}

internal class ComposerLock(val text: String, val actionLabel: String? = null, val actionIcon: String? = null, val action: (() -> Unit)? = null)

internal fun submitEdit(context: MessageContext, message: GroupMessage, text: String, onDone: () -> Unit) {
    GroupsRepository.editMessage(context.group.id, message.id, text) { result ->
        ClientPlatform.runOnMain {
            result.onSuccess {
                context.edit.finish()
                onDone()
            }.onFailure { error ->
                val failure = error.socialFailure()
                if (SocialFailure.isDirectRefusal(failure) && context.group.kind == GroupKind.Dm) {
                    GroupsRepository.holdDraft(context.group.id, text)
                    context.edit.finish()
                } else if (failure.code == SocialFailure.EDIT_WINDOW_CLOSED) {
                    failure.windowMinutes?.takeIf { it > 0 && it != EditWindow.minutes }?.let { EditWindow.seconds = it * SECONDS_PER_MINUTE }
                    context.edit.windowClosed = true
                } else if (SocialFailure.isUnavailable(failure)) {
                    context.edit.finish()
                    GroupsRepository.actionFailed(context.group.id, "That message isn't available anymore.")
                } else {
                    GroupsRepository.actionFailed(context.group.id, "Couldn't edit the message. Try again.")
                }
            }
        }
    }
}

@Composable
internal fun EditBanner(windowClosed: Boolean, flat: Boolean, onSendAsNew: () -> Unit, onCancel: () -> Unit) {
    if (flat) {
        ShellEditBar(windowClosed, onSendAsNew)
        return
    }
    val tint = if (windowClosed) SocialDangerText else PolyTheme.accent
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (flat) 24.dp else 12.dp, end = if (flat) 24.dp else 12.dp, top = 4.dp)
            .clip(SocialFieldShape)
            .background(tint.copy(alpha = 0.12f))
            .border(SocialBorderWidth, tint.copy(alpha = 0.45f), SocialFieldShape)
            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LobbyIcon(if (windowClosed) "alert-triangle" else "edit-02", if (windowClosed) SocialDangerText else SocialTextSecondary, 14.dp)
        Text(
            if (windowClosed) "You can only edit a message for ${EditWindow.minutes} minutes after sending it." else "Editing your message",
            modifier = Modifier.weight(1f),
            color = SocialTextPrimary,
            style = PolyTheme.current.typography.small,
        )
        if (windowClosed) {
            LinkText("Send as new message", onClick = onSendAsNew)
        } else {
            Text("Esc to cancel · Enter to save", color = SocialTextSecondary, style = PolyTheme.current.typography.caption)
        }
        IconButton(LobbyIcons.CLOSE, "Cancel editing", onCancel, size = ControlSize.Compact)
    }
}

@Composable
private fun ShellEditBar(windowClosed: Boolean, onSendAsNew: () -> Unit) {
    val palette = shellPalette()
    val tint = if (windowClosed) ShellBusy else palette.accent
    val shape = ppShapeOf(topStart = 10.dp, topEnd = 10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(30.dp)
            .clip(shape)
            .background(tint.copy(alpha = 0.16f))
            .border(1.dp, tint.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon(if (windowClosed) "alert-circle" else "edit-02", palette.text, 14.dp)
        ShellLine(
            if (windowClosed) "You can only edit a message for ${EditWindow.minutes} minutes after sending it." else "Editing your message",
            12.sp,
            Modifier.weight(1f),
            color = palette.text,
        )
        if (windowClosed) {
            LinkText("Send as new message", onClick = onSendAsNew)
        } else {
            ShellLine("Esc to cancel · Enter to save", 12.sp, color = palette.sub)
        }
    }
}

@Composable
internal fun TooFastBar() {
    val palette = shellPalette()
    val shape = ppShapeOf(topStart = 10.dp, topEnd = 10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(30.dp)
            .clip(shape)
            .background(ShellBusy.copy(alpha = 0.14f))
            .border(1.dp, ShellBusy.copy(alpha = 0.45f), shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon("clock", palette.text, 14.dp)
        ShellLine(TOO_FAST_TEXT, 12.sp, Modifier.weight(1f), color = palette.text)
    }
}

internal const val TOO_FAST_TEXT = "You're sending messages too fast. Wait a few seconds."

@Composable
internal fun LockedComposer(lock: ComposerLock, flat: Boolean) {
    if (flat) {
        ShellLockedComposer(lock)
        return
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = if (flat) 24.dp else 12.dp, end = if (flat) 24.dp else 12.dp, top = 8.dp, bottom = if (flat) 24.dp else 12.dp)
            .clip(SocialFieldShape)
            .background(SocialControlBackground)
            .border(SocialBorderWidth, SocialBorderColor, SocialFieldShape)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(lock.text, modifier = Modifier.weight(1f), color = SocialTextSecondary, style = PolyTheme.current.typography.label)
        val action = lock.action
        if (lock.actionLabel != null && action != null) {
            TextButton(text = lock.actionLabel, onClick = action, modifier = Modifier.height(30.dp), size = ControlSize.Compact)
        }
    }
}

@Composable
private fun ShellLockedComposer(lock: ComposerLock) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
            .heightIn(min = 46.dp)
            .clip(shape)
            .background(palette.raise)
            .border(1.dp, palette.line, shape)
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) {
        ShellIcon("slash-circle", palette.sub, 16.dp)
        ShellLine(lock.text, 14.sp, color = palette.sub, maxLines = 2)
        val action = lock.action
        if (lock.actionLabel != null && action != null) {
            ShellButton(lock.actionLabel, action, kind = ShellButtonKind.Outline, icon = lock.actionIcon, small = true)
        }
    }
}
