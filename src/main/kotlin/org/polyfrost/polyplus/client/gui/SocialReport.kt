@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.control
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButtonKind
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellCheck
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellIcon
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellLine
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.gui.lobbysocial.shellText
import org.polyfrost.polyplus.client.gui.lobbysocial.InlineNote
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.legal.LegalDocuments
import org.polyfrost.polyplus.client.network.http.ReportsApi
import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupMessage
import org.polyfrost.polyplus.client.network.http.responses.ReportBody
import org.polyfrost.polyplus.client.network.http.responses.ReportReason
import org.polyfrost.polyplus.client.network.http.socialFailure
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform

private const val REPORT_NOTE_MAX = 500
private const val REPORT_RECENT_MESSAGES = 8

internal class ReportRequest(
    val target: String,
    val groupId: Int? = null,
    val preselected: Set<Long> = emptySet(),
)

private sealed interface ReportState {
    object Editing : ReportState

    object Sending : ReportState

    class Failed(val message: String, val retryable: Boolean, val icon: String) : ReportState

    class Sent(val blocked: Boolean, val blockFailed: Boolean) : ReportState
}

private fun dmWith(player: String): Int? =
    GroupsRepository.groups.value.firstOrNull { group ->
        group.kind == GroupKind.Dm && group.members.any { PartyRepository.samePlayer(it, player) }
    }?.id

private fun reportCandidates(request: ReportRequest, all: List<GroupMessage>): List<GroupMessage> {
    val picked = all.filter { it.id in request.preselected }
    val recent = GroupsRepository.recentMessagesFrom(all, request.target, REPORT_RECENT_MESSAGES)
    return picked.sortedBy { it.id } + recent.filter { it.id !in request.preselected }.sortedBy { it.id }
}

@Composable
internal fun ReportDialog(request: ReportRequest, onDismiss: () -> Unit) {
    val name = PlayerNamesRepository.displayName(request.target)
    var groupId by remember(request) { mutableStateOf(request.groupId ?: dmWith(request.target)) }
    var history by remember(request) { mutableStateOf(emptyList<GroupMessage>()) }
    LaunchedEffect(request) {
        val id = groupId ?: GroupsRepository.findDirectMessage(request.target) ?: return@LaunchedEffect
        groupId = id
        history = withContext(Dispatchers.IO) { GroupsRepository.reportHistory(id) }
    }
    val messagesFlow = remember(groupId) { groupId?.let(GroupsRepository::messagesFlow) ?: MutableStateFlow<List<GroupMessage>>(emptyList()) }
    val messages by messagesFlow.collectAsState()
    val candidates = remember(request, messages, history) { reportCandidates(request, (messages + history).distinctBy { it.id }.sortedBy { it.id }) }
    var reason by remember(request) { mutableStateOf<ReportReason?>(null) }
    val initial = remember(request) { request.preselected.intersect(candidates.mapTo(HashSet()) { it.id }) }
    var ticked by remember(request) { mutableStateOf(initial) }
    var seeded by remember(request) { mutableStateOf(initial) }
    LaunchedEffect(candidates) {
        val fresh = request.preselected.intersect(candidates.mapTo(HashSet()) { it.id }) - seeded
        if (fresh.isNotEmpty()) {
            ticked = ticked + fresh
            seeded = seeded + fresh
        }
    }
    var note by remember(request) { mutableStateOf("") }
    val blockedList by FriendsRepository.blocked.collectAsState()
    val alreadyBlocked = blockedList.any { PartyRepository.samePlayer(it.player, request.target) }
    var alsoBlock by remember(request) { mutableStateOf(true) }
    var state by remember(request) { mutableStateOf<ReportState>(ReportState.Editing) }
    var retryAt by remember(request) { mutableStateOf(0L) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(retryAt) {
        if (retryAt == 0L) return@LaunchedEffect
        delay(retryAt - System.currentTimeMillis())
        retryAt = 0L
        if ((state as? ReportState.Failed)?.retryable == false) state = ReportState.Editing
    }

    val sent = state as? ReportState.Sent
    if (sent != null) {
        ModalDialog(
            onDismiss,
            width = 380.dp,
            title = { DialogTitle("Report sent") },
            buttons = { ShellButton("Done", onDismiss, kind = ShellButtonKind.Primary) },
        ) {
            Text("Thanks for telling us. Staff will look at it.", color = shellPalette().sub, style = shellText(14.sp, 21.sp))
            if (sent.blocked) InlineNote("slash-circle", "You also blocked $name.", good = true)
            if (sent.blockFailed) InlineNote("alert-circle", "Couldn't block $name. You can try again from their profile.")
        }
        return
    }

    fun submit() {
        val chosen = reason ?: return
        if (state == ReportState.Sending) return
        state = ReportState.Sending
        val body = ReportBody(
            targetPlayer = request.target,
            groupId = groupId.takeIf { ticked.isNotEmpty() },
            messageIds = ticked.sorted(),
            reason = chosen,
            note = note.trim(),
        )
        val block = alsoBlock && !alreadyBlocked
        scope.launch {
            withContext(Dispatchers.IO) { ReportsApi.send(body) }
                .onSuccess {
                    val blocked = if (block) withContext(Dispatchers.IO) { FriendsRepository.blockNow(request.target) }.isSuccess else null
                    state = ReportState.Sent(blocked = blocked == true, blockFailed = blocked == false)
                }
                .onFailure { error ->
                    val failure = error.socialFailure()
                    state = if (SocialFailure.isUnavailable(failure)) {
                        ReportState.Failed("A message you picked isn't available anymore. Untick it, then send your report again.", retryable = true, icon = "alert-circle")
                    } else if (SocialFailure.isRateLimited(failure)) {
                        retryAt = failure.retryAt()
                        val minutes = failure.minutesToWait()
                        val wait = if (minutes != null) " Try again in $minutes ${if (minutes == 1L) "minute" else "minutes"}." else " Try again later."
                        ReportState.Failed("You can send 3 reports an hour.$wait", retryable = false, icon = "alert-circle")
                    } else {
                        ReportState.Failed("Couldn't send your report. Your choices are kept, so try again when you're back online.", retryable = true, icon = "wifi-off")
                    }
                }
        }
    }

    val failed = state as? ReportState.Failed
    val sending = state == ReportState.Sending
    val palette = shellPalette()
    ModalDialog(
        onDismiss,
        width = 460.dp,
        title = { DialogTitle("Report $name") },
        buttons = {
            ShellButton("Cancel", onDismiss)
            ShellButton(
                if (failed?.retryable == true) "Try again" else "Send report",
                ::submit,
                kind = ShellButtonKind.Danger,
                enabled = reason != null && !sending && failed?.retryable != false,
            )
        },
    ) {
        Text(
            if (ticked.isEmpty()) {
                "Staff will see this report with $name's name, skin and profile. $name won't be told who reported them."
            } else {
                "Staff will see this report and the messages you include, with earlier versions of any that were edited. $name won't be told who reported them."
            },
            color = palette.sub,
            style = shellText(14.sp, 21.sp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ReportReason.entries.forEach { option -> ReasonOption(option.label, option == reason) { reason = option } }
        }
        if (candidates.isNotEmpty()) {
            Column {
                Text(
                    "MESSAGES TO INCLUDE",
                    modifier = Modifier.padding(start = 2.dp, top = 4.dp, bottom = 2.dp).alpha(SECTION_ALPHA),
                    color = palette.text,
                    style = shellText(11.sp, weight = FontWeight.SemiBold).copy(letterSpacing = 1.6.sp),
                )
                candidates.forEach { message ->
                    ShellCheck(
                        message.content,
                        message.id in ticked,
                        Modifier.fillMaxWidth(),
                        content = {
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(PlayerNamesRepository.displayName(message.sender), color = palette.text, style = shellText(13.sp, 18.sp, FontWeight.Medium), maxLines = 1)
                                if (message.deleted) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        ShellIcon("trash-01", palette.sub, 12.dp)
                                        Text("Deleted message", color = palette.sub, style = shellText(13.sp, 18.sp), maxLines = 1)
                                    }
                                } else {
                                    Text(message.content, Modifier.weight(1f), color = palette.sub, style = shellText(13.sp, 18.sp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        },
                    ) { ticked = if (message.id in ticked) ticked - message.id else ticked + message.id }
                }
                if (candidates.any { it.deleted }) {
                    Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ShellIcon("info", palette.sub, 14.dp, Modifier.padding(top = 1.dp))
                        Text("Staff can still read a deleted message for 30 days after it was deleted.", color = palette.sub, style = shellText(12.sp, 17.sp))
                    }
                }
                Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShellIcon("info", palette.sub, 14.dp, Modifier.padding(top = 1.dp))
                    Text("Staff also see the 10 messages before and after the ones you pick.", color = palette.sub, style = shellText(12.sp, 17.sp))
                }
            }
        }
        val fieldShape = PolyTheme.shape(8.dp)
        TextField(
            value = note,
            onValueChange = { note = it.take(REPORT_NOTE_MAX) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 38.dp)
                .clip(fieldShape)
                .background(palette.account)
                .border(1.dp, palette.line, fieldShape)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            placeholder = "Add details (optional)",
            singleLine = false,
            maxLength = REPORT_NOTE_MAX,
            framed = false,
            fontSize = 14.sp,
        )
        if (!alreadyBlocked) {
            ShellCheck("Also block $name", alsoBlock, content = {
                ShellLine("Also block $name", 13.sp, color = palette.text)
            }) { alsoBlock = !alsoBlock }
        }
        failed?.let { InlineNote(it.icon, it.message) }
    }
}

@Composable
private fun ReasonOption(label: String, selected: Boolean, onClick: () -> Unit) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (selected) palette.accent.copy(alpha = REASON_FILL_ALPHA) else Color.Transparent)
            .border(1.dp, if (selected) palette.accent else palette.line, shape)
            .control(label, onClick, A11yRole.Option, selected = selected, shape = shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier
                .size(16.dp)
                .clip(PolyTheme.current.circleShape)
                .border(if (selected) 5.dp else 2.dp, if (selected) palette.accent else palette.faint, PolyTheme.current.circleShape),
        )
        ShellLine(label, 14.sp, color = palette.text, line = 20.sp)
    }
}

private const val REASON_FILL_ALPHA = 0.12f
private const val SECTION_ALPHA = 0.8f

@Composable
internal fun MessagesKeptSheet(onDismiss: () -> Unit) {
    val palette = shellPalette()
    ModalDialog(
        onDismiss,
        width = 560.dp,
        title = { DialogTitle("How your messages are kept") },
        buttons = {
            ShellButton("Privacy Policy", { ClientPlatform.openUri(LegalDocuments.PRIVACY_URL) }, trailingIcon = "link-external-01")
            ShellButton("Got it", onDismiss, kind = ShellButtonKind.Primary)
        },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                "lock" to "Messages are encrypted when they're stored, so a copy of the database or a backup doesn't show them.",
                "eye" to "They aren't end-to-end encrypted. Staff can open a chat when they handle a report or a support request. They have to give a reason, and every time is logged.",
                "trash-01" to "A deleted message leaves the chat right away. Polyfrost erases it after 30 days. If someone reported it, staff keep a copy with the report.",
                "edit-02" to "Edited messages show \"(edited)\". If someone reports one, staff also see the earlier versions.",
            ).forEach { (icon, text) ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShellIcon(icon, palette.sub, 16.dp, Modifier.padding(top = 2.dp))
                    Text(text, color = palette.text, style = shellText(14.sp, 20.sp))
                }
            }
        }
    }
}
