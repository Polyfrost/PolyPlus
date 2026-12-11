@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuEntry
import org.polyfrost.design.ui.components.MenuSeparator
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.gamesocial.InviteRow
import org.polyfrost.polyplus.client.gui.platformLabel
import org.polyfrost.polyplus.client.gui.selfStatusLabel
import org.polyfrost.polyplus.client.gui.support.unreadSummary
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.PlayerStatusRepository
import org.polyfrost.polyplus.client.social.SupportNavigation
import org.polyfrost.polyplus.client.social.SupportRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform

private val RowHeight = 44.dp
private const val MENU_HOVER_ALPHA = 0.1f
private val MenuWidth = 280.dp
private val BellMenuWidth = 320.dp
private val BellMenuHeight = 360.dp
private val STATUSES = listOf(PlayerStatus.Online, PlayerStatus.Away, PlayerStatus.Busy, PlayerStatus.Offline)

internal class ShellParty(
    val detail: String,
    val on: Boolean,
    val open: () -> Unit,
    val picker: Boolean,
)

@Composable
internal fun ShellSidebar(
    state: SocialPageState,
    snapshot: SocialSnapshot,
    reconnecting: Boolean,
    party: ShellParty,
    invites: List<InboxItem>,
    onSwitchAccount: (() -> Unit)?,
    modifier: Modifier,
    dimStale: Boolean = true,
    onSection: (SocialSection) -> Unit = state::showSection,
) {
    val palette = shellPalette()
    val stale = reconnecting && dimStale
    val activeId = SocialChatLink.active?.id
    val section = state.section.takeIf { activeId == null && !party.on }
    var query by remember { mutableStateOf("") }
    Column(modifier.background(palette.side)) {
        Box(Modifier.fillMaxWidth().height(51.dp).padding(horizontal = 10.dp, vertical = 11.dp)) {
            SearchBox(query, { query = it }, "Search friends and chats", Modifier.fillMaxWidth().fillMaxHeight())
        }
        HLine()
        val link = LocalShellLink.current
        if (!(section == SocialSection.Friends && link == ShellLink.Reconnecting)) ConnectionBanner(link)
        Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            val online = snapshot.friends.count { it.online }
            val requests = snapshot.requests.count { it.incoming }
            val friendsLine = buildList {
                add(if (reconnecting) "Last known: $online online" else "$online online")
                if (requests > 0 && !reconnecting) add("$requests ${if (requests == 1) "request" else "requests"}")
            }.joinToString(" · ")
            PinnedRow("users-01", "Friends", friendsLine, section == SocialSection.Friends, requests, stale) { onSection(SocialSection.Friends) }
            PartyPinned(party)
            PinnedRow("compass", "Discover", "Find people to play with", section == SocialSection.Discover, 0) { onSection(SocialSection.Discover) }
            val supportUnread by SupportRepository.unread.collectAsState()
            PinnedRow("help-circle", "Get help", unreadSummary(supportUnread), false, supportUnread.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) { SupportNavigation.open() }
        }
        SectionLabel("Chats", Modifier.padding(start = 18.dp, end = 10.dp, top = 18.dp, bottom = 6.dp)) {
            ToolButton("plus", "New group", { state.dialog = SocialDialog.NewGroup }, size = 20.dp, iconSize = 14.dp, tint = palette.text.copy(alpha = 0.8f))
        }
        val threads = snapshot.threads.filter { !it.party && (query.isBlank() || it.title.contains(query.trim(), ignoreCase = true)) }
        val scroll = rememberScrollState()
        val paging = if (query.isBlank()) listPaging(state.source, snapshot, true, SocialList.Threads) else null
        ScrollContainer(scroll, Modifier.fillMaxWidth().weight(1f), scrollbar = false) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                threads.forEach { thread ->
                    ChatRow(thread, thread.id == activeId, stale, { threadMenuItems(state, snapshot, thread) }) { state.source.open(thread) }
                }
                if (query.isNotBlank()) {
                    snapshot.friends.filter { friend -> friend.name.contains(query.trim(), ignoreCase = true) && threads.none { !it.group && it.people.any { p -> p.id == friend.id } } }
                        .forEach { friend -> FriendSearchRow(friend) { state.source.message(friend) } }
                }
                if (paging?.loading == true) PageLoadingRow()
            }
        }
        if (paging != null) PageOnScroll(scroll, paging)
        AccountPanel(snapshot, stale, invites, onSwitchAccount)
    }
}

private val FramedSearchHeight = 34.dp

@Composable
internal fun SearchBox(value: String, onChange: (String) -> Unit, placeholder: String, modifier: Modifier, framed: Boolean = false) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(if (framed) 8.dp else 7.dp)
    Row(
        modifier
            .then(if (framed) Modifier.height(FramedSearchHeight) else Modifier)
            .clip(shape)
            .then(if (framed) Modifier.border(1.dp, palette.line, shape) else Modifier.background(palette.account))
            .padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon("search", palette.faint, if (framed) 16.dp else 14.dp)
        TextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.weight(1f),
            placeholder = placeholder,
            maxLength = SEARCH_MAX_LENGTH,
            framed = false,
            fontSize = if (framed) 14.sp else 13.sp,
        )
    }
}

@Composable
private fun PinnedRow(icon: String, title: String, detail: String, selected: Boolean, badge: Int, stale: Boolean = false, onClick: () -> Unit) {
    val palette = shellPalette()
    val source = rememberHoverSource()
    Row(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .shellRow(title, selected, PolyTheme.shape(8.dp), source, onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Hub(icon, selected)
        Column(Modifier.weight(1f).alpha(if (stale) STALE_ALPHA else 1f)) {
            ShellLine(title, 15.sp, color = if (selected) palette.text else palette.sub, weight = FontWeight.Medium, line = 19.sp)
            ShellLine(detail, 12.sp, color = palette.faint, line = 15.sp)
        }
        CountBadge(badge)
    }
}

@Composable
private fun PartyPinned(party: ShellParty) {
    var picking by remember { mutableStateOf(false) }
    Box {
        PinnedRow("user-plus-01", "Party", party.detail, party.on, 0) { if (party.picker) picking = !picking else party.open() }
        if (picking) {
            EscapeCloses { picking = false }
            Popup(
                popupPositionProvider = rememberAnchoredPosition(Placement.End, 8.dp),
                onDismissRequest = { picking = false },
                properties = PopupProperties(focusable = true),
            ) { InvitePicker(null) }
        }
    }
}

@Composable
internal fun partyLine(): String {
    val current by PartyRepository.party.collectAsState()
    val voice by PartyVoice.ui.collectAsState()
    val party = current ?: return "Not in a party"
    val base = "${party.members.size} of ${PartyRepository.MAX_MEMBERS}"
    return if (voice.inVoice) "$base · in voice" else base
}

@Composable
private fun ChatRow(thread: SocialThread, selected: Boolean, reconnecting: Boolean, menu: () -> List<MenuAction>, onClick: () -> Unit) {
    val palette = shellPalette()
    val source = rememberHoverSource()
    val person = thread.people.firstOrNull().takeIf { !thread.group }
    val line = when {
        thread.unread -> thread.brief
        person != null && person.online && person.activity != null -> person.activity
        else -> thread.brief
    }?.takeIf { it.isNotBlank() } ?: person?.status ?: "No messages yet"
    Row(
        Modifier
            .fillMaxWidth()
            .height(RowHeight)
            .socialContextMenu(menu)
            .shellRow(if (thread.unread) "${thread.title}, unread" else thread.title, selected, PolyTheme.shape(8.dp), source, onClick)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        val ring = if (selected) palette.selected.over(palette.side) else palette.side
        when {
            person != null -> PersonFace(if (reconnecting) person.copy(online = false) else person, 32.dp, ring.over(Color.Black), Modifier.alpha(if (reconnecting) STALE_ALPHA else 1f))
            else -> GroupFace(thread.people.map { it.id }.ifEmpty { listOf(ChatIdentity.selfId()) }, 32.dp, ring.over(Color.Black))
        }
        Column(Modifier.weight(1f).alpha(if (reconnecting) STALE_ALPHA else 1f)) {
            val ink = if (selected || thread.unread) palette.text else palette.sub
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShellLine(thread.title, 15.sp, Modifier.weight(1f, fill = false), color = ink, weight = if (thread.unread) FontWeight.SemiBold else FontWeight.Medium, line = 19.sp)
                if (thread.muted) ShellIcon("bell-off", palette.faint, 14.dp)
            }
            ShellLine(line, 12.sp, color = palette.faint, line = 15.sp)
        }
        when {
            thread.unreadCount > 0 -> CountBadge(thread.unreadCount, muted = thread.muted)
            thread.unread -> Box(Modifier.size(10.dp).clip(PolyTheme.current.circleShape).background(if (thread.muted) palette.faint else ShellBusy))
        }
    }
}

private const val STALE_ALPHA = 0.6f

@Composable
private fun ConnectionBanner(link: ShellLink) {
    val palette = shellPalette()
    val place = Modifier.padding(start = 10.dp, end = 10.dp, top = 10.dp)
    when (link) {
        ShellLink.Reconnecting -> NoteBanner("loading-02", "Reconnecting to Polyfrost", NoteTone.Warn, place)
        ShellLink.Offline -> NoteBanner("wifi-off", "You're offline", NoteTone.Danger, place) {
            ShellLine("Retry", 13.sp, Modifier.control("Retry", { PolyConnection.reconnect() }), color = palette.text, weight = FontWeight.SemiBold, line = 17.sp)
        }
        ShellLink.Reconnected -> NoteBanner("check", "Reconnected", NoteTone.Good, place)
        else -> Unit
    }
}

@Composable
private fun FriendSearchRow(friend: SocialPerson, onClick: () -> Unit) {
    val palette = shellPalette()
    val source = rememberHoverSource()
    Row(
        Modifier.fillMaxWidth().height(RowHeight).shellRow(friend.name, false, PolyTheme.shape(8.dp), source, onClick).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PersonFace(friend, 32.dp, palette.side.over(Color.Black))
        Column(Modifier.weight(1f)) {
            ShellLine(friend.name, 15.sp, color = palette.sub, weight = FontWeight.Medium, line = 19.sp)
            ShellLine(friend.status, 12.sp, color = palette.faint, line = 15.sp)
        }
    }
}

internal fun statusColor(status: PlayerStatus): Color = when (status) {
    PlayerStatus.Offline -> ShellOffline
    PlayerStatus.Busy -> ShellBusy
    PlayerStatus.Away -> ShellAway
    else -> ShellOnline
}

@Composable
private fun AccountPanel(snapshot: SocialSnapshot, reconnecting: Boolean, invites: List<InboxItem>, onSwitchAccount: (() -> Unit)?) {
    val palette = shellPalette()
    val status by PlayerStatusRepository.status.collectAsState()
    var open by remember { mutableStateOf(false) }
    val selfId = ChatIdentity.selfId()
    val name = snapshot.delegations.firstOrNull { it.id == snapshot.actAs }?.name ?: ClientPlatform.localPlayerName()
    Row(
        Modifier.fillMaxWidth().height(58.dp).background(palette.account).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(Modifier.weight(1f)) {
            val shape = PolyTheme.shape(8.dp)
            val source = rememberHoverSource()
            Row(
                Modifier
                    .fillMaxWidth()
                    .hoverFill(source, open, shape)
                    .control("Your account, ${selfStatusLabel(status)}", { open = !open }, A11yRole.Button, shape = shape, indication = false, interactionSource = source)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ShellHead(seedOf(selfId), 32.dp, status = statusColor(status), ring = palette.account.over(Color.Black))
                Column(Modifier.weight(1f)) {
                    ShellLine(name, 14.sp, color = palette.text, weight = FontWeight.SemiBold, line = 17.sp)
                    Row {
                        val link = LocalShellLink.current
                        ShellLine(if (link == ShellLink.Offline || link == ShellLink.SignInLimited) "Offline" else if (reconnecting) "Reconnecting" else selfStatusLabel(status), 12.sp, color = palette.sub, line = 15.sp)
                        ShellLine(" · ${platformLabel()}", 12.sp, color = palette.faint, line = 15.sp)
                    }
                }
                ShellIcon("up", palette.faint, 14.dp)
            }
            if (open) {
                EscapeCloses { open = false }
                Popup(
                    popupPositionProvider = rememberAnchoredPosition(Placement.AboveStart, 12.dp),
                    onDismissRequest = { open = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    AccountMenu(name, selfId, status, { open = false }, onSwitchAccount)
                }
            }
        }
        BellButton(invites)
    }
}

@Composable
private fun AccountMenu(name: String, selfId: String, status: PlayerStatus, close: () -> Unit, onSwitchAccount: (() -> Unit)?) {
    val palette = shellPalette()
    MenuCard(Modifier.width(MenuWidth)) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShellHead(seedOf(selfId), 48.dp, status = statusColor(status), ring = palette.popup)
            Column(Modifier.weight(1f)) {
                ShellLine(name, 16.sp, color = palette.text, weight = FontWeight.Bold)
                ShellLine("Microsoft account · Java Edition", 12.sp, color = palette.sub, line = 16.sp)
                ShellLine("${platformLabel()} · PolyPlus ${PolyPlusConstants.VERSION}", 12.sp, color = palette.sub, line = 16.sp)
            }
        }
        HLine(Modifier.padding(bottom = 6.dp))
        STATUSES.forEach { option ->
            MenuRow(
                selfStatusLabel(option),
                selected = option == status,
                leading = { Box(Modifier.padding(horizontal = 2.dp).size(10.dp).clip(PolyTheme.current.circleShape).background(statusColor(option))) },
                trailingText = "No pop-ups".takeIf { option == PlayerStatus.Busy },
                trailingIcon = "check".takeIf { option == status },
            ) {
                PlayerStatusRepository.set(option)
                close()
            }
        }
        CustomStatusField(close)
        MenuSep()
        MenuRow("Edit profile", icon = "user-01") {
            close()
            SocialPageState.open(SocialDialog.EditProfile)
        }
        if (onSwitchAccount != null) {
            MenuRow("Switch account", icon = "refresh-cw-01", trailingIcon = "chevron-right") {
                close()
                onSwitchAccount()
            }
        }
        MenuRow("Social settings", icon = "settings-02") {
            close()
            SocialPageState.open(SocialDialog.Settings)
        }
    }
}

@Composable
private fun CustomStatusField(close: () -> Unit) {
    val palette = shellPalette()
    val saved by PlayerStatusRepository.customStatus.collectAsState()
    var text by remember(saved) { mutableStateOf(saved.orEmpty()) }
    val shape = PolyTheme.shape(7.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp).height(36.dp).clip(shape).background(palette.account).padding(start = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon("edit-02", palette.faint, 14.dp)
        TextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier.weight(1f),
            placeholder = "What are you up to?",
            maxLength = PlayerStatusRepository.CUSTOM_STATUS_MAX_LENGTH,
            framed = false,
            fontSize = 13.sp,
            onSubmit = {
                PlayerStatusRepository.setCustomStatus(text)
                close()
            },
        )
    }
}

@Composable
internal fun MenuCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(12.dp)
    Column(
        modifier.clip(shape).background(palette.popup).border(1.dp, palette.line, shape).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
        content = content,
    )
}

@Composable
internal fun MenuSep() {
    HLine(Modifier.padding(vertical = 2.dp))
}

@Composable
internal fun MenuRow(
    label: String,
    icon: String? = null,
    selected: Boolean = false,
    danger: Boolean = false,
    enabled: Boolean = true,
    trailingText: String? = null,
    trailingIcon: String? = null,
    detail: String? = null,
    leading: (@Composable () -> Unit)? = null,
    height: Dp = 32.dp,
    onClick: () -> Unit,
) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(6.dp)
    val source = rememberHoverSource()
    val hovered by source.collectIsHoveredAsState()
    val ink = when {
        selected -> palette.onAccent
        danger -> palette.danger
        !enabled -> palette.sub
        else -> palette.text
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = if (detail != null) 44.dp else height)
            .clip(shape)
            .background(
                when {
                    selected -> palette.accent
                    hovered && enabled -> palette.text.copy(alpha = MENU_HOVER_ALPHA)
                    else -> Color.Transparent
                },
            )
            .control(label, onClick, A11yRole.MenuItem, enabled = enabled, selected = selected.takeIf { it }, shape = shape, indication = false, interactionSource = source)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        leading?.invoke()
        icon?.let { ShellIcon(it, ink.copy(alpha = if (enabled) 1f else DISABLED_ALPHA), 14.dp) }
        Column(Modifier.weight(1f)) {
            ShellLine(label, 13.sp, color = ink.copy(alpha = if (enabled) 1f else DISABLED_ALPHA))
            detail?.let { ShellLine(it, 11.sp, color = if (selected) Color.White.copy(alpha = 0.7f) else palette.faint, line = 13.sp) }
        }
        trailingText?.let { ShellLine(it, 11.sp, color = if (selected) palette.onAccent else PolyTheme.current.textColorSecondary.copy(alpha = if (enabled) 1f else DISABLED_ALPHA)) }
        trailingIcon?.let { ShellIcon(it, if (selected) palette.onAccent else palette.sub, 14.dp) }
    }
}

@Composable
private fun BellButton(invites: List<InboxItem>) {
    val palette = shellPalette()
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton("bell", "Invites and requests", { open = !open }, on = open)
        if (invites.isNotEmpty()) Box(Modifier.align(Alignment.TopEnd).padding(top = 7.dp, end = 7.dp).size(7.dp).clip(PolyTheme.current.circleShape).background(palette.accent))
        if (open) {
            EscapeCloses { open = false }
            Popup(
                popupPositionProvider = rememberAnchoredPosition(Placement.AboveEnd, 12.dp),
                onDismissRequest = { open = false },
                properties = PopupProperties(focusable = true),
            ) {
                MenuCard(Modifier.width(BellMenuWidth).heightIn(max = BellMenuHeight)) {
                    if (invites.isEmpty()) {
                        EmptyBlock("bell", null, "Invites and friend requests show up here.")
                    } else {
                        val scroll = rememberScrollState()
                        ScrollContainer(scroll, Modifier.fillMaxWidth(), scrollbar = false) {
                            Column(Modifier.fillMaxWidth()) { invites.forEachIndexed { index, item -> InviteRow(item, index > 0) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ShellMenu(entries: List<MenuEntry>, close: () -> Unit, modifier: Modifier = Modifier) {
    var opened by remember(entries) { mutableStateOf<MenuAction?>(null) }
    MenuCard(modifier) {
        (opened?.children ?: entries).forEach { entry ->
            when (entry) {
                is MenuAction -> MenuRow(
                    entry.label,
                    icon = entry.icon,
                    danger = entry.danger,
                    enabled = entry.enabled,
                    trailingText = entry.shortcutHint,
                    trailingIcon = "chevron-right".takeIf { entry.children.isNotEmpty() },
                    detail = entry.detail,
                    height = 34.dp,
                ) {
                    when {
                        !entry.enabled -> Unit
                        entry.children.isNotEmpty() -> opened = entry
                        else -> {
                            close()
                            entry.onClick()
                        }
                    }
                }
                MenuSeparator -> MenuSep()
                else -> Unit
            }
        }
    }
}
