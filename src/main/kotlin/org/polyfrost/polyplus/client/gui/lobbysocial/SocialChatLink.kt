@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.ui.text.style.TextOverflow
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.Text
import org.polyfrost.polyplus.client.gui.BlockedLine
import org.polyfrost.polyplus.client.gui.EditedMark
import org.polyfrost.polyplus.client.gui.FAILED_ALPHA
import org.polyfrost.polyplus.client.gui.FailedSendLine
import org.polyfrost.polyplus.client.gui.MessageContext
import org.polyfrost.polyplus.client.gui.PENDING_ALPHA
import org.polyfrost.polyplus.client.gui.SocialEmojiText
import org.polyfrost.polyplus.client.gui.TombstoneText
import org.polyfrost.polyplus.client.gui.formatCooldown
import org.polyfrost.polyplus.client.gui.rememberCooldownRemaining
import org.polyfrost.polyplus.client.network.http.responses.GroupMessage
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.SpecialChatRepository
import org.polyfrost.design.ui.theme.PolyTheme

internal const val CHAT_LINES = 5
private const val CHIP_TITLE_LENGTH = 12
private val ChatNameWidth = 120.dp

internal class ChatLine(val name: String, val message: GroupMessage)

internal interface ChatConversation {
    val id: Int
    val title: String

    @Composable
    fun lines(): List<ChatLine>

    fun send(text: String)
}

internal object SocialChatLink {
    var active by mutableStateOf<ChatConversation?>(null)
        private set

    fun open(conversation: ChatConversation) {
        active = conversation
    }

    fun close() {
        active = null
    }

}

@Composable
internal fun cooldownReason(conversationId: Int): String? {
    val status by SpecialChatRepository.status.collectAsState()
    val remaining = status?.takeIf { it.groupId == conversationId }?.cooldownUntil?.let { rememberCooldownRemaining(it) } ?: 0L
    return if (remaining > 0) "Next Special Chat message available in ${formatCooldown(remaining)}" else null
}

@Composable
internal fun ChatLines(lines: List<ChatLine>, conversationId: Int, context: MessageContext?, modifier: Modifier) {
    FriendsRepository.blocked.collectAsState().value
    FriendsRepository.blockedIds.collectAsState().value
    val failedSends by GroupsRepository.failedSends.collectAsState()
    Box(modifier.clipToBounds(), contentAlignment = Alignment.BottomStart) {
        if (lines.isEmpty()) {
            Text("No messages yet", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            return@Box
        }
        Column(
            Modifier.fillMaxWidth().wrapContentHeight(Alignment.Bottom, unbounded = true),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            lines.forEach { line ->
                if (context != null && context.collapsed(line.message)) {
                    BlockedLine(context, line.message, 0.dp)
                } else {
                    ChatLineRow(line, conversationId, line.message.id in failedSends)
                }
            }
        }
    }
}

@Composable
private fun ChatLineRow(line: ChatLine, conversationId: Int, failed: Boolean) {
    val pending = GroupsRepository.isPending(line.message.id)
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().graphicsLayer { alpha = if (failed) FAILED_ALPHA else if (pending) PENDING_ALPHA else 1f },
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row {
                Text(line.name, modifier = Modifier.widthIn(max = ChatNameWidth), style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                Text(":", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            }
            if (line.message.deleted) {
                TombstoneText(line.message)
            } else {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    SocialEmojiText(line.message.content, 14.sp, Modifier.weight(1f, fill = false))
                    EditedMark(line.message)
                }
            }
        }
        if (failed && !line.message.deleted) FailedSendLine(conversationId, line.message.id)
    }
}

@Composable
internal fun ConversationChip(conversation: ChatConversation) {
    val title = conversation.title
    val label = if (title.length > CHIP_TITLE_LENGTH) title.take(CHIP_TITLE_LENGTH).trimEnd() + "..." else title
    Box(Modifier) { Chip(label = label, selected = true, onClick = { }) }
}
