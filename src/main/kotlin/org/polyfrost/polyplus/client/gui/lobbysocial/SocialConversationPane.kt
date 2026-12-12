@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.runtime.remember
import org.polyfrost.polyplus.client.gui.ComposerLock
import org.polyfrost.polyplus.client.gui.ConversationEdit
import org.polyfrost.polyplus.client.gui.KitDangerColor
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.polyplus.client.gui.MessageContext
import org.polyfrost.polyplus.client.gui.MessageComposer
import org.polyfrost.polyplus.client.gui.MessageTimeline
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.WorldInviteBanner
import org.polyfrost.polyplus.client.gui.messageClock
import org.polyfrost.polyplus.client.gui.lobbyshell.BackButton
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons
import org.polyfrost.design.ui.components.Confirm
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.http.responses.MuteDuration
import org.polyfrost.polyplus.client.network.http.responses.RelationshipStatus
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.SessionsRepository
import org.polyfrost.polyplus.client.social.SpecialChatRepository

private const val INVITE_PENDING = "pending"

@Composable
internal fun ConversationPane(
    state: SocialPageState,
    conversation: ChatConversation,
    thread: SocialThread,
    modifier: Modifier,
    subtitle: String? = null,
    offlineReason: String? = null,
    actions: @Composable RowScope.(GroupSummary) -> Unit = {},
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val groups by GroupsRepository.groups.collectAsState()
    val group = groups.firstOrNull { it.id == thread.id } ?: return
    val look = LocalSocialLook.current
    if (look.backButton || look.escapeClosesChat) EscapeCloses { if (SocialPageState.dialogOpen) SocialPageState.closeDialog() else SocialChatLink.close() }
    Column(modifier.background(shellPalette().main)) {
        ConversationHeader(state, thread, group, ownedGroupLine(thread, group) ?: subtitle, offlineReason != null, actions, trailing)
        ConversationBody(conversation, thread, group, "Message ${thread.title}")
    }
}

private fun ownedGroupLine(thread: SocialThread, group: GroupSummary): String? {
    val owner = group.owner ?: return null
    if (group.kind != GroupKind.Group) return null
    val who = if (PartyRepository.samePlayer(owner, ChatIdentity.selfId())) {
        "you own"
    } else {
        "${thread.people.firstOrNull { PartyRepository.samePlayer(it.id, owner) }?.name ?: PlayerNamesRepository.nameOr(owner)} owns"
    }
    return "${group.members.size} members · $who this group"
}

internal fun GroupSummary.ownedBySelf(): Boolean = owner?.let { PartyRepository.samePlayer(it, ChatIdentity.selfId()) } == true

@Composable
internal fun ColumnScope.ConversationBody(
    conversation: ChatConversation,
    thread: SocialThread,
    group: GroupSummary,
    placeholder: String,
) {
    val messages by GroupsRepository.messagesFlow(thread.id).collectAsState()
    val invites by SessionsRepository.incomingInvites.collectAsState()
    val inline = messages.mapNotNull { it.sessionInvite?.id }.toSet()
    val banners = invites.filter { it.sender in group.members && it.id !in inline && it.status == INVITE_PENDING }
    val cooldown = cooldownReason(thread.id)
    val selfId = ChatIdentity.selfId()
    val edit = remember(thread.id) { ConversationEdit() }
    val context = remember(group, selfId, edit) { MessageContext(group, selfId, edit) }
    val lock = directLock(group, selfId)
    if (LocalSocialLook.current.inviteBanner) banners.forEach { WorldInviteBanner(it) }
    MessageTimeline(Modifier.weight(1f), messages, selfId, thread.id, invites, thread.group, context)
    key(thread.id) {
        MessageComposer(placeholder, cooldown, context, messages, lock, conversation::send)
    }
}

@Composable
internal fun directLock(group: GroupSummary, selfId: String): ComposerLock? {
    if (group.kind != GroupKind.Dm) return null
    val friends by FriendsRepository.friends.collectAsState()
    val blocked by FriendsRepository.blocked.collectAsState()
    val changes by FriendsRepository.relationshipChanges.collectAsState()
    val peer = group.members.firstOrNull { !PartyRepository.samePlayer(it, selfId) } ?: return null
    val listedFriend = friends.any { PartyRepository.samePlayer(it.player, peer) }
    val listedBlocked = blocked.any { PartyRepository.samePlayer(it.player, peer) }
    val relationship by produceState<RelationshipStatus?>(null, peer, listedFriend, listedBlocked, changes) {
        value = if (listedFriend || listedBlocked) null else SocialApi.relationship(peer).getOrNull()?.relationship
    }
    val name = PlayerNamesRepository.displayName(peer)
    return when {
        group.peerUnavailable -> ComposerLock("You can't message $name anymore.")
        listedBlocked || relationship == RelationshipStatus.Blocked ->
            ComposerLock("You blocked $name.", "Unblock") { SocialPageState.open(SocialDialog.Unblock(name) { FriendsRepository.unblock(peer) }) }
        listedFriend || relationship == null || relationship == RelationshipStatus.Friend -> null
        else -> ComposerLock("You're not friends with $name anymore.", "Add friend", "user-plus-01") { FriendsRepository.sendRequest(peer) }
    }
}

@Composable
private fun ConversationHeader(
    state: SocialPageState,
    thread: SocialThread,
    group: GroupSummary,
    subtitle: String?,
    stale: Boolean,
    actions: @Composable RowScope.(GroupSummary) -> Unit,
    trailing: @Composable RowScope.() -> Unit,
) {
    val look = LocalSocialLook.current
    val palette = shellPalette()
    TopBar {
        if (look.backButton) BackButton(SocialChatLink::close)
        val person = thread.people.firstOrNull().takeIf { !thread.group }
        val gone = person != null && group.peerUnavailable
        val blockedList by FriendsRepository.blocked.collectAsState()
        val blockedPeer = person != null && blockedList.any { PartyRepository.samePlayer(it.player, person.id) }
        when {
            thread.group -> GroupFace(group.members.filterNot { PartyRepository.samePlayer(it, ChatIdentity.selfId()) }, 40.dp, palette.main)
            gone || blockedPeer -> ShellHead(person.seed, 40.dp, status = ShellOffline, ring = palette.main, ghost = true)
            person != null -> PersonFace(if (stale) person.copy(online = false) else person, 40.dp, palette.main)
            else -> ThreadFace(thread, 40.dp)
        }
        val status = when {
            gone -> "Profile not available"
            blockedPeer -> null
            else -> subtitle ?: person?.takeIf { it.presenceKnown }?.let { if (stale) "Last known: ${it.status}" else it.headline }
        }
        TopTitle(thread.title, status, Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            actions(group)
            ToolButton(
                if (thread.group) "users-01" else "user-01",
                if (thread.group) "Members" else "Profile",
                { if (state.selected != null) state.selected = null else state.asideOpen = !state.asideOpen },
                on = state.asideOpen,
            )
            ChatMenuButton(state, group)
            trailing()
        }
    }
}

@Composable
private fun ChatMenuButton(state: SocialPageState, group: GroupSummary) {
    var open by remember { mutableStateOf(false) }
    Box {
        ToolButton("dots-vertical", "More", { open = !open }, on = open)
        if (open) {
            EscapeCloses { open = false }
            Popup(rememberAnchoredPosition(Placement.BelowEnd, 4.dp), { open = false }, PopupProperties(focusable = true)) {
                ShellMenu(chatMenuItems(state, group), { open = false }, Modifier.width(ChatMenuWidth))
            }
        }
    }
}

private val ChatMenuWidth = 220.dp

private fun chatMenuItems(state: SocialPageState, group: GroupSummary): List<MenuAction> =
    if (group.kind == GroupKind.Group) groupMenuItems(state, group, muteMenuItem(group)) else listOf(muteMenuItem(group))

internal fun muteMenuItem(group: GroupSummary): MenuAction {
    if (group.muted) {
        val until = if (group.mutedForever) "Until you turn it back on" else group.mutedUntilInstant?.let { "Muted until ${messageClock(it)}" }
        return MenuAction("Unmute", { GroupsRepository.unmute(group.id) }, icon = SHELL_ICONS + "bell.svg", detail = until)
    }
    return MenuAction(
        "Mute",
        {},
        icon = SHELL_ICONS + "bell-off.svg",
        children = MuteDuration.entries.map { duration -> MenuAction(duration.label, { GroupsRepository.mute(group.id, duration) }) },
    )
}

internal fun groupMenuItems(
    state: SocialPageState,
    group: GroupSummary,
    mute: MenuAction? = null,
    specialTarget: Boolean = SpecialChatRepository.status.value?.isSpecialChatTarget == true,
): List<MenuAction> {
    val self = ChatIdentity.selfId()
    val convertible = group.special && specialTarget
    return listOfNotNull(
        MenuAction("Add people", { state.dialog = SocialDialog.InviteToGroup(group.id) }, icon = SOCIAL_ASSETS + "user-plus-01.svg").takeIf { group.ownedBySelf() },
        MenuAction("Invite Group to Session", { SocialHosting.inviteGroup(group, self) }, icon = SOCIAL_ASSETS + "log-in-04.svg"),
        MenuAction("Convert to Normal Chat", { GroupsRepository.claimSpecialChatGroup(group.id) }, icon = SOCIAL_ASSETS + "check.svg").takeIf { convertible },
        mute,
        MenuAction("Leave group", {
            Confirm.ask(
                "Leave ${group.name?.takeIf { it.isNotBlank() } ?: "this group"}?",
                "You will stop getting its messages until someone adds you back.",
                "Leave",
                {
                    if (SocialChatLink.active?.id == group.id) SocialChatLink.close()
                    GroupsRepository.removeMember(group.id, self)
                },
                icon = LobbyIcons.CLOSE,
            )
        }, icon = SOCIAL_ASSETS + "x-close.svg", danger = true, dangerColor = KitDangerColor).takeIf { !group.special },
    )
}

internal fun memberMenuItems(state: SocialPageState, snapshot: SocialSnapshot, group: GroupSummary, person: SocialPerson): List<MenuAction> {
    val base = personMenuItems(state, snapshot, person)
    val owner = group.owner ?: return base
    if (group.kind != GroupKind.Group || !PartyRepository.samePlayer(owner, ChatIdentity.selfId()) || PartyRepository.samePlayer(person.id, owner)) return base
    val makeOwner = MenuAction("Make owner", {
        Confirm.ask(
            "Make ${person.name} the group owner?",
            "You'll stay in the group as a member. Only the owner can rename it, add people, delete messages and link it to Discord.",
            "Make owner",
            {
                GroupsRepository.makeOwner(group.id, person.id) {
                    SocialPageState.open(SocialDialog.Notice("Couldn't make ${person.name} the owner", "${person.name} isn't in the group anymore. You're still the owner."))
                }
            },
            icon = SOCIAL_ASSETS + "users-01.svg",
        )
    }, icon = SOCIAL_ASSETS + "users-01.svg")
    return base + makeOwner
}

internal fun threadMenuItems(state: SocialPageState, snapshot: SocialSnapshot, thread: SocialThread): List<MenuAction> {
    val open = MenuAction("Open chat", { state.source.open(thread) }, icon = SOCIAL_ASSETS + "message-chat-circle.svg")
    val group = GroupsRepository.groups.value.firstOrNull { it.id == thread.id }
    val mute = listOfNotNull(group?.let(::muteMenuItem))
    if (thread.party) return listOf(open) + mute
    val hide = MenuAction("Hide conversation", { state.source.hide(thread) })
    if (thread.group) return listOf(open, hide) + (group?.let { groupMenuItems(state, it, muteMenuItem(it)) } ?: mute)
    val person = thread.people.firstOrNull() ?: return listOf(open, hide) + mute
    return listOf(open, hide) + mute + personMenuItems(state, snapshot, person)
}
