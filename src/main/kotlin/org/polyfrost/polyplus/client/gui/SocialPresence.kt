@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuItem
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.MenuList
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.SelectOpenStyle
import org.polyfrost.design.ui.components.SelectValueAlignment
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyUserTheme
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialDialog
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialPageState
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.social.ChatIdentity
import org.polyfrost.polyplus.client.social.PlayerStatusRepository
import org.polyfrost.polyplus.client.social.SocialJump
import org.polyfrost.polyplus.client.social.SocialJumps

private val SELECTABLE_STATUSES = listOf(PlayerStatus.Online, PlayerStatus.Away, PlayerStatus.Busy, PlayerStatus.Offline)
private const val CLOSED_CHEVRON_ANGLE = 180f
private val STATUS_MENU_WIDTH = 170.dp

internal fun selfStatusLabel(status: PlayerStatus): String = when (status) {
    PlayerStatus.Offline -> "Appear offline"
    PlayerStatus.Busy -> "Busy"
    PlayerStatus.Away -> "Away"
    else -> "Online"
}

@Composable
internal fun PresenceDot(online: Boolean, size: Dp, modifier: Modifier = Modifier, ring: Color? = null) {
    val theme = PolyTheme.current
    val circle = theme.circleShape
    val dot = modifier.size(size).clip(circle).background(if (online) SocialSuccessColor else theme.mutedText)
    Box(if (ring != null) dot.border(2.dp, ring, circle) else dot)
}

@Composable
internal fun CompactStatusPicker() {
    val status by PlayerStatusRepository.status.collectAsState()
    var open by remember { mutableStateOf(false) }
    val angle by Motion.animateFloatAsState(if (open) 0f else CLOSED_CHEVRON_ANGLE)
    val muted = PolyTheme.current.mutedText
    Box {
        Row(
            Modifier.control("Status, ${selfStatusLabel(status)}", { open = !open }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(selfStatusLabel(status), color = muted, style = PolyTheme.current.typography.small, maxLines = 1, softWrap = false)
            ThemedIcon(SOCIAL_ASSETS + "chevron-up.svg", muted, 12.dp, Modifier.rotate(angle))
        }
        DropdownMenu(
            expanded = open,
            onDismiss = { open = false },
            modifier = Modifier.width(STATUS_MENU_WIDTH),
        ) {
            SELECTABLE_STATUSES.forEach { option ->
                MenuItem(
                    selfStatusLabel(option),
                    {
                        open = false
                        PlayerStatusRepository.set(option)
                    },
                    size = MenuItemSize.Compact,
                    selected = option == status,
                )
            }
            Divider(Modifier.padding(vertical = 4.dp))
            selfMenuItems().forEach { item ->
                MenuItem(
                    item.label,
                    {
                        open = false
                        item.onClick()
                    },
                    icon = item.icon,
                    size = MenuItemSize.Compact,
                )
            }
        }
    }
}

internal fun selfMenuItems(): List<MenuAction> = listOf(
    MenuAction("View my profile", { SocialJumps.go(SocialJump.Profile(ChatIdentity.localId())) }, icon = SOCIAL_ASSETS + "user-01.svg"),
    MenuAction("Edit profile", { SocialPageState.open(SocialDialog.EditProfile) }, icon = SOCIAL_ASSETS + "edit-02.svg"),
    MenuAction("Social settings", { SocialPageState.open(SocialDialog.Settings) }, icon = SOCIAL_ASSETS + "settings-02.svg"),
)

@Composable
internal fun SelfStatusPicker(modifier: Modifier = Modifier) {
    val status by PlayerStatusRepository.status.collectAsState()
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PresenceDot(status != PlayerStatus.Offline, 10.dp)
        Select(
            selected = status,
            options = SELECTABLE_STATUSES,
            onSelect = PlayerStatusRepository::set,
            modifier = Modifier.weight(1f),
            label = ::selfStatusLabel,
            size = ControlSize.Large,
            leadingLabel = "Status",
            valueAlignment = SelectValueAlignment.End,
            openStyle = SelectOpenStyle.Accent,
        )
        AnchoredPopupButton(SOCIAL_ASSETS + "settings-02.svg", "Profile and settings") { close ->
            LobbyUserTheme { MenuList(selfMenuItems(), close) }
        }
    }
}
