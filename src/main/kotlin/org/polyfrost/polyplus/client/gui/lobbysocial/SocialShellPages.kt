@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.selfStatusLabel
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.PlayerStatusRepository

private val FriendRowHeight = 56.dp
private val FriendNameWidth = 200.dp
private val MemberRowHeight = 42.dp
private const val OFFLINE_ALPHA = 0.45f

@Composable
internal fun FriendsPage(state: SocialPageState, snapshot: SocialSnapshot, reconnecting: Boolean, search: Boolean, modifier: Modifier) {
    val palette = shellPalette()
    val incoming = snapshot.requests.count { it.incoming }
    Column(modifier.background(palette.main)) {
        TopBar(height = 68.dp) {
            Text("Friends", color = palette.text, style = shellText(24.sp, 30.sp, FontWeight.SemiBold), maxLines = 1, softWrap = false)
            if (search) SearchBox(state.query, { state.query = it }, "Search friends", Modifier.padding(start = 12.dp).width(240.dp), framed = true)
            Box(Modifier.weight(1f))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FriendFilter.entries.forEach { filter ->
                    FilterChip(filter.name, state.friendFilter == filter, if (filter == FriendFilter.Requests) incoming else 0) {
                        state.friendFilter = filter
                        state.selected = null
                    }
                }
            }
            ShellButton("Add friend", { state.dialog = SocialDialog.AddFriend }, icon = "user-plus-01")
        }
        if (LocalShellLink.current == ShellLink.Reconnecting) NoteBanner("loading-02", "Reconnecting to Polyfrost. Statuses may be out of date.", NoteTone.Warn, Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
        val body = Modifier.fillMaxWidth().weight(1f)
        when (state.friendFilter) {
            FriendFilter.All, FriendFilter.Online -> FriendRoster(state, snapshot, state.friendFilter == FriendFilter.Online, reconnecting, body)
            FriendFilter.Requests -> RequestRoster(state, snapshot, body)
            FriendFilter.Blocked -> BlockedRoster(state, snapshot, body)
        }
    }
}

@Composable
internal fun FilterChip(label: String, on: Boolean, badge: Int, onClick: () -> Unit) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier
            .height(32.dp)
            .clip(shape)
            .background(if (on) palette.accent else palette.raise)
            .then(if (on) Modifier else Modifier.border(1.dp, palette.line, shape))
            .control(label, onClick, A11yRole.Option, selected = on, shape = shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        ShellLine(label, 14.sp, color = if (on) Color.White else palette.text)
        CountBadge(badge)
    }
}

@Composable
private fun RosterScroll(modifier: Modifier, paging: ListPaging? = null, content: @Composable ColumnScope.() -> Unit) {
    val scroll = remember { ScrollState(0) }
    ScrollContainer(scroll, modifier, scrollbar = false) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            content()
            if (paging?.loading == true) PageLoadingRow()
        }
    }
    if (paging != null) PageOnScroll(scroll, paging)
}

@Composable
private fun RosterLabel(text: String, count: Int) {
    SectionLabel(text, Modifier.padding(start = 8.dp, end = 10.dp, top = 18.dp, bottom = 6.dp), count)
}

@Composable
private fun FriendRoster(state: SocialPageState, snapshot: SocialSnapshot, onlineOnly: Boolean, reconnecting: Boolean, modifier: Modifier) {
    val people = snapshot.friends.filter(state::matches)
    if (snapshot.friends.isEmpty()) {
        NoFriendsWithRecent(state, snapshot, 16.dp, modifier)
        return
    }
    val justOnline by FriendsRepository.justOnline.collectAsState()
    val arrived = { person: SocialPerson -> state.arrived(person.id) || person.id.lowercase() in justOnline }
    val online = people.filter { it.online }.sortedByDescending(arrived)
    val offline = people.filterNot { it.online }.takeUnless { onlineOnly }.orEmpty()
    val paging = state.paging(snapshot, true, SocialList.Friends)
    if (online.isEmpty() && offline.isEmpty()) {
        FillWhenEmpty(paging)
        EmptyBlock("users-01", null, if (state.query.isBlank()) "None of your friends are online right now." else "No friends match that search.", modifier)
        return
    }
    RosterScroll(modifier.alpha(if (reconnecting) STALE_ALPHA else 1f), paging) {
        if (online.isNotEmpty()) {
            RosterLabel(if (reconnecting) "Last known online" else "Online", online.size)
            online.forEach { FriendRow(state, it, arrived(it)) }
        }
        if (offline.isNotEmpty()) {
            RosterLabel("Offline", offline.size)
            offline.forEach { FriendRow(state, it, false) }
        }
    }
}

private const val STALE_ALPHA = 0.7f

@Composable
private fun FriendRow(state: SocialPageState, person: SocialPerson, arrived: Boolean) {
    val palette = shellPalette()
    val source = rememberHoverSource()
    val hovered by source.collectIsHoveredAsState()
    var menuOpen by remember { mutableStateOf(false) }
    val selected = state.selected == person.id
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(FriendRowHeight)
            .socialContextMenu { friendRowItems(state, person) }
            .shellRow("${person.name}, ${person.status}", selected || menuOpen, shape, source) { state.toggle(person) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PersonFace(person, 40.dp, palette.main)
        Row(Modifier.width(FriendNameWidth), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShellLine(person.name, 15.sp, color = palette.text, weight = FontWeight.Medium)
            if (arrived) JustNowTag()
            if (person.popupsMuted) ShellIcon("bell-off", palette.faint, 14.dp)
        }
        ShellLine(person.status, 13.sp, Modifier.weight(1f), color = palette.sub)
        if (hovered || selected || menuOpen) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                SquareButton("message-chat-circle", "Message", { state.source.message(person) })
                partyInviteItem(person.id)?.takeIf { person.online && it.enabled }?.let { invite ->
                    SquareButton("user-plus-01", invite.label, invite.onClick)
                }
                Box {
                    SquareButton("dots-vertical", "More", { menuOpen = !menuOpen }, on = menuOpen)
                    if (menuOpen) {
                        EscapeCloses { menuOpen = false }
                        Popup(rememberAnchoredPosition(Placement.BelowEnd, 4.dp), { menuOpen = false }, PopupProperties(focusable = true)) {
                            ShellMenu(friendRowItems(state, person), { menuOpen = false }, Modifier.width(MenuWidth))
                        }
                    }
                }
            }
        }
    }
}

private val MenuWidth = 240.dp

@Composable
private fun JustNowTag() {
    Box(
        Modifier.height(20.dp).clip(PolyTheme.shape(5.dp)).background(ShellOnline.copy(alpha = 0.16f)).padding(horizontal = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        ShellLine("Just now", 11.sp, color = ShellOnline, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun RequestRoster(state: SocialPageState, snapshot: SocialSnapshot, modifier: Modifier) {
    val requests = snapshot.requests.filter { state.matches(it.person) }
    val paging = state.paging(snapshot, true, SocialList.Incoming, SocialList.Outgoing)
    if (requests.isEmpty()) {
        FillWhenEmpty(paging)
        EmptyBlock("user-plus-01", null, if (state.query.isBlank()) "No friend requests right now." else "No requests match that search.", modifier)
        return
    }
    val palette = shellPalette()
    RosterScroll(modifier, paging) {
        listOf(true to "Received", false to "Sent").forEach { (incoming, title) ->
            val list = requests.filter { it.incoming == incoming }
            if (list.isEmpty()) return@forEach
            RosterLabel(title, list.size)
            list.forEach { request ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .height(FriendRowHeight)
                        .socialContextMenu { requestMenuItems(state, request) + blockMenuItem(state.source, request.person) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    PersonFace(request.person, 40.dp, palette.main, showStatus = false)
                    ShellLine(request.person.name, 15.sp, Modifier.width(FriendNameWidth), color = palette.text, weight = FontWeight.Medium)
                    ShellLine(if (incoming) "Wants to be friends" else "Request sent", 13.sp, Modifier.weight(1f), color = palette.sub)
                    if (incoming) {
                        AcceptButton("Accept") { state.source.accept(request) }
                        DismissButton("Decline") { state.source.dismiss(request) }
                    } else {
                        ShellButton("Cancel request", { state.source.dismiss(request) }, small = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun BlockedRoster(state: SocialPageState, snapshot: SocialSnapshot, modifier: Modifier) {
    val palette = shellPalette()
    val blocked = snapshot.blocked.filter(state::matches)
    RosterScroll(modifier, state.paging(snapshot, true, SocialList.Blocked)) {
        if (blocked.isEmpty()) {
            EmptyBlock("slash-circle", null, if (state.query.isBlank()) "You haven't blocked anyone." else "No blocked players match that search.", Modifier.fillMaxWidth().padding(top = 40.dp))
            return@RosterScroll
        }
        if (LocalSocialLook.current.surface == SocialSurface.Glass) {
            SmallNote("info", "Blocked players can't message you, see your profile or show up in Recently played with.", Modifier.padding(start = 8.dp, end = 8.dp, top = 14.dp, bottom = 4.dp))
        }
        RosterLabel("Blocked", blocked.size)
        blocked.forEach { person ->
            val source = rememberHoverSource()
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(FriendRowHeight)
                    .hoverFill(source, false, PolyTheme.shape(8.dp))
                    .hoverable(source)
                    .socialContextMenu { blockedMenuItems(state, person) }
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ShellHead(person.seed, 40.dp, status = ShellOffline, ring = palette.main, ghost = true)
                ShellLine(person.name, 15.sp, Modifier.weight(1f), color = palette.text, weight = FontWeight.Medium)
                ShellButton("Unblock", { state.source.unblock(person) }, small = true)
            }
        }
    }
}

@Composable
internal fun AcceptButton(label: String, onClick: () -> Unit) {
    val shape = PolyTheme.shape(7.dp)
    Box(
        Modifier.size(30.dp).clip(shape).background(shellPalette().accent).control(label, onClick, shape = shape),
        contentAlignment = Alignment.Center,
    ) { ShellIcon("tick", Color.White, 16.dp) }
}

@Composable
internal fun DismissButton(label: String, onClick: () -> Unit) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(7.dp)
    val source = rememberHoverSource()
    Box(
        Modifier.size(30.dp).hoverFill(source, false, shape).control(label, onClick, shape = shape, interactionSource = source),
        contentAlignment = Alignment.Center,
    ) { ShellIcon("close", palette.sub, 16.dp) }
}

@Composable
internal fun DiscoverPage(state: SocialPageState, snapshot: SocialSnapshot, modifier: Modifier) {
    val palette = shellPalette()
    Column(modifier.background(palette.main)) {
        TopBar {
            TopTitle("Recently played with", "People you spent 3 minutes or more with lately", Modifier.weight(1f))
            ShowFriendsSwitch()
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val scroll = remember { ScrollState(0) }
            val viewport = maxHeight
            ScrollContainer(scroll, Modifier.fillMaxSize(), scrollbar = false) {
                RecentlyPlayedSection(state, snapshot, 12.dp, header = false, emptyHeight = viewport)
            }
            RecentUndoToast(Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp))
        }
    }
}

@Composable
internal fun HelpPage(modifier: Modifier) {
    Box(modifier.background(shellPalette().main))
}

@Composable
internal fun AsideColumn(modifier: Modifier, content: @Composable ColumnScope.() -> Unit) {
    val palette = shellPalette()
    Column(
        modifier
            .background(palette.aside)
            .drawBehind { drawRect(palette.line, size = Size(1.dp.toPx(), size.height)) },
        content = content,
    )
}

@Composable
internal fun InvitesAside(items: List<InboxItem>, reconnecting: Boolean, modifier: Modifier) {
    val palette = shellPalette()
    AsideColumn(modifier) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Invites and requests", Modifier.padding(top = 4.dp, bottom = 6.dp), color = palette.text, style = shellText(18.sp, 24.sp, FontWeight.Bold), maxLines = 1, softWrap = false)
            when {
                reconnecting -> EmptyBlock("loading-02", null, "Invites show up again once you're reconnected.", Modifier.fillMaxWidth().padding(top = 40.dp))
                items.isEmpty() -> EmptyBlock("bell", null, "Party invites, world invites and friend requests show up here.", Modifier.fillMaxWidth().padding(top = 40.dp))
                else -> {
                    val scroll = remember { ScrollState(0) }
                    ScrollContainer(scroll, Modifier.fillMaxWidth().weight(1f), scrollbar = false) {
                        Column(Modifier.fillMaxWidth()) {
                            items.groupBy { it.section }.entries.forEachIndexed { index, (section, list) ->
                                SectionLabel(section, Modifier.padding(top = if (index == 0) 4.dp else 8.dp, bottom = 6.dp))
                                list.forEach { InviteLine(it) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InviteLine(item: InboxItem) {
    val palette = shellPalette()
    val acceptErrors by FriendsRepository.acceptErrors.collectAsState()
    Row(
        Modifier.fillMaxWidth().padding(vertical = 6.dp).socialContextMenu(item::menuItems),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PersonFace(item.person, 36.dp, palette.aside)
        Column(Modifier.weight(1f)) {
            ShellLine(item.title, 14.sp, color = palette.text, weight = FontWeight.Medium)
            ShellLine(item.detail, 12.sp, color = palette.sub)
        }
        item.acceptLabel?.let { AcceptButton(it, item.accept) }
        DismissButton(item.dismissLabel, item.dismiss)
    }
    item.requestId?.let(acceptErrors::get)?.let { InlineNote("alert-circle", it, modifier = Modifier.padding(bottom = 6.dp)) }
}

@Composable
internal fun MembersAside(state: SocialPageState, snapshot: SocialSnapshot, group: GroupSummary, modifier: Modifier) {
    val palette = shellPalette()
    val self = ChatIdentity.selfId()
    FriendsRepository.indexChanges.collectAsState().value
    val others = group.members.filterNot { PartyRepository.samePlayer(it, self) }.map { id ->
        val listed = snapshot.personFor(id)
        val indexed = FriendsRepository.friendState(id)?.takeUnless { snapshot.isFriend(id) }
        if (indexed == null) {
            listed
        } else {
            val online = indexed.online
            listed.copy(
                online = online,
                presenceKnown = true,
                presence = indexed.status,
                activity = indexed.activity?.label?.takeIf { online },
                customStatus = indexed.customStatus?.takeIf { online },
                nowPlaying = indexed.activity?.takeIf { online },
                lastSeenAt = indexed.lastSeenAt?.takeIf { !online },
                bestFriend = indexed.bestFriend,
                popupsMuted = !indexed.notifyOnline,
            )
        }
    }
    val online = others.filter { it.online }
    val offline = others.filterNot { it.online }
    AsideColumn(modifier) {
        val scroll = remember { ScrollState(0) }
        ScrollContainer(scroll, Modifier.fillMaxWidth().weight(1f), scrollbar = false) {
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                SectionLabel("Online", Modifier.padding(start = 18.dp, end = 10.dp, top = 22.dp, bottom = 6.dp), online.size + 1)
                Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    SelfMemberRow(group)
                    online.forEach { MemberRow(state, snapshot, group, it, false) }
                }
                if (offline.isNotEmpty()) {
                    SectionLabel("Offline", Modifier.padding(start = 18.dp, end = 10.dp, top = 18.dp, bottom = 6.dp), offline.size)
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        offline.forEach { MemberRow(state, snapshot, group, it, true) }
                    }
                }
            }
        }
        if (!group.special) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (group.ownedBySelf()) {
                    ShellButton("Add people", { state.dialog = SocialDialog.InviteToGroup(group.id) }, Modifier.fillMaxWidth(), icon = "user-plus-01", center = true)
                }
                groupMenuItems(state, group).lastOrNull()?.takeIf { it.danger }?.let { leave ->
                    ShellButton("Leave group", leave.onClick, Modifier.fillMaxWidth(), icon = "log-in-04", red = true, center = true)
                }
            }
        }
    }
}

@Composable
private fun SelfMemberRow(group: GroupSummary) {
    val palette = shellPalette()
    val self = ChatIdentity.selfId()
    val status by PlayerStatusRepository.status.collectAsState()
    Row(
        Modifier.fillMaxWidth().height(MemberRowHeight).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ShellHead(seedOf(self), 32.dp, status = statusColor(status), ring = palette.aside)
        Column(Modifier.weight(1f)) {
            MemberName(PlayerNamesRepository.displayName(self), group.ownedBySelf())
            ShellLine(selfStatusLabel(status), 12.sp, color = palette.faint, line = 15.sp)
        }
    }
}

@Composable
private fun MemberRow(state: SocialPageState, snapshot: SocialSnapshot, group: GroupSummary, person: SocialPerson, offline: Boolean) {
    val palette = shellPalette()
    val source = rememberHoverSource()
    val hovered by source.collectIsHoveredAsState()
    var menuOpen by remember { mutableStateOf(false) }
    val shape = PolyTheme.shape(8.dp)
    val owner = group.owner?.let { PartyRepository.samePlayer(it, person.id) } == true
    Row(
        Modifier
            .fillMaxWidth()
            .height(MemberRowHeight)
            .alpha(if (offline) OFFLINE_ALPHA else 1f)
            .socialContextMenu { memberMenuItems(state, snapshot, group, person) }
            .shellRow(person.name, false, shape, source) { state.showProfile(person.id) }
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        PersonFace(person, 32.dp, palette.aside)
        Column(Modifier.weight(1f)) {
            MemberName(person.name, owner)
            ShellLine(if (person.online) person.status else "Offline", 12.sp, color = palette.faint, line = 15.sp)
        }
        if (hovered || menuOpen) {
            Box {
                SquareButton("dots-vertical", "More", { menuOpen = !menuOpen }, size = 28.dp, iconSize = 14.dp, on = menuOpen)
                if (menuOpen) {
                    EscapeCloses { menuOpen = false }
                    Popup(rememberAnchoredPosition(Placement.BelowEnd, 4.dp), { menuOpen = false }, PopupProperties(focusable = true)) {
                        ShellMenu(memberMenuItems(state, snapshot, group, person), { menuOpen = false }, Modifier.width(MemberMenuWidth))
                    }
                }
            }
        }
    }
}

@Composable
private fun MemberName(name: String, owner: Boolean) {
    val palette = shellPalette()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellLine(name, 15.sp, color = palette.text, weight = FontWeight.Medium, line = 19.sp)
        if (owner) {
            Box(
                Modifier.height(18.dp).clip(PolyTheme.shape(5.dp)).background(palette.accent.copy(alpha = OWNER_BADGE_ALPHA)).padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                ShellLine("Owner", 11.sp, color = lerp(palette.accent, palette.text, OWNER_TEXT_MIX), weight = FontWeight.SemiBold)
            }
        }
    }
}

private val MemberMenuWidth = 220.dp
private const val OWNER_BADGE_ALPHA = 0.22f
private const val OWNER_TEXT_MIX = 0.45f

@Composable
internal fun SignInLimitedPane(modifier: Modifier) {
    Box(modifier.background(shellPalette().main), contentAlignment = Alignment.Center) {
        EmptyBlock("clock", "Can't sign in right now", "Minecraft is still limiting sign-ins, so PolyPlus stopped trying. Wait a few minutes, then try again.") {
            ShellButton("Try again", { PolyConnection.reconnect() }, icon = "refresh-cw-01")
        }
    }
}

@Composable
internal fun SectionPage(state: SocialPageState, snapshot: SocialSnapshot, reconnecting: Boolean, search: Boolean, modifier: Modifier, onVoice: (() -> Unit)? = null) {
    when (state.section) {
        SocialSection.Friends, SocialSection.Party -> FriendsPage(state, snapshot, reconnecting, search, modifier)
        SocialSection.Discover -> DiscoverPage(state, snapshot, modifier)
        SocialSection.Help -> HelpPage(modifier)
        SocialSection.Settings -> SettingsPage(state, modifier, onVoice)
        SocialSection.EditProfile -> EditProfilePage(state, modifier)
    }
}

@Composable
internal fun SectionAside(state: SocialPageState, snapshot: SocialSnapshot, inbox: List<InboxItem>, reconnecting: Boolean, modifier: Modifier) {
    val selected = state.selected
    when {
        selected != null -> ProfileAside(state, snapshot, snapshot.personFor(selected), modifier)
        state.section == SocialSection.Discover -> RecentInfoAside(modifier)
        state.section == SocialSection.EditProfile -> ProfilePreviewAside(modifier)
        state.section == SocialSection.Help -> AsideColumn(modifier) {}
        else -> InvitesAside(inbox, reconnecting, modifier)
    }
}

@Composable
internal fun ConversationAside(state: SocialPageState, snapshot: SocialSnapshot, thread: SocialThread, modifier: Modifier) {
    val groups by GroupsRepository.groups.collectAsState()
    val group = groups.firstOrNull { it.id == thread.id } ?: return
    val selected = state.selected
    val person = thread.people.firstOrNull()
    when {
        selected != null -> ProfileAside(state, snapshot, snapshot.personFor(selected), modifier)
        thread.group -> MembersAside(state, snapshot, group, modifier)
        person != null -> ProfileAside(state, snapshot, person, modifier, chat = true)
    }
}
