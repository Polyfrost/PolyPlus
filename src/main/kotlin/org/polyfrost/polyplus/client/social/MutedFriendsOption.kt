@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.social

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.config.v1.Visualizer
import org.polyfrost.oneconfig.api.config.v1.annotations.Option
import org.polyfrost.polyplus.client.gui.lobbysocial.SHELL_ICONS
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellIcon

@Option(display = MutedFriendsVisualizer::class)
@Retention(AnnotationRetention.RUNTIME)
@Target(AnnotationTarget.FIELD)
annotation class MutedFriendsOption(
    val title: String,
    val description: String = "",
    val category: String = "General",
    val subcategory: String = "General",
)

class MutedFriendsVisualizer : Visualizer {
    @Composable
    override fun visualize(prop: Property<*>) {
        val friends by FriendsRepository.friends.collectAsState()
        val muted = friends.filter { !it.notifyOnline }
        var open by remember { mutableStateOf(false) }
        val theme = PolyTheme.current
        Box {
            Row(
                Modifier.control("Muted friends: ${countLabel(muted.size)}", { open = true }, enabled = muted.isNotEmpty(), checked = open, indication = false),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(countLabel(muted.size), color = theme.textColorSecondary, style = theme.typography.body)
                ShellIcon("chevron-right", theme.textColorSecondary, 16.dp)
            }
            DropdownMenu(
                expanded = open && muted.isNotEmpty(),
                onDismiss = { open = false },
                entries = muted.map { friend ->
                    MenuAction(
                        PlayerNamesRepository.displayName(friend.player),
                        { FriendsRepository.setNotifyOnline(friend.player, true) },
                        icon = SHELL_ICONS + "bell-off.svg",
                        detail = "Unmute",
                    )
                },
                placement = Placement.BelowEnd,
            )
        }
    }

    private fun countLabel(count: Int): String = when (count) {
        0 -> "None"
        1 -> "1 friend"
        else -> "$count friends"
    }
}
