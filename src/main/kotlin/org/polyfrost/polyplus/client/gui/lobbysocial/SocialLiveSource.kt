package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import org.polyfrost.polyplus.client.gui.AddFriendDialog
import org.polyfrost.polyplus.client.gui.ConversationReadEffect
import org.polyfrost.polyplus.client.gui.CreateGroupDialog
import org.polyfrost.polyplus.client.gui.BlockDialog
import org.polyfrost.polyplus.client.gui.DeleteMessageDialog
import org.polyfrost.polyplus.client.gui.EditProfileDialog
import org.polyfrost.polyplus.client.gui.InviteToGroupDialog
import org.polyfrost.polyplus.client.gui.MessagesKeptSheet
import org.polyfrost.polyplus.client.gui.ReportDialog
import org.polyfrost.polyplus.client.gui.SocialNotices
import org.polyfrost.polyplus.client.gui.SocialSettingsDialog
import org.polyfrost.polyplus.client.gui.NoticeDialog
import org.polyfrost.polyplus.client.gui.UnblockDialog
import org.polyfrost.polyplus.client.gui.messageClock
import org.polyfrost.polyplus.client.gui.conversationTitle
import org.polyfrost.polyplus.client.network.http.responses.Friend
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.network.http.responses.SessionInvite
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.party.PartyJoin
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.HiddenConversations
import org.polyfrost.polyplus.client.social.PagedList
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.RecentPlayersRepository
import org.polyfrost.polyplus.client.social.SessionsRepository
import org.polyfrost.polyplus.client.social.SocialRefresh
import org.polyfrost.polyplus.client.social.SpecialChatRepository
import org.polyfrost.polyplus.client.social.SpecialChatResponses
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.UUID
import org.polyfrost.polyplus.client.utils.ClientPlatform

private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val INVITE_PENDING = "pending"
private const val RECENT_PICK_LIMIT = 10
private const val INVITE_ACCEPTED = "accepted"
private const val WORLD_INVITE_MESSAGE = "Invited you to their world"
private const val BLOCKED_PREVIEW = "Message from someone you blocked"

private const val DAYS_PER_WEEK = 7L

private val SINCE_FORMAT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH).withZone(ZoneId.systemDefault())
private val WEEKDAY_FORMAT = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH)
private val DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)

internal fun seedOf(id: String): UUID =
    runCatching { UUID.fromString(id) }.getOrElse { UUID.nameUUIDFromBytes(id.toByteArray(StandardCharsets.UTF_8)) }

private fun relativeTime(sentAt: String): String? = runCatching {
    val elapsed = Duration.between(Instant.parse(sentAt), Instant.now())
    when {
        elapsed.toMinutes() < 1 -> "Now"
        elapsed.toMinutes() < MINUTES_PER_HOUR -> "${elapsed.toMinutes()}m"
        elapsed.toHours() < HOURS_PER_DAY -> "${elapsed.toHours()}h"
        else -> "${elapsed.toDays()}d"
    }
}.getOrNull()

private fun clockTime(sentAt: String): String? = runCatching {
    val sent = Instant.parse(sentAt).atZone(ZoneId.systemDefault())
    val days = ChronoUnit.DAYS.between(sent.toLocalDate(), LocalDate.now(sent.zone))
    when {
        days < 1 -> messageClock(sent)
        days == 1L -> "Yesterday"
        days < DAYS_PER_WEEK -> WEEKDAY_FORMAT.format(sent)
        else -> DATE_FORMAT.format(sent)
    }
}.getOrNull()

internal fun sinceLabel(since: String): String? = runCatching { SINCE_FORMAT.format(Instant.parse(since)) }.getOrNull()

private fun buildLabel(invite: SessionInvite): String? {
    val parts = listOfNotNull(invite.minecraftVersion, invite.loader?.replaceFirstChar { it.uppercase() })
    return parts.joinToString(" ").ifEmpty { null }
}

private class LiveConversation(override val id: Int, override val title: String) : ChatConversation {
    @Composable
    override fun lines(): List<ChatLine> {
        val messages by GroupsRepository.messagesFlow(id).collectAsState()
        val names by PlayerNamesRepository.names.collectAsState()
        ConversationReadEffect(id, messages, atLatest = true)
        LaunchedEffect(messages) { PlayerNamesRepository.resolve(messages.map { it.sender }.distinct()) }
        val local = ChatIdentity.localId()
        return messages.takeLast(CHAT_LINES).map { message ->
            val fallback = if (message.sender == local) ClientPlatform.localPlayerName() else PlayerNamesRepository.nameOr(message.sender)
            ChatLine(names[message.sender] ?: fallback, message)
        }
    }

    override fun send(text: String) {
        GroupsRepository.sendMessage(id, text)
        if (SpecialChatRepository.status.value?.groupId == id) SpecialChatRepository.refreshTargets()
    }
}

@Composable
internal fun rememberPartyConversation(groupId: Int): ChatConversation {
    LaunchedEffect(groupId) { GroupsRepository.loadMessages(groupId) }
    return remember(groupId) { LiveConversation(groupId, "Party") }
}

private fun pagedOf(list: SocialList): PagedList<*, *> = when (list) {
    SocialList.Friends -> FriendsRepository.friendsPaging
    SocialList.Incoming -> FriendsRepository.incomingPaging
    SocialList.Outgoing -> FriendsRepository.outgoingPaging
    SocialList.Blocked -> FriendsRepository.blockedPaging
    SocialList.Threads -> GroupsRepository.groupsPaging
}

@Composable
private fun rememberPaging(): SocialPaging {
    val states = SocialList.entries.map { list ->
        val paged = pagedOf(list)
        Triple(list, paged.hasMore.collectAsState().value, paged.loading.collectAsState().value)
    }
    return remember(states) {
        SocialPaging(
            more = states.filter { it.second }.mapTo(HashSet()) { it.first },
            loading = states.filter { it.third }.mapTo(HashSet()) { it.first },
        )
    }
}

internal class LiveSocialSource : SocialSource {
    @Composable
    override fun snapshot(): SocialSnapshot {
        val friends by FriendsRepository.friends.collectAsState()
        val incoming by FriendsRepository.incomingRequests.collectAsState()
        val outgoing by FriendsRepository.outgoingRequests.collectAsState()
        val blocked by FriendsRepository.blocked.collectAsState()
        val blockedIds by FriendsRepository.blockedIds.collectAsState()
        val groups by GroupsRepository.groups.collectAsState()
        val invites by SessionsRepository.incomingInvites.collectAsState()
        val names by PlayerNamesRepository.names.collectAsState()
        val hosted by P2PSessionManager.currentSessionIdFlow.collectAsState()
        val worldInvited = SocialHosting.invited(hosted)
        val actAs by ChatIdentity.actAs.collectAsState()
        val delegations by ChatIdentity.delegations.collectAsState()
        val special by SpecialChatRepository.status.collectAsState()
        val responded by SpecialChatResponses.responded.collectAsState()
        val scanning by SpecialChatResponses.scanning.collectAsState()
        val partyInvites by PartyRepository.incomingInvites.collectAsState()
        val party by PartyRepository.party.collectAsState()
        val hidden by HiddenConversations.hidden.collectAsState()
        val paging = rememberPaging()
        LaunchedEffect(friends, incoming, outgoing, blocked, groups, invites) {
            PlayerNamesRepository.resolve(
                friends.map { it.player } + incoming.map { it.player } + outgoing.map { it.player } + blocked.map { it.player } +
                    groups.flatMap { it.members } + invites.map { it.sender },
            )
        }
        LaunchedEffect(groups, hidden) { HiddenConversations.reveal(groups) }
        return remember(friends, incoming, outgoing, blocked, blockedIds, groups, invites, names, hosted, worldInvited, actAs, delegations, special, responded, scanning, partyInvites, party, hidden, paging) {
            val byId = friends.associateBy { it.player }
            val inviters = invites.filter { it.status == INVITE_PENDING }.map { it.sender } + partyInvites.map { it.sender }
            val person = { id: String -> personOf(id, byId[id], party, names, inviters) }
            val (concealed, shown) = groups.partition { HiddenConversations.isHidden(it, hidden) }
            SocialSnapshot(
                friends = friends.map { person(it.player) }.sortedWith(compareByDescending<SocialPerson> { it.online }.thenBy { presenceRank(it.presence) }.thenBy { it.name.lowercase() }),
                requests = incoming.map { SocialRequest(it.id, person(it.player), incoming = true) } +
                    outgoing.map { SocialRequest(it.id, person(it.player), incoming = false) },
                blocked = blocked.map { person(it.player) },
                threads = threadsOf(shown, person, names, responded),
                worlds = invites.filter { it.status == INVITE_PENDING || it.status == INVITE_ACCEPTED }
                    .sortedBy { it.status == INVITE_ACCEPTED }
                    .map { SocialWorld(it.id, person(it.sender), null, it.status == INVITE_ACCEPTED, buildLabel(it)) },
                hosting = hosted?.let { "Your world" },
                actAs = actAs,
                delegations = delegations.map(person),
                specialTarget = special?.isSpecialChatTarget == true,
                scanningReplies = scanning,
                partyInvites = partyInvites.map { SocialPartyInvite(it, person(it.sender)) },
                hiddenThreads = threadsOf(concealed, person, names, responded),
                paging = paging,
            )
        }
    }

    private fun personOf(id: String, friend: Friend?, party: Party?, names: Map<String, String>, inviters: List<String>): SocialPerson {
        val online = party?.member(id)?.online ?: friend?.online
        return SocialPerson(
            id = id,
            name = names[id] ?: PlayerNamesRepository.nameOr(id),
            seed = seedOf(id),
            realSkin = true,
            online = online == true,
            activity = friend?.activity?.label?.takeIf { online == true },
            customStatus = friend?.customStatus?.takeIf { online == true },
            nowPlaying = friend?.activity?.takeIf { online == true },
            lastSeenAt = friend?.lastSeenAt?.takeIf { online != true },
            worldInvited = id in SocialHosting.invited(P2PSessionManager.currentSessionId),
            since = friend?.since?.let(::sinceLabel),
            presenceKnown = online != null,
            pendingInvite = inviters.any { PartyRepository.samePlayer(it, id) },
            presence = friend?.status ?: PlayerStatus.Unknown,
            bestFriend = friend?.bestFriend == true,
            popupsMuted = friend?.notifyOnline == false,
        )
    }

    private fun threadsOf(
        groups: List<GroupSummary>,
        person: (String) -> SocialPerson,
        names: Map<String, String>,
        responded: Set<Int>,
    ): List<SocialThread> {
        val self = ChatIdentity.selfId()
        return groups.sortedByDescending { it.lastMessage?.sentAt.orEmpty() }.map { group ->
            val last = group.lastMessage
            val isGroup = group.kind != GroupKind.Dm
            val fromBlocked = isGroup && last != null && last.sender != self && FriendsRepository.isBlocked(last.sender)
            val author = last?.sender?.takeIf { isGroup && it != self && !fromBlocked }?.let { names[it] ?: PlayerNamesRepository.nameOr(it) }
            val mine = last?.sender == self
            SocialThread(
                id = group.id,
                title = conversationTitle(group, self) { names[it] ?: PlayerNamesRepository.nameOr(it) },
                people = group.members.filterNot { it == self }.map(person),
                group = isGroup,
                preview = if (fromBlocked) BLOCKED_PREVIEW else last?.content?.let { content -> author?.let { "$it: $content" } ?: content },
                brief = if (fromBlocked) BLOCKED_PREVIEW else last?.content?.let { content ->
                    val text = if (content == WORLD_INVITE_MESSAGE) "Sent a world invite" else content
                    if (mine) "You: $text" else author?.let { "$it: $text" } ?: text
                },
                party = group.kind == GroupKind.Party,
                time = last?.sentAt?.let(::relativeTime),
                clock = last?.sentAt?.let(::clockTime),
                unread = group.hasUnread,
                unreadCount = group.unreadCount ?: 0,
                special = group.special,
                responded = group.id in responded,
                muted = group.muted,
            )
        }
    }

    @Composable
    override fun Dialog(dialog: SocialDialog, onDismiss: () -> Unit) {
        val friends by FriendsRepository.friends.collectAsState()
        when (dialog) {
            SocialDialog.AddFriend -> AddFriendDialog(onDismiss)
            SocialDialog.NewGroup -> CreateGroupDialog(
                friends = friends,
                onCreate = { name, members ->
                    onDismiss()
                    GroupsRepository.createGroup(name, members) { result ->
                        result.onSuccess { group -> ClientPlatform.runOnMain { openChat(group.id, name) } }
                    }
                },
                onDismiss = onDismiss,
            )
            is SocialDialog.InviteToGroup -> {
                val groups by GroupsRepository.groups.collectAsState()
                val group = groups.firstOrNull { it.id == dialog.groupId }
                LaunchedEffect(group == null) { if (group == null) onDismiss() }
                val recent by RecentPlayersRepository.players.collectAsState()
                val blockedIds by FriendsRepository.blockedIds.collectAsState()
                LaunchedEffect(Unit) { RecentPlayersRepository.refreshHead() }
                group?.let {
                    InviteToGroupDialog(
                        groupName = it.name?.takeIf { name -> name.isNotBlank() } ?: "this group",
                        friends = friends.filterNot { friend -> friend.player in it.members },
                        recent = recent.filter { entry ->
                            entry.player !in it.members &&
                                friends.none { friend -> PartyRepository.samePlayer(friend.player, entry.player) } &&
                                blockedIds.none { id -> PartyRepository.samePlayer(id, entry.player) }
                        },
                        recentLimit = RECENT_PICK_LIMIT,
                        onAdd = { players -> players.forEach { player -> GroupsRepository.addMember(it.id, player) } },
                        onDismiss = onDismiss,
                    )
                }
            }
            is SocialDialog.Report -> ReportDialog(dialog.request, onDismiss)
            SocialDialog.MessagesKept -> MessagesKeptSheet(onDismiss)
            is SocialDialog.DeleteMessage -> DeleteMessageDialog(dialog.request, onDismiss)
            is SocialDialog.Block -> BlockDialog(dialog, onDismiss)
            is SocialDialog.Unblock -> UnblockDialog(dialog, onDismiss)
            is SocialDialog.Notice -> NoticeDialog(dialog, onDismiss)
            SocialDialog.Settings -> SocialSettingsDialog(onDismiss)
            SocialDialog.EditProfile -> EditProfileDialog(onDismiss)
            SocialDialog.SwitchAccount -> SwitchAccountDialog(onDismiss)
        }
    }

    override fun refresh() {
        SocialRefresh.refreshAll()
        ChatIdentity.refreshDelegations()
    }

    override fun loadMore(list: SocialList) {
        pagedOf(list).loadMore()
    }

    override fun accept(request: SocialRequest) {
        FriendsRepository.acceptRequest(request.id)
    }

    override fun dismiss(request: SocialRequest) {
        if (request.incoming) FriendsRepository.declineRequest(request.id) else FriendsRepository.cancelRequest(request.id)
    }

    private fun openChat(id: Int, title: String) {
        HiddenConversations.show(id)
        GroupsRepository.loadMessages(id)
        SocialChatLink.open(LiveConversation(id, title))
    }

    override fun open(thread: SocialThread) = openChat(thread.id, thread.title)

    override fun message(person: SocialPerson) = openDirect(person.id)

    override fun openDirect(player: String) {
        GroupsRepository.openDirectMessage(player) { result ->
            result.onSuccess { group -> ClientPlatform.runOnMain { openChat(group.id, PlayerNamesRepository.nameOr(player)) } }
        }
    }

    private fun inviteFor(world: SocialWorld): SessionInvite? = SessionsRepository.incomingInvites.value.firstOrNull { it.id == world.id }

    override fun join(world: SocialWorld) {
        val invite = inviteFor(world) ?: return
        PartyJoin.world(world.name ?: "${world.host.name}'s world") { SessionsRepository.accept(invite) }
    }

    override fun decline(world: SocialWorld) {
        inviteFor(world)?.let(SessionsRepository::decline)
    }

    override fun inviteToWorld(person: SocialPerson) {
        SocialHosting.invite(person.id)
    }

    override fun remove(person: SocialPerson) {
        FriendsRepository.removeFriend(person.id)
    }

    override fun addFriend(person: SocialPerson) {
        FriendsRepository.sendRequest(person.id) { SocialNotices.emit("Friend request sent to ${person.name}") }
    }

    override fun hide(thread: SocialThread) {
        val group = GroupsRepository.groups.value.firstOrNull { it.id == thread.id } ?: return
        if (SocialChatLink.active?.id == thread.id) SocialChatLink.close()
        HiddenConversations.hide(group)
    }

    override fun block(person: SocialPerson) {
        FriendsRepository.block(person.id)
    }

    override fun unblock(person: SocialPerson) {
        SocialPageState.open(SocialDialog.Unblock(person.name) { FriendsRepository.unblock(person.id) })
    }

    override fun chatAs(owner: String?) = ChatIdentity.switchTo(owner)

    override fun scanReplies() = SpecialChatResponses.refresh(GroupsRepository.groups.value, ChatIdentity.selfId())
}

private fun presenceRank(status: PlayerStatus): Int = when (status) {
    PlayerStatus.Online -> 0
    PlayerStatus.Mobile -> 1
    PlayerStatus.Away -> 2
    PlayerStatus.Busy -> 3
    else -> 4
}
