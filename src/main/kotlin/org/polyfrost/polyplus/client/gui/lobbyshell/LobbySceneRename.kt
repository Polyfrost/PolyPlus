@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbyshell

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.DialogButtonLayout
import org.polyfrost.design.ui.components.TextPromptDialog
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.lobby.LobbySceneEntry
import org.polyfrost.polyplus.client.lobby.LobbySceneStore

@Composable
internal fun RenameSceneDialog(entry: LobbySceneEntry, onDismiss: () -> Unit) {
    TextPromptDialog(
        title = "Rename capture",
        initial = entry.shownLabel,
        onConfirm = {
            LobbySceneStore.rename(entry, it)
            onDismiss()
        },
        onDismiss = onDismiss,
        validate = { if (it.isBlank()) "Enter a name." else null },
        subtitle = "Pick a name for this scene.",
        placeholder = entry.shownLabel,
        maxLength = LobbySceneStore.MAX_LABEL_LENGTH,
        width = 400.dp,
        buttonLayout = DialogButtonLayout.Fill,
        confirmIcon = LobbyIcons.TICK,
        dismissIcon = SOCIAL_ASSETS + "x-close.svg",
    )
}
