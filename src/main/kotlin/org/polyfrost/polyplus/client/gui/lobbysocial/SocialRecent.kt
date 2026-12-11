@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuEntry
import org.polyfrost.design.ui.components.MenuSeparator
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.network.http.responses.EncounterRelationship
import org.polyfrost.polyplus.client.network.http.responses.RecentPlayer
import org.polyfrost.polyplus.client.social.FriendLimits
import org.polyfrost.polyplus.client.social.FriendsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.RecentPlayersRepository
import org.polyfrost.polyplus.client.social.SocialSettingsRepository
import java.time.Duration
import java.time.Instant

private const val DAYS_PER_WEEK = 7L
private const val MINUTES_PER_HOUR = 60L
private const val HOURS_PER_DAY = 24L
private const val SKELETON_ROWS = 5
private const val SKELETON_ALPHA = 0.09f

internal fun timeAgo(lastAt: String, now: Instant = Instant.now()): String {
    val elapsed = runCatching { Duration.between(Instant.parse(lastAt), now) }.getOrNull() ?: return ""
    val minutes = elapsed.toMinutes()
    val hours = elapsed.toHours()
    val days = elapsed.toDays()
    val weeks = days / DAYS_PER_WEEK
    return when {
        minutes < 1 -> "just now"
        minutes < MINUTES_PER_HOUR -> "$minutes min ago"
        hours < HOURS_PER_DAY -> if (hours == 1L) "an hour ago" else "$hours hours ago"
        days == 1L -> "yesterday"
        days < DAYS_PER_WEEK -> "$days days ago"
        weeks == 1L -> "last week"
        else -> "$weeks weeks ago"
    }
}

internal object RecentListState {
    var showFriends by mutableStateOf(false)
}

@Composable
internal fun ShowFriendsSwitch() {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ShellLine("Show friends", 13.sp, color = shellPalette().sub)
        Switch(RecentListState.showFriends, { RecentListState.showFriends = it }, stateLabel = false)
    }
}

@Composable
internal fun RecentlyPlayedSection(state: SocialPageState, snapshot: SocialSnapshot, inset: Dp, modifier: Modifier = Modifier, header: Boolean = true, emptyHeight: Dp = Dp.Unspecified) {
    LaunchedEffect(Unit) { RecentPlayersRepository.ensureLoaded() }
    val stored by SocialSettingsRepository.settings.collectAsState()
    val recording = (stored ?: SocialSettingsRepository.current).recordEncounters
    val players by RecentPlayersRepository.players.collectAsState()
    val removing by RecentPlayersRepository.removing.collectAsState()
    val loading by RecentPlayersRepository.paging.loading.collectAsState()
    val failed by RecentPlayersRepository.paging.failed.collectAsState()
    val more by RecentPlayersRepository.paging.hasMore.collectAsState()
    val showFriends = RecentListState.showFriends
    val notBlocked = players.filterNot { snapshot.isBlocked(it.player) }
    val visible = notBlocked.filter { (showFriends || !isFriend(snapshot, it)) && it.player !in removing }
    LaunchedEffect(recording, visible.isEmpty(), more, loading, players.size) {
        if (recording && visible.isEmpty() && more && !loading) RecentPlayersRepository.paging.loadMore()
    }

    Column(modifier.fillMaxWidth()) {
        if (header) {
            Row(
                Modifier.fillMaxWidth().padding(start = inset + 4.dp, end = inset, top = 16.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ShellLine("Recently played with", 15.sp, Modifier.weight(1f), color = shellPalette().text, weight = FontWeight.SemiBold)
                ShowFriendsSwitch()
            }
        }
        val listModifier = Modifier.fillMaxWidth().padding(horizontal = inset, vertical = 10.dp)
        val emptyModifier = if (emptyHeight != Dp.Unspecified) Modifier.fillMaxWidth().height(emptyHeight) else Modifier.fillMaxWidth().padding(top = EMPTY_TOP)
        when {
            !recording -> EmptyBlock(
                "eye-off",
                "This list is off",
                "While it's off, nobody gets added and you don't show up in other people's lists.",
                emptyModifier,
            ) { ShellButton("Turn on", { SocialSettingsRepository.update { it.copy(recordEncounters = true) } }, kind = ShellButtonKind.Primary) }
            notBlocked.isEmpty() && loading -> RecentSkeleton(listModifier)
            notBlocked.isEmpty() && failed -> EmptyBlock(
                "alert-circle",
                "Couldn't load this list",
                "Check your connection, then try again.",
                emptyModifier,
            ) { ShellButton("Try again", { RecentPlayersRepository.refresh() }, icon = "refresh-cw-01") }
            notBlocked.isEmpty() -> EmptyBlock(
                "users-01",
                "No one here yet",
                "When you spend a few minutes near another PolyPlus player, or with them in a party or hosted world, they show up here.",
                emptyModifier,
            )
            visible.isEmpty() && removing.isEmpty() -> EmptyBlock(
                "check-circle",
                "You're friends with everyone here",
                "Everyone you played with lately is already on your friends list.",
                emptyModifier,
            ) { ShellButton("Show friends", { RecentListState.showFriends = true }) }
            else -> Column(listModifier) {
                visible.forEach { entry -> RecentRow(state, snapshot, entry) }
                if (more) {
                    Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center) {
                        ShellButton("Load more", { RecentPlayersRepository.paging.loadMore() }, small = true, enabled = !loading)
                    }
                }
            }
        }
        if (header) RecentUndoToast(Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp))
    }
}

private val EMPTY_TOP = 48.dp

@Composable
internal fun RecentUndoToast(modifier: Modifier = Modifier) {
    val removing by RecentPlayersRepository.removing.collectAsState()
    val player = removing.lastOrNull() ?: return
    val palette = shellPalette()
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier
            .clip(shape)
            .background(palette.popup)
            .border(1.dp, palette.line, shape)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ShellLine("Removed ${PlayerNamesRepository.displayName(player)} from this list", 13.sp, color = palette.text)
        ShellLine(
            "Undo",
            13.sp,
            Modifier.control("Undo", { RecentPlayersRepository.undo(player) }),
            color = palette.link,
            weight = FontWeight.SemiBold,
        )
    }
}

@Composable
internal fun NoFriendsWithRecent(state: SocialPageState, snapshot: SocialSnapshot, inset: Dp, modifier: Modifier) {
    LaunchedEffect(Unit) { RecentPlayersRepository.ensureLoaded() }
    val players by RecentPlayersRepository.players.collectAsState()
    val stored by SocialSettingsRepository.settings.collectAsState()
    val recording = (stored ?: SocialSettingsRepository.current).recordEncounters
    val failed by RecentPlayersRepository.paging.failed.collectAsState()
    if (recording && !failed && players.none { !snapshot.isBlocked(it.player) }) {
        NoFriendsMessage(state, modifier)
        return
    }
    ScrollFade(modifier, 0.dp) {
        NoFriendsMessage(state, Modifier.fillMaxWidth().height(NO_FRIENDS_HEIGHT))
        RecentlyPlayedSection(state, snapshot, inset)
    }
}

private val NO_FRIENDS_HEIGHT = 220.dp

private fun isFriend(snapshot: SocialSnapshot, entry: RecentPlayer): Boolean =
    snapshot.isFriend(entry.player) || entry.relationship == EncounterRelationship.Friend

@Composable
private fun RecentSkeleton(modifier: Modifier) {
    val bar = shellPalette().text.copy(alpha = SKELETON_ALPHA)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(SKELETON_ROWS) {
            Row(Modifier.fillMaxWidth().height(54.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.size(40.dp).clip(PolyTheme.shape(9.dp)).background(bar))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Box(Modifier.size(120.dp, 13.dp).clip(PolyTheme.shape(6.dp)).background(bar))
                    Box(Modifier.size(170.dp, 10.dp).clip(PolyTheme.shape(6.dp)).background(bar))
                }
                Box(Modifier.size(64.dp, 28.dp).clip(PolyTheme.shape(8.dp)).background(bar))
            }
        }
    }
}

@Composable
private fun RecentRow(state: SocialPageState, snapshot: SocialSnapshot, entry: RecentPlayer) {
    val palette = shellPalette()
    val closed by FriendsRepository.closedToRequests.collectAsState()
    val listed = snapshot.personFor(entry.player)
    val name = PlayerNamesRepository.displayName(entry.player)
    val person = if (name == listed.name) listed else listed.copy(name = name)
    val source = rememberHoverSource()
    var menuOpen by remember { mutableStateOf(false) }
    val shape = PolyTheme.shape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .height(60.dp)
            .shellRow("${person.name}, ${entry.context.label}", state.selected == entry.player || menuOpen, shape, source) { state.toggle(person) }
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ShellHead(seedOf(entry.player), 40.dp)
        Column(Modifier.weight(1f)) {
            ShellLine(person.name, 15.sp, color = palette.text, weight = FontWeight.SemiBold, line = 19.sp)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ShellLine(entry.context.label, 12.sp, color = palette.sub, line = 16.sp)
                val age = timeAgo(entry.lastAt)
                if (age.isNotEmpty()) {
                    Box(Modifier.size(4.dp).clip(PolyTheme.current.circleShape).background(palette.faint))
                    ShellLine(age, 12.sp, color = palette.sub, line = 16.sp)
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShellButton("Profile", { state.showProfile(entry.player) }, small = true)
            RecentAction(state, snapshot, entry, person, closed)
            Box {
                SquareButton("dots-vertical", "More", { menuOpen = !menuOpen }, size = 28.dp, iconSize = 14.dp, on = menuOpen)
                if (menuOpen) {
                    EscapeCloses { menuOpen = false }
                    Popup(rememberAnchoredPosition(Placement.BelowEnd, 4.dp), { menuOpen = false }, PopupProperties(focusable = true)) {
                        ShellMenu(recentMenuItems(state, person, entry.player), { menuOpen = false }, Modifier.width(RecentMenuWidth))
                    }
                }
            }
        }
    }
}

private val RecentMenuWidth = 230.dp

@Composable
private fun RecentPill(icon: String, text: String) {
    val palette = shellPalette()
    Row(
        Modifier.heightIn(min = 28.dp).clip(PolyTheme.shape(8.dp)).background(palette.account).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        ShellIcon(icon, palette.sub, 12.dp)
        ShellLine(text, 12.sp, color = palette.sub)
    }
}

@Composable
private fun RecentAction(state: SocialPageState, snapshot: SocialSnapshot, entry: RecentPlayer, person: SocialPerson, closed: Set<String>) {
    if (isFriend(snapshot, entry)) return
    val request = snapshot.requestWith(entry.player)
    when {
        request?.incoming == true ->
            ShellButton("Accept request", { state.source.accept(request) }, kind = ShellButtonKind.Primary, icon = "check", small = true)
        request != null || entry.relationship == EncounterRelationship.RequestSent -> RecentPill("check", "Request sent")
        !entry.acceptsFriendRequests || FriendsRepository.isClosedToRequests(entry.player, closed) -> RecentPill("slash-circle", FriendLimits.CLOSED_LABEL)
        else -> ShellButton("Add friend", { state.source.addFriend(person) }, kind = ShellButtonKind.Primary, icon = "user-plus-01", small = true)
    }
}

private fun recentMenuItems(state: SocialPageState, person: SocialPerson, player: String): List<MenuEntry> = listOf(
    MenuAction("Remove from this list", { RecentPlayersRepository.remove(player) }, icon = SHELL_ICONS + "trash-01.svg"),
    MenuSeparator,
    blockMenuItem(state.source, person),
    reportMenuItem(player),
)
