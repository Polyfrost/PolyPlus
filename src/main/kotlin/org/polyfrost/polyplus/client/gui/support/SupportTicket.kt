@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class, ExperimentalLayoutApi::class)

package org.polyfrost.polyplus.client.gui.support

import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.movableContentOf
import org.polyfrost.polyplus.client.network.http.responses.SupportLimits
import java.util.Locale
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import net.minecraft.client.Minecraft
//? if = 1.8.9 {
/*import net.minecraft.client.gui.screens.Screen
*///?}
import org.polyfrost.polyplus.client.gui.SocialPopupBackground
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.drop
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.LinkText
import org.polyfrost.design.ui.components.MenuItem
import org.polyfrost.design.ui.components.MenuSurface
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import org.polyfrost.polyplus.client.gui.SocialBorderColor
import org.polyfrost.polyplus.client.gui.SocialBorderWidth
import org.polyfrost.polyplus.client.gui.SocialCardBackground
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.polyplus.client.gui.SocialSuccessColor
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.SocialTextSecondary
import org.polyfrost.polyplus.client.network.http.responses.SupportArticleRef
import org.polyfrost.polyplus.client.network.http.responses.SupportAttachment
import org.polyfrost.polyplus.client.network.http.responses.SupportIssue
import org.polyfrost.polyplus.client.network.http.responses.SupportMessage
import org.polyfrost.polyplus.client.network.http.responses.SupportRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportTestBuild
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketView
import org.polyfrost.polyplus.client.social.DiscordLink
import org.polyfrost.polyplus.client.social.SupportClientInfo
import org.polyfrost.polyplus.client.social.SupportFiles
import org.polyfrost.polyplus.client.social.SupportNavigation
import org.polyfrost.polyplus.client.social.SupportRepository
import org.polyfrost.polyplus.client.social.SupportRepository.PendingMessage
import org.polyfrost.polyplus.client.social.SupportRepository.PendingState
import org.polyfrost.polyplus.client.social.SupportRepository.RequestState
import org.polyfrost.polyplus.client.social.SupportRepository.SparkState
import org.polyfrost.polyplus.client.social.SupportRoute
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.SparkCompat
import org.polyfrost.polyplus.privacy.LauncherEnvironment
import java.io.File
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import java.time.Instant
import java.time.LocalDate
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketSummary

private const val TYPING_TICK_MS = 1_000L
private const val TOOLS_TICK_MS = 15_000L
private val DISCORD_BLURPLE = Color(0xFF5865F2)
private const val MINUTE_MS = 60_000L
private const val GROUP_MS = 7 * MINUTE_MS
private const val SPARK_PAGE = "https://modrinth.com/mod/spark"
private const val ANCHOR_SLACK_MS = 5_000L
private const val DAY_MS = 24 * 60 * MINUTE_MS
private const val MB = 1024L * 1024L
private val MERGED = Regex("""Merged into (?:ticket )?#(\d+)""")
private val MOVED_TO = Regex("""moved \d+ messages? to a new ticket, #(\d+)""")
private val SPLIT_FROM = Regex("""Split from ticket #(\d+)""")
private val FIX_OUT = Regex("""The fix is out(?: in (.+?) (v?\d[\w.+-]*))?\.""")
private val AVATAR = 36.dp
private val THREAD_INSET = 66.dp
private val NARROW_BANNER = 560.dp
private const val CLOSE_AFTER_MS = 7L * 24 * 60 * 60 * 1000
private val PIN_SLACK = 48.dp
private val SCREENSHOT_LIST_HEIGHT = 240.dp

private class TimelineFollow {
    var pinned = true
    var auto = false
    var oldest: Long? = null
    var max = 0
    var mine = 0
}

@Composable
internal fun TicketView(id: String, modifier: Modifier) {
    val view by remember(id) { SupportRepository.ticketFlow(id) }.collectAsState()
    val error by remember(id) { SupportRepository.ticketError(id) }.collectAsState()
    LaunchedEffect(id) { SupportRepository.loadTicket(id) }
    DisposableEffect(id) { onDispose { SupportRepository.clearNewFrom(id) } }
    val ticket = view
    if (ticket == null) {
        if (error != null) {
            Box(modifier, contentAlignment = Alignment.Center) {
                EmptyState("Couldn't open this ticket", text = error, onRetry = { SupportRepository.loadTicket(id) })
            }
        } else {
            TicketSkeleton(modifier)
        }
        return
    }
    LaunchedEffect(id, ticket.messages.size) { SupportRepository.markViewed(id) }
    val composerFocus = remember(id) { FocusRequester() }
    var replying by remember(id, ticket.status) { mutableStateOf(false) }
    val closed = ticket.status == "closed"
    val merged = mergedInto(ticket)?.takeIf { ticket.resolution == "duplicate" || closed }
    val banner = ticket.status == "resolved" || (closed && merged != null)
    val prompts by SupportRepository.replyPrompts.collectAsState()
    val prompt = prompts[id]
    LaunchedEffect(prompt, ticket.status) {
        if (prompt == null) return@LaunchedEffect
        replying = true
        delay(16)
        runCatching { composerFocus.requestFocus() }
    }
    Column(modifier) {
        TicketHeader(ticket)
        Divider()
        Timeline(ticket, Modifier.fillMaxWidth().weight(1f))
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LeftOutFiles(ticket)
            if (ticket.status in SupportRepository.OPEN_STATUSES && ticket.solving) {
                Text("Support wants to check that it's fixed. Answer their question below.", color = SocialTextSecondary, style = supportStyle(13))
            }
            if (banner && !replying) {
                FinishedBanner(ticket, merged) { replying = true }
            } else {
                if (closed) ClosedNote()
                Composer(ticket, composerFocus, prompt)
                LaunchedEffect(replying) { if (replying) runCatching { composerFocus.requestFocus() } }
            }
        }
    }
}

@Composable
private fun TicketHeader(ticket: SupportTicketView) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(categoryIcon(ticket.category), 40.dp, 20.dp)
        Column(Modifier.weight(1f)) {
            Text(ticket.subject.ifBlank { "Ticket #${ticket.number}" }, color = SocialTextPrimary, style = supportStyle(17, FontWeight.SemiBold, 22), legacyFormatting = false)
            val previous = previousTicket(ticket)
            val split = remember(ticket.messages) { ticket.messages.firstNotNullOfOrNull { message -> message.content?.takeIf { message.system }?.let { SPLIT_FROM.find(it) }?.groupValues?.get(1) } }
            val projects by SupportRepository.projects.collectAsState()
            val project = ticket.projectIds.firstNotNullOfOrNull { id -> projects.firstOrNull { it.id == id }?.name }
            val category = listOfNotNull(categoryLabel(ticket.category), project).joinToString(" · ")
            val detail = when {
                previous != null -> "Follows #${previous.number}"
                split != null -> "Split from #$split"
                ticket.source == "discord" -> "$category · From Discord"
                else -> category
            }
            Text("#${ticket.number} · $detail", color = SocialTextSecondary, style = supportStyle(13, line = 17), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
        if (ticket.status in SupportRepository.OPEN_STATUSES && !ticket.solving) {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StatusPill(ticket.status, ticket.resolution)
                SolvedMenu(ticket)
            }
        } else {
            StatusPill(ticket.status, ticket.resolution)
        }
    }
}

@Composable
private fun SolvedMenu(ticket: SupportTicketView) {
    AnchoredPopupButton(
        contentDescription = "Mark as solved",
        trigger = { open, toggle, triggerModifier ->
            SupportButton("Solved", toggle, triggerModifier, supportIcon("check"), small = true, selected = open)
        },
    ) { close ->
        MenuSurface {
            MenuItem("It's fixed", {
                close()
                SupportRepository.solve(ticket.id, false)
            }, detail = "The problem is gone")
            MenuItem("I fixed it myself", {
                close()
                SupportRepository.solve(ticket.id, true)
            }, detail = "You sorted it out on your own")
        }
    }
}

@Composable
internal fun StatusPill(status: String, resolution: String?) {
    val tone = statusColor(status, resolution)
    val fill = when {
        status == "resolved" && resolution == "bug_filed" -> PolyTheme.accent.copy(alpha = 0.18f)
        status == "pending" -> tone.copy(alpha = 0.14f)
        status == "resolved" -> tone.copy(alpha = 0.16f)
        status == "on_hold" -> tone.copy(alpha = 0.14f)
        else -> SocialCardBackground
    }
    Row(
        Modifier
            .height(24.dp)
            .clip(PolyTheme.shapes.pill)
            .background(fill)
            .padding(horizontal = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(tone))
        Text(statusLabel(status, resolution), color = tone, style = supportStyle(12, FontWeight.SemiBold), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Timeline(ticket: SupportTicketView, modifier: Modifier) {
    val scroll = rememberScrollState()
    val pending by SupportRepository.pending.collectAsState()
    val requests by SupportRepository.requests.collectAsState()
    val builds by remember(ticket.id) { SupportRepository.testBuildsFlow(ticket.id) }.collectAsState()
    val leftOut by SupportRepository.leftOut.collectAsState()
    val limits by SupportRepository.limits.collectAsState()
    val mine = pending.filter { it.ticketId == ticket.id }
    val requestStates by SupportRepository.requestStates.collectAsState()
    val sparks by SupportRepository.spark.collectAsState()
    val newFrom by SupportRepository.newFrom.collectAsState()
    val cards = requests.filter {
        it.ticketId == ticket.id && (it.status == "open" || it.status == "declined" || it.status == "fulfilled" || requestStates[it.id] is RequestState.Sent || sparks[it.id] is SparkState.Done)
    }
    val anchored = remember(ticket.messages, cards) { anchorRequests(ticket.messages, cards) }
    val loose = cards.filter { request -> anchored.values.none { request in it } }
    val builtAt = remember(ticket.messages, builds) { anchorBuilds(ticket.messages, builds) }
    val issuesAt = remember(ticket.messages, ticket.issues) { anchorIssues(ticket.messages, ticket.issues) }
    val looseBuilds = builds.filter { build -> builtAt.values.none { build in it } }
    val typing by produceState(false, ticket.id) {
        while (true) {
            value = SupportRepository.isTyping(ticket.id)
            delay(TYPING_TICK_MS)
        }
    }
    var editing by remember(ticket.id) { mutableStateOf<Long?>(null) }
    val follow = remember(ticket.id) { TimelineFollow() }
    val slack = with(LocalDensity.current) { PIN_SLACK.roundToPx() }
    val oldest by rememberUpdatedState(ticket.messages.firstOrNull()?.id)
    LaunchedEffect(ticket.id) {
        snapshotFlow { scroll.value }.drop(1).collect { if (!follow.auto) follow.pinned = it >= scroll.maxValue - slack }
    }
    LaunchedEffect(ticket.id) {
        follow.oldest = oldest
        follow.max = scroll.maxValue
        snapshotFlow { oldest to scroll.maxValue }.collect { (first, max) ->
            val known = follow.oldest
            val prepended = first != null && known != null && first < known
            if (prepended && max > follow.max) scroll.scrollTo(scroll.value + max - follow.max)
            if (!prepended || max != follow.max) follow.oldest = first
            follow.max = max
        }
    }
    val newest = ticket.messages.lastOrNull()?.id
    val tail = cards.size + builds.size + leftOut[ticket.id].orEmpty().size
    LaunchedEffect(newest, mine.size, tail, typing) {
        val sent = mine.size > follow.mine
        follow.mine = mine.size
        delay(16)
        if (!follow.pinned && !sent) return@LaunchedEffect
        follow.auto = true
        try {
            scroll.animateScrollTo(scroll.maxValue)
            follow.pinned = true
        } finally {
            follow.auto = false
        }
    }
    BoxWithConstraints(modifier) {
    val minHeight = maxHeight
    ScrollContainer(scroll, Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().heightIn(min = minHeight).padding(bottom = 12.dp), verticalArrangement = Arrangement.Bottom) {
            if (ticket.hasMore) {
                SupportButton("Load older messages", { SupportRepository.loadOlder(ticket.id) }, Modifier.align(Alignment.CenterHorizontally).padding(top = 8.dp), icon = supportIcon("chevron-up"), small = true)
            } else {
                previousTicket(ticket)?.let { FollowsLine(it) }
            }
            var day: LocalDate? = null
            var previous: SupportMessage? = null
            val notes = leftOut[ticket.id].orEmpty().sortedBy { it.at }.toMutableList()
            ticket.messages.forEach { message ->
                val at = SupportRepository.parseTime(message.createdAt) ?: 0L
                while (notes.isNotEmpty() && notes.first().at < at) {
                    LeftOutLine(notes.removeAt(0), limits.maxFileBytes)
                    previous = null
                }
                val messageDay = dayKey(message.createdAt)
                val unreadStart = message.id == newFrom[ticket.id]
                val newDay = messageDay != null && messageDay != day && day != null
                if (messageDay != null && messageDay != day) {
                    if (!(unreadStart && newDay && !message.system)) DayLine(dayLabel(message.createdAt))
                    day = messageDay
                    previous = null
                }
                if (unreadStart) {
                    NewDivider()
                    previous = null
                }
                if (message.system) {
                    SystemLine(message)
                    previous = null
                } else {
                    val asked = anchored[message.id].orEmpty()
                    val sent = builtAt[message.id].orEmpty()
                    val issues = issuesAt[message.id].orEmpty()
                    val article = message.article?.takeIf { !message.deleted }
                    MessageItem(
                        ticket.id,
                        message,
                        editing == message.id,
                        continued = continues(previous, message),
                        onEdit = { editing = it },
                        dayPrefix = if (unreadStart && newDay) dayLabel(message.createdAt) else null,
                        hiddenLinks = issues.mapNotNull { it.url?.takeIf(String::isNotBlank) },
                        extra = if (asked.isEmpty() && sent.isEmpty() && issues.isEmpty() && article == null) {
                            null
                        } else {
                            {
                                article?.let { ArticleCard(it) }
                                issues.forEach { IssueCard(it) }
                                sent.forEach { TestBuildCard(ticket, it) }
                                asked.forEach { RequestCard(ticket, it, authorName(message)) }
                            }
                        },
                    )
                    previous = message
                }
            }
            if (notes.isNotEmpty()) previous = null
            notes.forEach { LeftOutLine(it, limits.maxFileBytes) }
            if (looseBuilds.isNotEmpty() || loose.isNotEmpty()) {
                previous = null
                Column(Modifier.fillMaxWidth().padding(start = THREAD_INSET, end = 16.dp, top = 6.dp, bottom = 6.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    looseBuilds.forEach { TestBuildCard(ticket, it) }
                    loose.forEach { RequestCard(ticket, it, "Support") }
                }
            }
            val ownLast = previous?.takeIf { it.fromContact && !it.deleted && it.channel != "discord" }
            mine.forEachIndexed { index, bubble ->
                val continued = index > 0 || ownLast != null && grouped(SupportRepository.parseTime(ownLast.createdAt), bubble.createdAt)
                PendingItem(bubble, continued)
            }
            if (mine.any { it.state is PendingState.Queued }) QueuedNote()
            if (typing) TypingLine()
        }
    }
    }
}

private fun anchorRequests(messages: List<SupportMessage>, requests: List<SupportRequest>): Map<Long, List<SupportRequest>> {
    val team = messages.filter { !it.system && !it.fromContact && !it.deleted }
    if (team.isEmpty()) return emptyMap()
    return requests.mapNotNull { request ->
        messages.firstOrNull { it.id == request.messageId && !it.deleted }?.let { return@mapNotNull it.id to request }
        val at = SupportRepository.parseTime(request.createdAt)
        val anchor = if (at == null) team.last() else team.lastOrNull { (SupportRepository.parseTime(it.createdAt) ?: 0L) <= at + ANCHOR_SLACK_MS }
        anchor?.let { it.id to request }
    }.groupBy({ it.first }, { it.second })
}

private fun anchorIssues(messages: List<SupportMessage>, issues: List<SupportIssue>): Map<Long, List<SupportIssue>> {
    val shown = issues.filter { it.state != "draft" }
    if (shown.isEmpty()) return emptyMap()
    val staff = messages.lastOrNull { it.authorKind == "staff" && !it.deleted && !it.system }
    return shown.mapNotNull { issue ->
        val link = issue.url?.takeIf(String::isNotBlank)
        val host = issue.messageId?.let { id -> messages.firstOrNull { it.id == id } }
            ?: link?.let { messages.lastOrNull { message -> !message.deleted && message.content?.contains(it) == true } }
            ?: staff
        host?.let { it.id to issue }
    }.groupBy({ it.first }, { it.second })
}

private fun anchorBuilds(messages: List<SupportMessage>, builds: List<SupportTestBuild>): Map<Long, List<SupportTestBuild>> =
    builds.mapNotNull { build ->
        val name = build.uploadedByName ?: return@mapNotNull null
        val at = SupportRepository.parseTime(build.sentAt ?: build.createdAt)
        val staff = messages.filter { it.authorKind == "staff" && it.authorName == name && !it.deleted }
        val timed = at?.let { sent -> staff.lastOrNull { (SupportRepository.parseTime(it.createdAt) ?: 0L) <= sent + ANCHOR_SLACK_MS } }
        (timed ?: staff.lastOrNull())?.let { it.id to build }
    }.groupBy({ it.first }, { it.second })

private fun grouped(before: Long?, after: Long): Boolean = before != null && after - before in 0..GROUP_MS

private fun continues(previous: SupportMessage?, message: SupportMessage): Boolean =
    previous != null &&
        previous.fromContact == message.fromContact &&
        previous.authorKind == message.authorKind &&
        previous.authorName == message.authorName &&
        previous.channel == message.channel &&
        grouped(SupportRepository.parseTime(previous.createdAt), SupportRepository.parseTime(message.createdAt) ?: 0L)

@Composable
private fun NewDivider() {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.weight(1f).height(1.dp).background(SupportDnd.copy(alpha = 0.7f)))
        Text("NEW", color = SupportDnd, style = supportStyle(11, FontWeight.Bold, spacing = 0.6f), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TicketSkeleton(modifier: Modifier) {
    val bar = @Composable { width: Float, height: Int ->
        Box(Modifier.fillMaxWidth(width).height(height.dp).clip(PolyTheme.shape(6.dp)).background(SocialCardBackground))
    }
    Column(modifier) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(40.dp).clip(PolyTheme.shape(9.dp)).background(SocialCardBackground))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                bar(0.6f, 14)
                bar(0.3f, 12)
            }
        }
        Divider()
        Spacer(Modifier.weight(1f))
        listOf(0.8f to 0.55f, 0.7f to 0.4f, 0.85f to 0.6f).forEach { (a, c) ->
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(Modifier.size(AVATAR).clip(PolyTheme.shape(AVATAR * 0.22f)).background(SocialCardBackground))
                Column(Modifier.weight(1f).padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.width(90.dp).height(12.dp).clip(PolyTheme.shape(6.dp)).background(SocialCardBackground))
                    bar(a, 12)
                    bar(c, 12)
                }
            }
        }
        val shape = PolyTheme.shape(10.dp)
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp).heightIn(min = 46.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape)
                .padding(start = 12.dp, end = 5.dp, top = 5.dp, bottom = 5.dp)
                .alpha(0.6f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AttachButton(false) {}
            Text("Loading…", Modifier.weight(1f), color = SupportFaint, style = supportStyle(15), maxLines = 1, softWrap = false)
            SendButton(off = true) {}
        }
    }
}

@Composable
private fun QueuedNote() {
    Row(Modifier.fillMaxWidth().padding(start = THREAD_INSET, end = 16.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(supportIcon("clock"), null, Modifier.size(12.dp), tint = SupportFaint)
        Text("Sending in a moment", color = SupportFaint, style = supportStyle(12, line = 17), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun Gutter(time: String?, shown: Boolean) {
    Box(Modifier.width(AVATAR).padding(top = 4.dp), contentAlignment = Alignment.TopEnd) {
        if (shown) Text(clockTime(time), color = SupportFaint, style = supportStyle(10), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun TypingLine() {
    Row(Modifier.padding(start = THREAD_INSET, end = 16.dp, top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        val shape = PolyTheme.shape(10.dp)
        Row(Modifier.clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 10.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            listOf(0.45f, 0.75f, 1f).forEach { Box(Modifier.size(6.dp).clip(CircleShape).background(SocialTextSecondary.copy(alpha = SocialTextSecondary.alpha * it))) }
        }
        Text("Support is typing", color = SocialTextSecondary, style = supportStyle(13))
    }
}

private fun previousTicket(ticket: SupportTicketView): SupportTicketSummary? =
    ticket.previousTicketId?.let { id -> SupportRepository.tickets.value.firstOrNull { it.id == id } }

@Composable
private fun FollowsLine(previous: SupportTicketSummary) {
    Row(
        Modifier.fillMaxWidth().padding(start = THREAD_INSET, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(supportIcon("link-01"), null, Modifier.size(14.dp), tint = SupportFaint)
        Text("Follows ticket #${previous.number} ·", color = SocialTextSecondary, style = supportStyle(13))
        Text(
            "View",
            Modifier.control("View ticket #${previous.number}", { SupportNavigation.go(SupportRoute.Ticket(previous.id)) }, A11yRole.Link, shape = PolyTheme.shape(4.dp), indication = false),
            color = supportAccentText(),
            style = supportStyle(13, FontWeight.Medium),
        )
    }
}

@Composable
private fun ClosedNote() {
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon("info", null, Modifier.padding(top = 2.dp).size(14.dp), tint = SocialTextSecondary)
        Text("This ticket is closed. Replying starts a new ticket that links back to this one.", Modifier.weight(1f), color = SocialTextSecondary, style = supportStyle(13, line = 18))
    }
}

@Composable
private fun DayLine(text: String) {
    Text(text, Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 6.dp), color = SupportFaint, style = supportStyle(12), textAlign = TextAlign.Center)
}

private fun systemIcon(content: String): String = when {
    content.contains(" says the test build ") -> supportIcon(if (content.endsWith(": fixed")) "check" else "refresh-cw-01")
    content.contains("reopened", ignoreCase = true) -> supportIcon("refresh-cw-01")
    content.contains("chose not to send", ignoreCase = true) -> supportIcon("x-circle")
    MOVED_TO.containsMatchIn(content) || SPLIT_FROM.containsMatchIn(content) -> supportIcon("scissors-01")
    content.contains("AI assistant", ignoreCase = true) -> supportIcon("logo")
    content.startsWith("Added to a known issue", ignoreCase = true) -> supportIcon("alert-triangle")
    content.startsWith("Closed", ignoreCase = true) -> "lock"
    content.contains("linked", ignoreCase = true) -> supportIcon("link-01")
    content.contains("solved", ignoreCase = true) || content.contains("fixed it yourself", ignoreCase = true) -> supportIcon("check")
    MERGED.containsMatchIn(content) -> supportIcon("git-merge")
    content.startsWith("Passed", ignoreCase = true) -> supportIcon("users-01")
    content.contains("picked up", ignoreCase = true) || content.contains("team", ignoreCase = true) -> supportIcon("user-01")
    else -> "info"
}

@Composable
private fun SystemLine(message: SupportMessage) {
    val content = message.content.orEmpty()
    val moved = MOVED_TO.find(content)?.groupValues?.get(1)?.toLongOrNull()
    val split = SPLIT_FROM.find(content)?.groupValues?.get(1)?.toLongOrNull()
    val number = moved ?: split
    val target = number?.let { SupportRepository.tickets.value.firstOrNull { ticket -> ticket.number == it } }
    if (target != null) {
        NoteLine(systemIcon(content), content, if (moved != null) "Open" else "View") { SupportNavigation.go(SupportRoute.Ticket(target.id)) }
        return
    }
    val notMe = SupportRepository.linkNotice.collectAsState().value?.notMeUrl
    if (notMe != null && content.contains("was linked to this account", ignoreCase = true)) {
        NoteLine(systemIcon(content), content, "Not me") { ClientPlatform.openUri(notMe) }
        return
    }
    val time = clockTime(message.createdAt)
    NoteLine(systemIcon(content), if (time.isEmpty()) content else "$content · $time")
}

@Composable
private fun LeftOutLine(file: SupportRepository.LeftOutFile, maxBytes: Long) {
    NoteLine(supportIcon("alert-circle"), "${file.name} is over ${sizeLimit(maxBytes)}, so it wasn't sent · ${clockTime(Instant.ofEpochMilli(file.at).toString())}")
}

@Composable
private fun NoteLine(icon: String, text: String, link: String? = null, onLink: () -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().padding(start = THREAD_INSET, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(14.dp), tint = SupportFaint)
        if (link == null) {
            Text(text, Modifier.weight(1f), color = SocialTextSecondary, style = supportStyle(13), legacyFormatting = false)
        } else {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Text("$text · ", color = SocialTextSecondary, style = supportStyle(13), legacyFormatting = false)
                Text(link, Modifier.control(link, onLink, A11yRole.Link, shape = PolyTheme.shape(4.dp), indication = false), color = lerp(SocialTextPrimary, PolyTheme.accent, 0.6f), style = supportStyle(13, FontWeight.Medium), maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun Avatar(message: SupportMessage) {
    when {
        message.fromContact -> PlayerHead(playerId = ClientPlatform.localPlayerUuid(), size = AVATAR, modifier = Modifier.padding(top = 2.dp), shape = PolyTheme.shape(AVATAR * 0.22f))
        message.authorKind == "staff" -> Box(Modifier.padding(top = 2.dp)) { IconTile(supportIcon("logo"), AVATAR, 20.dp, fill = PolyTheme.accent, tint = PolyTheme.current.accentTextColor) }
        else -> Box(Modifier.padding(top = 2.dp)) { IconTile(supportIcon("logo"), AVATAR, 20.dp) }
    }
}

private fun authorName(message: SupportMessage): String = when {
    message.fromContact -> message.authorName ?: ClientPlatform.localPlayerName()
    message.authorKind == "auto" -> message.authorName ?: "Polyfrost Support"
    else -> message.authorName ?: "Polyfrost team"
}

@Composable
private fun AuthorLine(name: String, time: String, staff: Boolean = false, automatic: Boolean = false) {
    Row(Modifier.height(20.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name, color = SocialTextPrimary, style = supportStyle(15, FontWeight.SemiBold, 20), maxLines = 1, softWrap = false, legacyFormatting = false)
        if (staff) Text("· Polyfrost team", color = SocialTextSecondary, style = supportStyle(15, line = 20), maxLines = 1, softWrap = false)
        if (automatic) AutomaticTag()
        Text(time, color = SupportFaint, style = supportStyle(11), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun AutomaticTag() {
    val shape = PolyTheme.shape(4.dp)
    Box(Modifier.height(18.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
        Text("AUTOMATIC", color = SocialTextSecondary, style = supportStyle(10, FontWeight.Bold, spacing = 0.5f), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun MessageItem(
    ticketId: String,
    message: SupportMessage,
    editing: Boolean,
    continued: Boolean,
    onEdit: (Long?) -> Unit,
    extra: (@Composable () -> Unit)? = null,
    dayPrefix: String? = null,
    hiddenLinks: List<String> = emptyList(),
) {
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val own = message.fromContact && !message.deleted
    Box(Modifier.fillMaxWidth().hoverable(source).background(if (hovered || editing) SupportHover else Color.Transparent)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (continued) 1.dp else 6.dp, bottom = if (continued) 1.dp else 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (continued) Gutter(message.createdAt, hovered) else Avatar(message)
            Column(Modifier.weight(1f)) {
                if (!continued) {
                    AuthorLine(
                        authorName(message),
                        listOfNotNull(dayPrefix, clockTime(message.createdAt)).joinToString(" "),
                        staff = message.authorKind == "staff",
                        automatic = message.authorKind == "auto",
                    )
                }
                if (editing) {
                    EditBox(message.content.orEmpty(), onCancel = { onEdit(null) }) { text ->
                        SupportRepository.editMessage(ticketId, message.id, text)
                        onEdit(null)
                    }
                    return@Column
                }
                when {
                    message.deleted && !message.fromContact -> DeletedText("Removed by the Polyfrost team")
                    message.deleted -> DeletedText(if (message.channel == "discord") "You deleted this message on Discord" else "You deleted this message")
                    else -> {
                        val text = hiddenLinks.fold(message.content.orEmpty()) { content, link -> content.replace(link, "") }.trim()
                        val edited = if (message.editedAt != null) "(edited)" else null
                        if (text.isNotBlank()) SupportRichText(text, SocialTextPrimary.copy(alpha = SocialTextPrimary.alpha * 0.92f), supportStyle(15, line = 22), suffix = edited)
                        if (message.attachments.isNotEmpty()) {
                            FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                message.attachments.forEach { FileChip(it) }
                            }
                        }
                        if (message.fromContact && message.channel == "discord") DiscordTag()
                        extra?.let { Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { it() } }
                    }
                }
            }
        }
        if (hovered && !editing && !message.deleted && (!message.content.isNullOrBlank() || (own && message.attachments.isNotEmpty()))) {
            MessageTools(ticketId, message, own, Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = (-16).dp), onEdit)
        }
    }
}

@Composable
private fun MessageTools(ticketId: String, message: SupportMessage, own: Boolean, modifier: Modifier, onEdit: (Long?) -> Unit) {
    val left by produceState(editMinutesLeft(message), message.id) {
        while (true) {
            delay(TOOLS_TICK_MS)
            value = editMinutesLeft(message)
        }
    }
    val discord = message.channel == "discord"
    val canEdit = own && !discord && left > 0
    val copy = !message.content.isNullOrBlank()
    val shape = PolyTheme.shape(8.dp)
    Box(modifier, contentAlignment = Alignment.TopEnd) {
        if (canEdit || copy) {
            ToolStrip(Modifier) {
                if (canEdit) {
                    Text("$left min left", Modifier.padding(start = 4.dp, end = 8.dp), color = SupportFaint, style = supportStyle(11), maxLines = 1, softWrap = false)
                    ToolButton("edit-02", "Edit") { onEdit(message.id) }
                }
                if (copy) ToolButton("copy-01", "Copy") { copyText(message.content.orEmpty()) }
                if (canEdit) ToolButton("trash-01", "Delete") { SupportRepository.deleteMessage(ticketId, message.id) }
            }
        }
        if (own && !canEdit) {
            Box(
                Modifier.offset(y = if (copy) (-44).dp else 0.dp).widthIn(max = 250.dp).clip(shape).background(SocialPopupBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 10.dp, vertical = 7.dp),
            ) {
                Text(
                    if (discord) "You sent this on Discord. Edit or delete it there." else "You can change a message for 15 minutes after sending it.",
                    color = SocialTextPrimary,
                    style = supportStyle(12, line = 16),
                )
            }
        }
    }
}

@Composable
private fun ToolStrip(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier.clip(shape).background(SocialPopupBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

@Composable
private fun ToolButton(icon: String, label: String, onClick: () -> Unit) {
    IconButton(icon = supportIcon(icon), contentDescription = label, onClick = onClick, modifier = Modifier.size(30.dp), tint = SocialTextSecondary)
}

private fun editMinutesLeft(message: SupportMessage): Int {
    val sent = SupportRepository.parseTime(message.createdAt) ?: return 0
    val remaining = SupportRepository.EDIT_WINDOW_MS - (System.currentTimeMillis() - sent)
    return if (remaining <= 0) 0 else ((remaining + MINUTE_MS - 1) / MINUTE_MS).toInt()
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

@Composable
private fun DiscordTag() {
    Row(
        Modifier.padding(top = 4.dp).height(16.dp).clip(PolyTheme.shape(4.dp)).background(DISCORD_BLURPLE).padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(supportIcon("discord"), null, Modifier.size(12.dp), tint = Color.White)
        Text("DISCORD", color = Color.White, style = supportStyle(10, FontWeight.SemiBold, spacing = 0.3f), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun DeletedText(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(supportIcon("trash-01"), null, Modifier.size(14.dp), tint = SupportFaint)
        Text(text, color = SupportFaint, style = supportStyle(14, line = 22).copy(fontStyle = FontStyle.Italic))
    }
}

private fun isText(file: SupportAttachment): Boolean =
    file.contentType.startsWith("text/") || file.fileName.endsWith(".log") || file.fileName.endsWith(".txt")

private fun fileIcon(file: SupportAttachment): String =
    if (file.contentType.startsWith("image/")) supportIcon("image-01") else supportIcon("file-04")

@Composable
private fun FileChip(file: SupportAttachment) {
    FileChipBox(fileIcon(file), file.fileName, if (file.gone) "no longer available" else fileSize(file.sizeBytes))
}

@Composable
private fun FileChipBox(icon: String, name: String, detail: String, bad: Boolean = false) {
    val shape = PolyTheme.shape(8.dp)
    val tone = if (bad) lerp(SocialTextPrimary, SupportDnd, 0.8f) else SocialTextPrimary
    val edge = if (bad) supportMix(SocialBorderColor, SupportDnd, 0.5f) else SocialBorderColor
    Row(
        Modifier.height(34.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, edge, shape).padding(start = 8.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = tone)
        Text(name, Modifier.widthIn(max = 220.dp), color = tone, style = supportStyle(13), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
        Text(detail, color = SupportFaint, style = supportStyle(12), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun LimitNotice(icon: String, tone: Color, fill: Float, text: String) {
    val shape = PolyTheme.shape(8.dp)
    val ink = lerp(SocialTextPrimary, tone, 0.75f)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(tone.copy(alpha = fill)).padding(horizontal = 12.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(14.dp), tint = ink)
        Text(text, Modifier.weight(1f), color = ink, style = supportStyle(13, line = 18), legacyFormatting = false)
    }
}

@Composable
internal fun EditBox(initial: String, onCancel: () -> Unit, error: String? = null, saving: Boolean = false, onSave: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    val limits by SupportRepository.limits.collectAsState()
    val focus = remember { FocusRequester() }
    val save = { if (!saving && text.isNotBlank()) onSave(text.trim()) }
    val shape = PolyTheme.shape(8.dp)
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        BasicTextField(
            value = text,
            onValueChange = { if (!saving) text = it.take(limits.maxMessageChars) },
            readOnly = saving,
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(SupportSunken)
                .border(SocialBorderWidth, PolyTheme.accent, shape)
                .padding(horizontal = 10.dp, vertical = 8.dp)
                .focusRequester(focus)
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    when {
                        event.key == Key.Escape -> {
                            onCancel()
                            true
                        }
                        (event.key == Key.Enter || event.key == Key.NumPadEnter) && !event.isShiftPressed -> {
                            save()
                            true
                        }
                        else -> false
                    }
                },
            textStyle = supportStyle(15, line = 22).copy(color = SocialTextPrimary),
            cursorBrush = SolidColor(SocialTextPrimary),
        )
        error?.let { Text(it, Modifier.padding(top = 5.dp), color = SocialDangerText, style = supportStyle(13), legacyFormatting = false) }
        Row(Modifier.padding(top = 5.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            HintAction("Enter to", "save", save)
            HintAction("Esc to", "cancel", onCancel)
        }
    }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

@Composable
private fun HintAction(lead: String, action: String, onClick: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(lead, color = SupportFaint, style = supportStyle(12), maxLines = 1, softWrap = false)
        Text(action, Modifier.control(action, onClick, A11yRole.Link, shape = PolyTheme.shape(4.dp), indication = false), color = lerp(SocialTextPrimary, PolyTheme.accent, 0.6f), style = supportStyle(13, FontWeight.Medium), maxLines = 1, softWrap = false)
    }
}

@Composable
private fun PendingItem(bubble: PendingMessage, continued: Boolean) {
    var editing by remember(bubble.key) { mutableStateOf(false) }
    var editError by remember(bubble.key) { mutableStateOf<String?>(null) }
    var saving by remember(bubble.key) { mutableStateOf(false) }
    val failed = bubble.state as? PendingState.Failed
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(Modifier.fillMaxWidth().hoverable(source).background(if (hovered || editing) SupportHover else Color.Transparent)) {
        Row(
            Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = if (continued) 1.dp else 6.dp, bottom = if (continued) 1.dp else 2.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (continued) {
                Box(Modifier.width(AVATAR))
            } else {
                PlayerHead(playerId = ClientPlatform.localPlayerUuid(), size = AVATAR, modifier = Modifier.padding(top = 2.dp), shape = PolyTheme.shape(AVATAR * 0.22f))
            }
            Column(Modifier.weight(1f)) {
                if (!continued) AuthorLine(ClientPlatform.localPlayerName(), clockTime(Instant.ofEpochMilli(bubble.createdAt).toString()))
                if (editing) {
                    EditBox(
                        bubble.content,
                        onCancel = {
                            editing = false
                            editError = null
                        },
                        error = editError,
                        saving = saving,
                    ) {
                        editError = null
                        saving = true
                        SupportRepository.editPending(bubble.key, it) { error ->
                            saving = false
                            editError = error
                            if (error == null) editing = false
                        }
                    }
                    return@Column
                }
                if (bubble.content.isNotBlank()) {
                    Box(Modifier.alpha(0.55f)) { SupportRichText(bubble.content, SocialTextPrimary.copy(alpha = SocialTextPrimary.alpha * 0.92f), supportStyle(15, line = 22)) }
                }
                if (bubble.files.isNotEmpty()) {
                    FlowRow(Modifier.padding(top = 6.dp).alpha(0.55f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        bubble.files.forEach { file ->
                            FileChipBox(supportIcon(if (file.text) "file-04" else "image-01"), file.name, fileSize(file.sizeBytes))
                        }
                    }
                }
                if (failed != null) {
                    Row(Modifier.padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(supportIcon("alert-circle"), null, Modifier.size(14.dp), tint = SocialDangerText)
                        if (failed.refused) {
                            Text("Couldn't send", Modifier.weight(1f, fill = false), color = SocialDangerText, style = supportStyle(13, FontWeight.Medium))
                        } else {
                            Text(failed.text, Modifier.weight(1f, fill = false), color = SocialDangerText, style = supportStyle(13), legacyFormatting = false)
                        }
                        Text("Retry", Modifier.control("Retry", { SupportRepository.retry(bubble.key) }, shape = PolyTheme.shape(4.dp), indication = false), color = supportAccentText(), style = supportStyle(13, FontWeight.Medium))
                        Text("Delete", Modifier.control("Delete", { SupportRepository.deletePending(bubble.key) }, shape = PolyTheme.shape(4.dp), indication = false), color = supportAccentText(), style = supportStyle(13, FontWeight.Medium))
                    }
                    if (failed.refused) {
                        Text(failed.text, Modifier.padding(start = 20.dp, top = 2.dp), color = SocialTextSecondary, style = supportStyle(13, line = 19), legacyFormatting = false)
                    }
                } else if (bubble.state is PendingState.Sending) {
                    Text("Sending…", Modifier.padding(top = 2.dp), color = SupportFaint, style = supportStyle(12))
                }
            }
        }
        if (hovered && !editing && bubble.state is PendingState.Queued) {
            ToolStrip(Modifier.align(Alignment.TopEnd).offset(x = (-16).dp, y = (-16).dp)) {
                ToolButton("edit-02", "Edit") { editing = true }
                ToolButton("trash-01", "Delete") { SupportRepository.deletePending(bubble.key) }
            }
        }
    }
}

@Composable
private fun RequestCard(ticket: SupportTicketView, request: SupportRequest, asker: String) {
    if (request.kind == "spark_profile") {
        SparkCard(request)
        return
    }
    val states by SupportRepository.requestStates.collectAsState()
    val state = states[request.id]
    var picking by remember(request.id) { mutableStateOf(false) }
    val file = remember(request.id, state) { SupportFiles.forRequest(request.kind) }
    val label = SupportRepository.requestLabel(request.kind)
    val screenshot = request.kind == "screenshot"
    val send: () -> Unit = {
        if (screenshot) picking = !picking else SupportRepository.fulfil(request)
    }
    when {
        state is RequestState.Sent -> RequestRow(
            supportIcon("check"),
            SocialSuccessColor,
            0.07f,
            if (state.missed.isEmpty()) "Sent $label" else "Sent part of $label",
            listOfNotNull(
                if (request.kind == "launcher_log") "OneClient logs folder · ${filesText(state.files)}, ${fileSize(state.sizeBytes)}" else "${state.name} · ${fileSize(state.sizeBytes)}",
                "private details removed".takeIf { state.redacted },
                state.missed.takeIf { it.isNotEmpty() }?.let { "${joinNames(it)} didn't go through" },
            ).joinToString(" · "),
            edge = 0.35f,
        )
        request.status == "fulfilled" -> RequestRow(
            supportIcon("check"),
            SocialSuccessColor,
            0.07f,
            "Sent $label",
            null,
            edge = 0.35f,
        )
        state == RequestState.Sending -> RequestRow(
            requestIcon(request.kind),
            PolyTheme.accent,
            0.08f,
            "Sending $label",
            "Removing private details, then uploading…",
            iconTint = SocialTextPrimary,
            bar = true,
        ) {
            SupportButton("Cancel", { SupportRepository.cancelFulfil(request) }, small = true)
        }
        state is RequestState.Missing -> {
            val closest = state.closest
            val crash = request.kind == "crash_report" || request.kind == "hs_err"
            val hint = if (closest != null && crash) " Your ${pickedNoun(closest)} may still show the crash." else ""
            RequestRow(supportIcon("alert-circle"), SupportDnd, 0.07f, "No ${requestNoun(request.kind)} found", "PolyPlus didn't find one in this instance.$hint") {
                if (closest != null) SupportButton("Send ${pickedNoun(closest)}", { SupportRepository.fulfil(request, closest) }, primary = true, small = true)
            }
        }
        state is RequestState.Failed && state.tooBig -> RequestRow(
            supportIcon("alert-circle"),
            SupportDnd,
            0.07f,
            "${state.name ?: requestNoun(request.kind)} is too big to send from the game",
            "Open this ticket in Discord and attach it there.",
        ) {
            DiscordButton(ticket)
        }
        state is RequestState.Failed -> RequestRow(
            supportIcon("alert-circle"),
            SupportDnd,
            0.07f,
            "Couldn't upload ${state.name ?: requestNoun(request.kind)}",
            state.text,
        ) {
            SupportButton("Retry", { SupportRepository.fulfil(request, state.file ?: SupportFiles.forRequest(request.kind)) }, primary = true, small = true)
        }
        state is RequestState.WrongFile -> RequestRow(
            supportIcon("alert-circle"),
            SupportDnd,
            0.07f,
            "${state.name} isn't the file they asked for",
            "It's on the ticket now, but they still need the ${requestNoun(request.kind)}.",
        ) {
            SupportButton("Try again", { SupportRepository.cancelFulfil(request) }, small = true)
        }
        request.status == "declined" -> RequestRow(
            requestIcon(request.kind),
            SupportFaint,
            0f,
            "You didn't send $label",
            "It stays here if you change your mind.",
            edge = 0f,
        ) {
            SupportButton("Send anyway", send, small = true)
        }
        else -> RequestRow(
            requestIcon(request.kind),
            PolyTheme.accent,
            0.08f,
            "$asker asked for $label",
            requestDetail(request.kind, file),
            iconTint = SocialTextPrimary,
            below = {
                Text(
                    "I can't send this",
                    Modifier.control("I can't send this", { SupportRepository.decline(request) }, shape = PolyTheme.shape(4.dp), indication = false),
                    color = SocialTextSecondary,
                    style = supportStyle(11, line = 14),
                    legacyFormatting = false,
                    maxLines = 1,
                    softWrap = false,
                )
            },
        ) {
            if (screenshot) SupportButton("Choose", send, small = true) else SupportButton("Send", send, primary = true, small = true)
        }
    }
    if (picking && state !is RequestState.Sent && request.status != "fulfilled") {
        SupportCard(Modifier.widthIn(max = 540.dp)) {
            ScreenshotChoice { chosen ->
                picking = false
                SupportRepository.fulfil(request, SupportFiles.screenshot(chosen))
            }
        }
    }
}

private fun requestIcon(kind: String): String = when (kind) {
    "launcher_log" -> supportIcon("folder")
    "mod_list" -> supportIcon("list")
    "screenshot" -> supportIcon("image-01")
    else -> supportIcon("file-04")
}

private fun requestNoun(kind: String): String = when (kind) {
    "crash_report" -> "crash report"
    "hs_err" -> "Java crash file"
    "latest_log" -> "latest log"
    "launcher_log" -> "launcher logs"
    "mod_list" -> "mod list"
    "screenshot" -> "screenshot"
    else -> "file"
}

private fun pickedNoun(file: SupportFiles.PickedFile): String = when {
    file.name == "latest.log" -> "latest log"
    file.name.startsWith("hs_err_pid") -> "Java crash file"
    file.kind == SupportFiles.Kind.CRASH_REPORT -> "crash report"
    else -> file.name
}

private fun requestDetail(kind: String, file: SupportFiles.PickedFile?): String? = when {
    kind == "screenshot" -> "Pick one from your screenshots folder"
    file == null -> null
    kind == "mod_list" -> "${file.generated.orEmpty().lines().count { it.isNotBlank() }} mods with versions"
    kind == "latest_log" -> "logs/latest.log · ${fileSize(file.sizeBytes)}"
    kind == "crash_report" -> "${file.name} · newest"
    kind == "hs_err" -> "${file.name} · ${modifiedText(file)}"
    kind == "launcher_log" -> "OneClient logs folder · ${filesText(file.parts.size.coerceAtLeast(1))}, ${fileSize(file.sizeBytes)}"
    else -> "${file.name} · ${fileSize(file.sizeBytes)}"
}

private fun filesText(count: Int): String = if (count == 1) "1 file" else "$count files"

private fun modifiedText(file: SupportFiles.PickedFile): String {
    val modified = file.source?.lastModified()?.takeIf { it > 0 } ?: return fileSize(file.sizeBytes)
    return openedText(Instant.ofEpochMilli(modified).toString()).replaceFirstChar { it.lowercase() }
}

@Composable
private fun ScreenshotChoice(onPick: (File) -> Unit) {
    val files = remember { SupportFiles.screenshots() }
    var chosen by remember { mutableStateOf<File?>(null) }
    if (files.isEmpty()) {
        Text("No screenshots yet. Press F2 in game to take one.", color = SocialTextSecondary, style = supportStyle(12))
        return
    }
    ScreenshotRows(files) { file ->
        Checkbox(checked = chosen == file, onCheckedChange = { chosen = if (it) file else null }, label = file.name)
    }
    TextButton(text = "Send", onClick = { chosen?.let(onPick) }, style = ControlStyle.Primary, enabled = chosen != null)
}

@Composable
internal fun ScreenshotRows(files: List<File>, row: @Composable (File) -> Unit) {
    ScrollContainer(rememberScrollState(), Modifier.fillMaxWidth().heightIn(max = SCREENSHOT_LIST_HEIGHT)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            files.forEach { row(it) }
        }
    }
}

@Composable
private fun SparkCard(request: SupportRequest) {
    val sparks by SupportRepository.spark.collectAsState()
    val state = sparks[request.id]
    val now by produceState(System.currentTimeMillis(), state) {
        while (state is SparkState.Running) {
            value = System.currentTimeMillis()
            delay(250)
        }
    }
    when {
        state is SparkState.Done -> RequestRow(
            supportIcon("check"),
            SocialSuccessColor,
            0.07f,
            "Sent your spark profile",
            "${state.url.removePrefix("https://")} · ${SupportRepository.SPARK_SECONDS} seconds",
            edge = 0.35f,
        )
        request.status == "fulfilled" -> RequestRow(
            supportIcon("check"),
            SocialSuccessColor,
            0.07f,
            "Sent your spark profile",
            request.sparkUrl?.removePrefix("https://"),
            edge = 0.35f,
        )
        state is SparkState.Running -> {
            val elapsed = ((now - state.startedAt) / 1000L).toInt().coerceIn(0, state.seconds)
            RequestRow(
                supportIcon("zap"),
                PolyTheme.accent,
                0.08f,
                "Recording a spark profile · ${clockText(elapsed)} of ${clockText(state.seconds)}",
                "Play like you normally do, and do what causes the lag.",
                iconTint = SocialTextPrimary,
                bar = true,
                progress = elapsed.toFloat() / state.seconds,
            ) {
                SupportButton("Cancel", { SupportRepository.cancelSpark(request) }, small = true)
            }
        }
        state == SparkState.Uploading -> RequestRow(
            supportIcon("zap"),
            PolyTheme.accent,
            0.08f,
            "Sending your spark profile",
            "spark is uploading it now…",
            iconTint = SocialTextPrimary,
            bar = true,
        )
        !SparkCompat.installed -> RequestRow(
            supportIcon("zap"),
            SupportFaint,
            0f,
            "spark isn't installed",
            "Install spark from Modrinth and restart the game, then press Start here.",
            iconTint = SocialTextPrimary,
            edge = 0f,
        ) {
            SupportButton("Get spark", { ClientPlatform.openUri(SPARK_PAGE) }, small = true)
        }
        state is SparkState.Failed -> RequestRow(
            supportIcon("alert-circle"),
            SupportDnd,
            0.07f,
            "The spark profile didn't finish",
            state.text,
        ) {
            SupportButton("Try again", { SupportRepository.startSpark(request) }, primary = true, small = true)
        }
        else -> RequestRow(
            supportIcon("zap"),
            PolyTheme.accent,
            0.08f,
            "Support asked for a performance profile.",
            "PolyPlus records ${SupportRepository.SPARK_SECONDS} seconds with spark. Join a server where it stutters, then press Start.",
            iconTint = SocialTextPrimary,
        ) {
            SupportButton("Start", { SupportRepository.startSpark(request) }, primary = true, small = true)
        }
    }
}

private fun clockText(seconds: Int): String = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun TestBuildCard(ticket: SupportTicketView, build: SupportTestBuild) {
    var note by remember(build.id) { mutableStateOf<String?>(null) }
    var error by remember(build.id) { mutableStateOf<String?>(null) }
    val shape = PolyTheme.shape(10.dp)
    val line = if (build.bad) supportMix(SocialBorderColor, SupportDnd, 0.45f) else SocialBorderColor
    Column(
        Modifier
            .padding(top = 8.dp)
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(SocialCardBackground)
            .border(SocialBorderWidth, line, shape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(if (build.bad) SupportDnd.copy(alpha = 0.08f) else Color.Transparent)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.size(32.dp).clip(PolyTheme.shape(7.dp)).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, PolyTheme.shape(7.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(supportIcon("package-01"), null, Modifier.size(16.dp), tint = SocialTextPrimary)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    "${build.uploadedByName ?: "The developer"} sent a test build: ${build.fileName}",
                    color = SocialTextPrimary,
                    style = supportStyle(14, FontWeight.SemiBold, 19),
                    legacyFormatting = false,
                )
                if (build.bad) {
                    Text("Don't use this build", color = supportMix(SocialTextPrimary, SupportDnd, 0.8f), style = supportStyle(12, FontWeight.SemiBold, 16))
                } else if (!LauncherEnvironment.isOneClient && build.pageUrl != null) {
                    Text("Get it from the download page and install it yourself. Check the hash matches before you use it.", color = SocialTextSecondary, style = supportStyle(12, line = 16))
                } else {
                    Text("Install it from OneClient. The game can't replace its own files while it's running.", color = SocialTextSecondary, style = supportStyle(12, line = 16))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(SocialBorderWidth).background(line))
        Spacer(Modifier.height(4.dp))
        build.projectName?.let { BuildFact("Project", it) }
        if (build.sha256.length > 8) BuildFact("SHA-256", "${build.sha256.take(4)}…${build.sha256.takeLast(4)}")
        note?.let {
            Row(
                Modifier
                    .padding(start = 12.dp, end = 12.dp, top = 6.dp)
                    .fillMaxWidth()
                    .clip(PolyTheme.shape(8.dp))
                    .background(SocialCardBackground)
                    .border(SocialBorderWidth, SocialBorderColor, PolyTheme.shape(8.dp))
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(supportIcon("info"), null, Modifier.padding(top = 2.dp).size(14.dp), tint = SocialTextSecondary)
                Text(it, color = SocialTextSecondary, style = supportStyle(13, line = 18))
            }
        }
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth().height(SocialBorderWidth).background(line))
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val page = build.pageUrl
            if (!LauncherEnvironment.isOneClient && page != null && !build.bad) {
                SupportButton("Open the download page", { ClientPlatform.openUri(page) }, icon = supportIcon("link-external-01"), primary = true, small = true)
            } else {
                SupportButton(
                    "Open in OneClient",
                    {
                        SupportRepository.openInLauncher(ticket.id) { result ->
                            note = result?.takeIf { it == SupportRepository.LAUNCHER_CLOSED }
                            error = result?.takeIf { it != SupportRepository.LAUNCHER_CLOSED }
                        }
                    },
                    icon = supportIcon("logo"),
                    primary = !build.bad,
                    small = true,
                    enabled = !build.bad,
                )
            }
            error?.let { Text(it, color = SocialDangerText, style = supportStyle(12)) }
        }
        TestBuildOutcome(ticket, build, line)
    }
}

@Composable
private fun TestBuildOutcome(ticket: SupportTicketView, build: SupportTestBuild, line: Color) {
    var changing by remember(build.id) { mutableStateOf(false) }
    var sending by remember(build.id) { mutableStateOf(false) }
    var error by remember(build.id) { mutableStateOf<String?>(null) }
    val open = !build.bad && build.releasedAt == null
    val answer = build.outcome
    val asking = open && (changing || (answer == null && build.asksOutcome))
    if (!asking && answer == null) return
    val pick = { outcome: String ->
        sending = true
        error = null
        SupportRepository.answerTestBuild(ticket.id, build.id, outcome) { failed ->
            sending = false
            error = failed
            if (failed == null) changing = false
        }
    }
    Box(Modifier.fillMaxWidth().height(SocialBorderWidth).background(line))
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        if (asking) {
            Text("Did the test build fix it?", color = SocialTextSecondary, style = supportStyle(12, line = 17))
            FlowRow(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OUTCOMES.forEach { (outcome, label) ->
                    SupportButton(label, { pick(outcome) }, small = true, selected = changing && answer == outcome, enabled = !sending)
                }
            }
        } else if (answer != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(supportIcon("check"), null, Modifier.size(14.dp), tint = SocialTextPrimary)
                Text("You said: ${outcomeLabel(answer)}", color = SocialTextPrimary, style = supportStyle(12, line = 17))
            }
            Text("Thanks. We told ${build.uploadedByName ?: "the developer"}.", color = SocialTextSecondary, style = supportStyle(12, line = 17), legacyFormatting = false)
            if (open) SupportButton("Change answer", { changing = true }, Modifier.padding(top = 6.dp), small = true)
        }
        error?.let { Text(it, Modifier.padding(top = 4.dp), color = SocialDangerText, style = supportStyle(12)) }
    }
}

private val OUTCOMES = listOf(
    SupportRepository.OUTCOME_FIXED to "Fixed",
    SupportRepository.OUTCOME_STILL_BROKEN to "Still broken",
    SupportRepository.OUTCOME_NEW_PROBLEM to "New problem",
)

private fun outcomeLabel(outcome: String): String = OUTCOMES.firstOrNull { it.first == outcome }?.second ?: outcome

@Composable
private fun BuildFact(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = SocialTextSecondary, style = supportStyle(13))
        Text(value, color = SocialTextPrimary, style = supportStyle(if (label == "SHA-256") 12 else 13, FontWeight.Medium), legacyFormatting = false)
    }
}

private fun installedVersion(build: SupportTestBuild): String? {
    val name = build.projectName ?: return null
    val project = SupportRepository.projects.value.firstOrNull { it.name.equals(name, ignoreCase = true) || it.slug.equals(name, ignoreCase = true) || it.id == name } ?: return null
    return SupportClientInfo.polyfrostMods().firstOrNull { it.id in project.modIds }?.version
}

@Composable
private fun LeftOutFiles(ticket: SupportTicketView) {
    val leftOut by SupportRepository.leftOut.collectAsState()
    val files = leftOut[ticket.id].orEmpty().filterNot { it.handled }.map { it.name }.distinct()
    if (files.isEmpty()) return
    val one = files.size == 1
    val waiting = ticket.slot == null
    RequestRow(
        supportIcon("alert-circle"),
        SupportDnd,
        0.07f,
        "${joinNames(files)} ${if (one) "is" else "are"} too big to send from the game",
        if (waiting) "Waiting for a free support bot on Discord." else "Open this ticket in Discord and attach ${if (one) "it" else "them"} there.",
    ) {
        if (!waiting) DiscordButton(ticket)
    }
}

@Composable
internal fun RequestRow(
    icon: String,
    tone: Color,
    fill: Float,
    title: String,
    detail: String?,
    modifier: Modifier = Modifier,
    edge: Float = 0.4f,
    iconTint: Color = tone,
    bar: Boolean = false,
    progress: Float? = null,
    below: (@Composable () -> Unit)? = null,
    right: (@Composable RowScope.() -> Unit)? = null,
) {
    val shape = PolyTheme.shape(10.dp)
    Column(
        modifier
            .widthIn(max = 540.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(supportMix(SocialCardBackground, tone, fill))
            .border(SocialBorderWidth, supportMix(SocialBorderColor, tone, edge), shape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.size(34.dp).clip(PolyTheme.shape(8.dp)).background(SupportDeep), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(16.dp), tint = iconTint)
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = SocialTextPrimary, style = supportStyle(14, FontWeight.SemiBold, 19), legacyFormatting = false)
                detail?.let { Text(it, color = SocialTextSecondary, style = supportStyle(12, line = 17), legacyFormatting = false) }
            }
            if (below != null) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    right?.let { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = it) }
                    below()
                }
            } else {
                right?.let { Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically, content = it) }
            }
        }
        if (bar) ProgressBar(progress, Modifier.fillMaxWidth())
    }
}

@Composable
internal fun DiscordButton(ticket: SupportTicketView) {
    val discord by DiscordLink.state.collectAsState()
    if (ticket.slot == null) {
        Text("Waiting for a free support bot on Discord.", color = SocialTextSecondary, style = supportStyle(12))
        return
    }
    if (discord.link != null) {
        SupportButton("Open in Discord", { SupportRepository.openInDiscord(ticket.id) { SupportRepository.startLink() } }, icon = supportIcon("discord"), primary = true, small = true)
    } else {
        SupportButton("Link Discord", { SupportRepository.startLink() }, icon = supportIcon("discord"), primary = true, small = true)
    }
}

private class MergeTarget(val number: Long?, val id: String?)

private fun mergedInto(ticket: SupportTicketView): MergeTarget? =
    ticket.messages.asReversed().firstNotNullOfOrNull { message ->
        val number = message.content?.let { MERGED.find(it) }?.groupValues?.get(1)?.toLongOrNull()
        if (number == null && message.mergedIntoId == null) null else MergeTarget(number, message.mergedIntoId)
    }

private fun fixNote(ticket: SupportTicketView): String? {
    if (ticket.issues.isNotEmpty()) return issueFixNote(ticket)
    val text = ticket.messages.lastOrNull { it.authorKind == "auto" && it.content?.contains("The fix is out") == true }?.content ?: return null
    val found = FIX_OUT.find(text)
    val project = found?.groupValues?.get(1).orEmpty()
    val version = found?.groupValues?.get(2).orEmpty()
    val update = if (project.isNotEmpty() && version.isNotEmpty()) "Update $project to $version. " else ""
    return "${update}Reply here if it still happens, and the ticket opens again."
}

private fun issueFixNote(ticket: SupportTicketView): String? {
    val fixed = ticket.issues.lastOrNull {
        it.state == "closed_completed" && !it.fixedInVersion.isNullOrBlank() && (it.progress == null || it.progress == "fixed")
    } ?: return null
    val projects = SupportRepository.projects.value
    val project = fixed.fixedModId?.let { mod -> projects.firstOrNull { mod in it.modIds || it.id == mod || it.slug == mod }?.name }
        ?: ticket.projectIds.firstNotNullOfOrNull { id -> projects.firstOrNull { it.id == id }?.name }
        ?: fixed.repo.substringAfterLast('/').takeIf(String::isNotBlank)
    val update = project?.let { "Update $it to ${fixed.fixedInVersion}. " }.orEmpty()
    return "${update}Reply here if it still happens, and the ticket opens again."
}

@Composable
private fun FinishedBanner(ticket: SupportTicketView, merged: MergeTarget?, onReply: () -> Unit) {
    val known = merged?.let { into -> SupportRepository.tickets.value.firstOrNull { it.id == into.id || (into.number != null && it.number == into.number) } }
    val targetId = merged?.id ?: known?.id
    val targetNumber = merged?.number ?: known?.number
    val fix = if (ticket.resolution == "bug_filed") fixNote(ticket) else null
    val bug = ticket.resolution == "bug_filed" && fix == null
    val noReply = ticket.resolution == "no_reply"
    val shut = merged != null
    val tone = if (bug) supportAccentText() else SocialSuccessText
    val closes = SupportRepository.parseTime(ticket.resolvedAt)?.let { dateText(Instant.ofEpochMilli(it + CLOSE_AFTER_MS).toString()) }
    val (title, body) = when {
        merged != null -> (targetNumber?.let { "Merged into #$it" } ?: "Merged into another ticket") to "This was the same problem, so the team joined the two tickets. Replies go there now."
        fix != null -> "The fix is out" to fix
        bug -> "Bug filed" to "You'll get a message here when the fix is out. Reply if something else is wrong."
        noReply -> "Solved: no reply" to "Reply if you still need help, and the ticket opens again." + (closes?.let { " Closes on $it." } ?: "")
        else -> "Marked as solved." to "Reply here if it isn't."
    }
    val icon = when {
        shut -> supportIcon("git-merge")
        bug -> supportIcon("bug")
        else -> supportIcon("check")
    }
    val base = if (bug) PolyTheme.accent else SocialSuccessColor
    val shape = PolyTheme.shape(10.dp)
    val rate = ticket.status == "resolved" && !noReply && merged == null
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SocialCardBackground)
            .background(if (shut) Color.Transparent else base.copy(alpha = 0.08f))
            .border(SocialBorderWidth, if (shut) SocialBorderColor else base.copy(alpha = 0.3f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        val narrow = maxWidth < NARROW_BANNER
        val head: @Composable RowScope.() -> Unit = {
            Box(Modifier.size(32.dp).clip(PolyTheme.shape(7.dp)).background(if (shut) SupportSunken else base.copy(alpha = if (bug) 0.22f else 0.2f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, Modifier.size(16.dp), tint = if (shut) SupportFaint else tone)
            }
            Column(Modifier.weight(1f)) {
                Text(title, color = SocialTextPrimary, style = supportStyle(14, FontWeight.SemiBold))
                Text(body, color = SocialTextSecondary, style = supportStyle(13))
            }
        }
        val actions: @Composable RowScope.() -> Unit = {
            if (rate) RateRow(ticket)
            when {
                targetId != null -> SupportButton(targetNumber?.let { "Go to #$it" } ?: "Go to ticket", { SupportNavigation.go(SupportRoute.Ticket(targetId)) }, primary = true, small = true)
                merged == null && !(narrow && rate) -> SupportButton("Reply", onReply, Modifier.padding(start = if (rate) 6.dp else 0.dp), supportIcon("corner-up-left"), small = true)
            }
        }
        if (narrow) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp), content = head)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { Row(verticalAlignment = Alignment.CenterVertically, content = actions) }
                if (rate && targetId == null) SupportButton("Reply", onReply, icon = supportIcon("corner-up-left"), small = true)
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                head()
                actions()
            }
        }
    }
}

@Composable
private fun RateRow(ticket: SupportTicketView) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(if (ticket.rating != null) "Thanks for letting us know." else "Did this help?", Modifier.padding(end = 4.dp), color = SocialTextSecondary, style = supportStyle(12), maxLines = 1, softWrap = false)
        SupportButton(null, { SupportRepository.rate(ticket.id, true) }, label = "Helpful", icon = supportIcon("thumbs-up"), small = true, selected = ticket.rating == 1)
        SupportButton(null, { SupportRepository.rate(ticket.id, false) }, label = "Not helpful", icon = supportIcon("thumbs-down"), small = true, selected = ticket.rating == -1)
    }
}

@Composable
private fun Composer(ticket: SupportTicketView, focus: FocusRequester, prompt: String?) {
    val text = remember(ticket.id) { mutableStateOf(SupportRepository.takeDraft(ticket.id).orEmpty()) }
    var screenshots by remember(ticket.id) { mutableStateOf<List<File>>(emptyList()) }
    var picking by remember(ticket.id) { mutableStateOf(false) }
    val limits by SupportRepository.limits.collectAsState()
    val closed = ticket.status == "closed"
    if (picking) {
        val files = remember { SupportFiles.screenshots() }
        SupportCard {
            if (files.isEmpty()) Text("No screenshots yet. Press F2 in game to take one.", color = SocialTextSecondary, style = supportStyle(12))
            ScreenshotRows(files) { file ->
                Checkbox(
                    checked = file in screenshots,
                    onCheckedChange = { on -> screenshots = if (on) (screenshots + file).distinct() else screenshots - file },
                    label = "${file.name} (${fileSize(file.length())})",
                )
            }
            LinkText("Done", { picking = false })
        }
    }
    val perMessage = limits.attachmentsPerMessage
    val resetAt = dailyResetAt(ticket, limits)
    val held = if (resetAt != null) screenshots else screenshots.drop(perMessage)
    val outgoing = screenshots.filterNot { it in held }
    val tooLong = text.value.length > limits.maxMessageChars
    val online = rememberOnline()
    val ready = online && !tooLong && (text.value.isNotBlank() || outgoing.isNotEmpty())
    val send = {
        if (ready) {
            val files = outgoing.filter { it.isFile }.map(SupportFiles::screenshot)
            SupportRepository.send(ticket.id, text.value.trim(), files)
            text.value = ""
            screenshots = held
            picking = false
        }
    }
    val placeholder = when {
        closed -> "Reply to start a new ticket"
        screenshots.isNotEmpty() -> "Add a message"
        prompt != null -> prompt
        else -> {
            val team = ticket.messages.lastOrNull { it.authorKind == "agent" || it.authorKind == "staff" }
            val escalated = SupportRepository.parseTime(ticket.escalatedAt)?.let { at -> (SupportRepository.parseTime(team?.createdAt) ?: 0L) <= at } == true
            when {
                escalated -> "Reply"
                team != null -> team.authorName?.takeIf(String::isNotBlank)?.let { "Reply to $it" } ?: "Reply"
                ticket.status == "pending" -> "Describe the problem"
                else -> "Reply"
            }
        }
    }
    if (screenshots.isNotEmpty()) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            screenshots.forEach { FileChipBox(supportIcon("image-01"), it.name, fileSize(it.length()), bad = it in held) }
        }
    }
    val overflow = screenshots.drop(perMessage)
    when {
        !online -> LimitNotice(
            supportIcon("wifi-off"),
            SupportAway,
            0.12f,
            "Reconnecting to PolyPlus. New replies show up once you're back.",
        )
        resetAt != null -> LimitNotice(
            supportIcon("clock"),
            SupportAway,
            0.12f,
            "You've sent ${sizeLimit(limits.dailyTicketBytes)} of files on this ticket today. You can send more ${laterText(resetAt)}. Messages still work.",
        )
        overflow.isNotEmpty() -> LimitNotice(
            supportIcon("alert-circle"),
            SupportDnd,
            0.10f,
            "You can attach $perMessage files per message. Send these, then add ${joinNames(overflow.map { it.name })} to your next message.",
        )
    }
    val field = remember(ticket.id) {
        movableContentOf { modifier: Modifier, hint: String, tall: Boolean -> ComposerField(text, hint, tall, focus, modifier) }
    }
    val shape = PolyTheme.shape(10.dp)
    val edge = if (tooLong) supportMix(SocialBorderColor, SupportDnd, 0.55f) else SocialBorderColor
    val frame = Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, edge, shape)
    if (tooLong) {
        Column(frame.padding(start = 12.dp, end = 5.dp, top = 10.dp, bottom = 5.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            field(Modifier.fillMaxWidth().padding(end = 7.dp), placeholder, true)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AttachButton(screenshots.isNotEmpty()) { picking = !picking }
                Box(Modifier.weight(1f))
                Text(
                    "%,d / %,d characters".format(Locale.ENGLISH, text.value.length, limits.maxMessageChars),
                    color = lerp(SocialTextPrimary, SupportDnd, 0.8f),
                    style = supportStyle(12, FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                )
                SendButton(off = true, onClick = send)
            }
        }
    } else {
        Row(
            frame.padding(start = 12.dp, end = 5.dp, top = 5.dp, bottom = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            AttachButton(screenshots.isNotEmpty()) { picking = !picking }
            field(Modifier.weight(1f).alpha(if (online) 1f else 0.6f), placeholder, false)
            SendButton(off = !online, onClick = send)
        }
    }
}

@Composable
private fun ComposerField(text: MutableState<String>, hint: String, tall: Boolean, focus: FocusRequester, modifier: Modifier) {
    Box(modifier, contentAlignment = Alignment.CenterStart) {
        if (text.value.isEmpty()) Text(hint, color = SupportFaint, style = supportStyle(15), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
        BasicTextField(
            value = text.value,
            onValueChange = { text.value = it },
            modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp).focusRequester(focus),
            textStyle = supportStyle(if (tall) 14 else 15, line = 20).copy(color = SocialTextPrimary),
            cursorBrush = SolidColor(SocialTextPrimary),
        )
    }
}

@Composable
private fun AttachButton(active: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(20.dp).control("Add screenshots", onClick, checked = active, shape = PolyTheme.shape(4.dp))) {
        Icon(supportIcon("paperclip"), "Add screenshots", Modifier.size(20.dp), tint = if (active) PolyTheme.accent else SupportFaint)
    }
}

@Composable
private fun SendButton(off: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(36.dp).clip(PolyTheme.shape(7.dp)).background(if (off) SupportDeep else PolyTheme.accent).control("Send", onClick, enabled = !off, shape = PolyTheme.shape(7.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(supportIcon("chevron-right"), "Send", Modifier.size(16.dp), tint = if (off) SupportFaint else PolyTheme.current.accentTextColor)
    }
}

private fun dailyResetAt(ticket: SupportTicketView, limits: SupportLimits): String? {
    if (limits.dailyTicketBytes <= 0) return null
    val since = System.currentTimeMillis() - DAY_MS
    val sent = ticket.messages
        .filter { it.fromContact }
        .mapNotNull { message ->
            val at = SupportRepository.parseTime(message.createdAt)?.takeIf { it > since } ?: return@mapNotNull null
            val bytes = message.attachments.filter { it.sizeBytes <= limits.maxFileBytes }.sumOf { it.sizeBytes }
            if (bytes > 0) at to bytes else null
        }
    if (sent.sumOf { it.second } < limits.dailyTicketBytes) return null
    return Instant.ofEpochMilli(sent.minOf { it.first } + DAY_MS).toString()
}

private fun sizeLimit(bytes: Long): String = if (bytes % MB == 0L) "${bytes / MB} MB" else fileSize(bytes)

private fun joinNames(names: List<String>): String = when (names.size) {
    1 -> names[0]
    else -> names.dropLast(1).joinToString(", ") + " and " + names.last()
}

private fun answeredBy(ticket: SupportTicketView): String? {
    val names = ticket.messages
        .filter { it.authorKind == "agent" || it.authorKind == "staff" }
        .mapNotNull { it.authorName?.takeIf(String::isNotBlank) }
        .distinct()
    return when (names.size) {
        0 -> null
        1 -> names[0]
        else -> names.dropLast(1).joinToString(", ") + ", then " + names.last()
    }
}

@Composable
internal fun TicketDetails(id: String) {
    val view by remember(id) { SupportRepository.ticketFlow(id) }.collectAsState()
    val ticket = view ?: return
    AsideTitle("Ticket #${ticket.number}")
    Column {
        KeyValueRow("Status") { StatusPill(ticket.status, ticket.resolution) }
        KeyValueText("Category", categoryLabel(ticket.category))
        KeyValueText("Opened", openedText(ticket.createdAt))
        answeredBy(ticket)?.let { KeyValueText("Answered by", it) }
        KeyValueText("Discord", ticket.slot?.let { "Polyfrost Support $it" } ?: "Waiting for a bot")
        if (ticket.resolution == "bug_filed") KeyValueText("Bug report", "Filed")
    }
    val files = ticket.messages.flatMap { it.attachments }.distinctBy { it.fileName }
    if (files.isNotEmpty()) {
        SupportSectionLabel("Files", Modifier.padding(top = 8.dp))
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            files.forEach { file ->
                val redacted = isText(file) && !file.gone
                InfoCard(
                    fileIcon(file),
                    file.fileName,
                    when {
                        file.gone -> "No longer available"
                        redacted -> "Private details removed"
                        else -> fileSize(file.sizeBytes)
                    },
                    detailIcon = if (redacted) supportIcon("shield-tick") else null,
                    detailTint = SocialSuccessText,
                )
            }
        }
    }
    SupportNote(
        ticket.slot?.let { "Replies show here. If you write to Polyfrost Support $it on Discord about this ticket, replies go there too." } ?: "Replies show here.",
        supportIcon("discord"),
    )
}

@Composable
private fun LinkCard(icon: String, title: String, detail: String, url: String?, trailing: @Composable () -> Unit) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(SocialCardBackground)
            .border(SocialBorderWidth, SocialBorderColor, shape)
            .then(if (url != null) Modifier.control(title, { ClientPlatform.openUri(url) }, A11yRole.Link, shape = shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconTile(supportIcon(icon))
        Column(Modifier.weight(1f)) {
            Text(title, color = SocialTextPrimary, style = supportStyle(14, FontWeight.Medium, 19), maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
            Text(detail, color = SupportFaint, style = supportStyle(12, line = 16), maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
        }
        trailing()
    }
}

@Composable
private fun ArticleCard(article: SupportArticleRef) {
    val detail = listOfNotNull("Help article", article.category?.takeIf(String::isNotBlank)).joinToString(" · ")
    val url = article.url?.takeIf(String::isNotBlank)
    LinkCard("book-open-01", article.title, detail, url) {
        if (url != null) Icon(supportIcon("link-external-01"), null, Modifier.size(16.dp), tint = SupportFaint)
    }
}

@Composable
private fun IssueCard(issue: SupportIssue) {
    val detail = listOfNotNull(issue.repo.takeIf(String::isNotBlank), issue.number?.let { "#$it" }).joinToString(" ")
    LinkCard("github", issue.title.ifBlank { "GitHub issue" }, detail, issue.url?.takeIf(String::isNotBlank)) {
        val version = (issue.fixVersion ?: issue.fixedInVersion)?.takeIf(String::isNotBlank)
        val label = when (issue.progress) {
            "filed" -> "Bug filed"
            "in_progress" -> "Fix in progress"
            "fix_coming" -> version?.let { "Fixed, coming in $it" } ?: "Fixed"
            "fixed" -> version?.let { "Fixed in $it" } ?: "Fixed"
            "not_planned" -> "Won't be fixed"
            else -> issueStateLabel(issue.state)
        }
        val (fill, text) = when (issue.progress) {
            "filed" -> PolyTheme.accent.copy(alpha = 0.18f) to lerp(PolyTheme.accent, SocialTextPrimary, 0.4f)
            "in_progress" -> SupportAway.copy(alpha = 0.16f) to SupportAway
            "fix_coming", "fixed" -> SocialSuccessColor.copy(alpha = 0.18f) to SocialSuccessText
            "not_planned" -> SupportSunken to SupportFaint
            else -> if (issue.state == "open") SocialSuccessColor.copy(alpha = 0.18f) to SocialSuccessText else SocialTextSecondary.copy(alpha = 0.12f) to SocialTextSecondary
        }
        Box(
            Modifier.height(20.dp).clip(PolyTheme.shape(10.dp)).background(fill).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, color = text, style = supportStyle(11, FontWeight.SemiBold), maxLines = 1, softWrap = false, legacyFormatting = false)
        }
    }
}

private fun issueStateLabel(state: String): String = when (state) {
    "closed_completed" -> "Fixed"
    "closed_not_planned" -> "Not planned"
    "duplicate" -> "Duplicate"
    else -> "Open"
}
