@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.party.PartyRepository

internal object LobbySocialLayout {
    val PanelTop = 74.dp
    val PanelBottom = 24.dp
    val SideStart = 30.dp
    val SideWidth = 280.dp
    val MainStart = 326.dp
    val PanelRadius = 16.dp
    var playShown by mutableStateOf(true)
}

@Composable
internal fun BoxScope.LobbySocialPanels(state: SocialPageState, snapshot: SocialSnapshot, reconnecting: Boolean, onSwitchAccount: (() -> Unit)?) {
    FollowSocialChanges(state, snapshot)
    val conversation = state.conversation(snapshot)
    val current by PartyRepository.party.collectAsState()
    val party = current
    val invites = inviteItems(snapshot, state.source) + partyMoveItems()
    val inbox = invites + requestItems(snapshot, state.source)
    val partyThread = snapshot.allThreads.firstOrNull { it.party }
    val shellParty = ShellParty(
        partyLine(),
        conversation?.thread?.party == true,
        { partyThread?.let(state.source::open) },
        party == null || partyThread == null,
    )
    val settings = conversation == null && state.section == SocialSection.Settings
    val showAside = !settings && (conversation == null || state.asideOpen)
    val compact = conversation == null && state.selected == null && state.section == SocialSection.Friends && state.friendFilter != FriendFilter.Blocked && !reconnecting
    SideEffect { LobbySocialLayout.playShown = compact }

    ShellSidebar(
        state,
        snapshot,
        reconnecting,
        shellParty,
        invites,
        onSwitchAccount,
        Modifier.padding(start = LobbySocialLayout.SideStart, top = LobbySocialLayout.PanelTop, bottom = LobbySocialLayout.PanelBottom).width(LobbySocialLayout.SideWidth).fillMaxHeight().panel(LobbySocialLayout.PanelRadius),
        dimStale = false,
    )
    val mainEnd = if (showAside) LobbyLayout.BarEnd else LobbyLayout.Margin
    val main = Modifier.padding(start = LobbySocialLayout.MainStart, end = mainEnd, top = LobbySocialLayout.PanelTop, bottom = LobbySocialLayout.PanelBottom).fillMaxSize().panel(LobbySocialLayout.PanelRadius)
    val aside = Modifier
        .align(Alignment.TopEnd)
        .padding(end = LobbyLayout.Margin, top = LobbySocialLayout.PanelTop, bottom = if (compact) LobbyLayout.RightColumnBottom else LobbySocialLayout.PanelBottom)
        .width(LobbyLayout.UnitWidth)
        .fillMaxHeight()
        .panel(LobbySocialLayout.PanelRadius)
    if (LocalShellLink.current == ShellLink.SignInLimited) {
        SignInLimitedPane(main)
    } else if (conversation != null) {
        ConversationPane(
            state,
            conversation.chat,
            conversation.thread,
            main,
            subtitle = groupLine(conversation.thread),
            offlineReason = "Reconnecting".takeIf { reconnecting },
            actions = { group -> LobbyHeaderAction(conversation.thread, group) },
        )
        if (showAside) ConversationAside(state, snapshot, conversation.thread, aside)
    } else {
        SectionPage(state, snapshot, reconnecting, true, main)
        if (showAside) SectionAside(state, snapshot, inbox, reconnecting, aside)
    }
}

private fun groupLine(thread: SocialThread): String? {
    if (!thread.group) return null
    return "${thread.people.size + 1} members · ${thread.people.count { it.online } + 1} online"
}

@Composable
private fun LobbyHeaderAction(thread: SocialThread, group: GroupSummary) {
    if (thread.group || group.special) return
    val person = thread.people.singleOrNull()?.takeIf { it.online } ?: return
    val invite = partyInviteItem(person.id) ?: return
    ShellButton(invite.label, invite.onClick, kind = ShellButtonKind.Primary, enabled = invite.enabled)
}
