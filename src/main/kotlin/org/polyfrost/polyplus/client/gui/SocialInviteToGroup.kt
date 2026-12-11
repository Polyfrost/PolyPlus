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
import org.polyfrost.polyplus.client.social.GroupsRepository
import org.polyfrost.polyplus.client.social.PlayerNamesRepository

@Composable
internal fun DialogHint(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(text, color = SocialTextSecondary, style = PolyTheme.current.typography.label.copy(fontWeight = FontWeight.Normal))
    }
}

@Composable
internal fun InviteToGroupDialog(groupName: String, friends: List<Friend>, onAdd: (List<String>) -> Unit, onDismiss: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf(setOf<String>()) }
    val shown = friends.filter { query.isBlank() || PlayerNamesRepository.nameOr(it.player).contains(query.trim(), ignoreCase = true) }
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
        if (friends.isEmpty()) {
            DialogHint("All your friends are already in this group", Modifier.height(120.dp))
        } else {
            SectionHeader("Friends")
            val scroll = rememberScrollState()
            ScrollContainer(scroll, Modifier.fillMaxWidth().height(300.dp), scrollbar = false) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (shown.isEmpty()) DialogHint("No friends match that name", Modifier.height(80.dp))
                    shown.forEach { friend ->
                        val closed = !friend.acceptsGroupAdds
                        val checked = !closed && friend.player in picked
                        val displayName = PlayerNamesRepository.displayName(friend.player)
                        val detail = if (closed) {
                            GroupsRepository.groupAddsRefusal(displayName, GroupAddsFrom.Nobody)
                        } else {
                            friend.activity?.label?.takeIf { friend.online } ?: if (friend.online) "Online" else "Offline"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .then(
                                    if (closed) {
                                        Modifier.alpha(CLOSED_TO_ADDS_ALPHA)
                                    } else {
                                        Modifier.selectableRow(checked, { picked = if (checked) picked - friend.player else picked + friend.player }, displayName, shape = SocialFieldShape)
                                    },
                                )
                                .padding(horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            SocialAvatar(friend.player, 30.dp)
                            Column(Modifier.weight(1f)) {
                                Text(displayName, style = PolyTheme.current.typography.body)
                                Text(detail, color = SocialTextSecondary, style = PolyTheme.current.typography.caption, maxLines = 2)
                            }
                            if (!closed) Checkbox(checked, null)
                        }
                    }
                }
            }
        }
    }
}
