@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.components.selectableRow
import androidx.compose.ui.text.font.FontWeight
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.ControlSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.network.http.responses.Friend
import org.polyfrost.polyplus.client.network.http.responses.GroupAddsFrom
import org.polyfrost.polyplus.client.network.http.responses.RecentPlayer
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository

@Composable
internal fun DialogHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text, color = SocialTextSecondary, style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal))
    }
}

private const val NAME_BATCH = 100

@Composable
internal fun InviteToGroupDialog(
    groupName: String,
    friends: List<Friend>,
    recent: List<RecentPlayer>,
    recentLimit: Int,
    onAdd: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val names by PlayerNamesRepository.names.collectAsState()
    LaunchedEffect(friends, recent) { (friends.map { it.player } + recent.map { it.player }).chunked(NAME_BATCH).forEach { PlayerNamesRepository.resolve(it) } }
    fun matches(player: String) = query.isBlank() || (names[player] ?: PlayerNamesRepository.nameOr(player)).contains(query.trim(), ignoreCase = true)
    val shownFriends = friends.filter { matches(it.player) }
    val shownRecent = recent.filter { matches(it.player) }.take(recentLimit)
    fun toggle(player: String) {
        picked = if (player in picked) picked - player else picked + player
    }
    ModalDialog(
        onDismiss,
        width = 440.dp,
        title = { DialogTitle("Add people to $groupName") },
        buttons = {
            Text(
                if (picked.isEmpty()) "" else "${picked.size} picked",
                Modifier.weight(1f),
                color = SocialTextSecondary,
                style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal),
            )
            TextButton(text = "Cancel", onClick = onDismiss, size = ControlSize.Large)
            TextButton(
                text = if (picked.size == 1) "Add 1 person" else "Add ${picked.size} people",
                onClick = {
                    onAdd(picked.toList())
                    onDismiss()
                },
                style = ControlStyle.Primary,
                enabled = picked.isNotEmpty(),
                size = ControlSize.Large,
            )
        },
    ) {
        TextField(
            value = query,
            onValueChange = { query = it },
            size = ControlSize.Large,
            placeholder = "Search by name",
            leadingIcon = SOCIAL_ASSETS + "search-lg.svg",
            maxLength = 16,
            fontSize = 14.sp,
        )
        if (friends.isEmpty() && recent.isEmpty()) {
            DialogHint("All your friends are already in this group", Modifier.height(120.dp))
        } else {
            val scroll = rememberScrollState()
            ScrollContainer(scroll, Modifier.fillMaxWidth().height(320.dp), scrollbar = false) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (shownFriends.isEmpty() && shownRecent.isEmpty()) DialogHint("No one matches that name", Modifier.height(80.dp))
                    if (shownFriends.isNotEmpty()) {
                        SectionHeader("Friends")
                        shownFriends.forEach { friend ->
                            val status = friend.activity?.label?.takeIf { friend.online } ?: if (friend.online) "Online" else "Offline"
                            PickRow(friend.player, status, GroupAddsFrom.Nobody.takeUnless { friend.acceptsGroupAdds }, friend.player in picked) { toggle(friend.player) }
                        }
                    }
                    if (shownRecent.isNotEmpty()) {
                        SectionHeader("Recently played with")
                        shownRecent.forEach { entry ->
                            val refusedBy = if (entry.acceptsGroupAdds) null else entry.groupAddsFrom ?: GroupAddsFrom.Friends
                            PickRow(entry.player, entry.context.label, refusedBy, entry.player in picked) { toggle(entry.player) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PickRow(player: String, status: String, refusedBy: GroupAddsFrom?, picked: Boolean, onToggle: () -> Unit) {
    val closed = refusedBy != null
    val checked = !closed && picked
    val displayName = PlayerNamesRepository.displayName(player)
    val detail = if (refusedBy != null) GroupsRepository.groupAddsRefusal(displayName, refusedBy) else status
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .then(if (closed) Modifier.alpha(CLOSED_TO_ADDS_ALPHA) else Modifier.selectableRow(checked, onToggle, displayName, shape = SocialFieldShape))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        SocialAvatar(player, 30.dp)
        Column(Modifier.weight(1f)) {
            Text(displayName, style = PolyTheme.current.typography.body)
            Text(detail, color = SocialTextSecondary, style = PolyTheme.current.typography.caption, maxLines = 2)
        }
        if (!closed) Checkbox(checked, null)
    }
}
