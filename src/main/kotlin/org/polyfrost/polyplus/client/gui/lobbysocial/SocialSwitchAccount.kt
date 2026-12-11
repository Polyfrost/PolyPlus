@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.DialogTitle
import org.polyfrost.design.ui.components.ModalDialog
import org.polyfrost.design.ui.components.Text
import org.polyfrost.polyplus.client.gui.MainMenuReplacement
import org.polyfrost.polyplus.client.gui.PolyPlusLobbyScreen
import org.polyfrost.polyplus.client.party.PartyJoin
import org.polyfrost.polyplus.client.utils.ClientPlatform

@Composable
internal fun SwitchAccountDialog(onDismiss: () -> Unit) {
    ModalDialog(
        onDismiss,
        width = 460.dp,
        title = { DialogTitle("Leave this world to switch accounts?") },
        buttons = {
            ShellButton("Cancel", onDismiss)
            ShellButton(
                "Leave and switch",
                {
                    onDismiss()
                    PartyJoin.leaveThen(::openAccounts)
                },
                kind = ShellButtonKind.Primary,
            )
        },
    ) {
        Text(
            "You'll go back to the menu to pick another account.",
            color = shellPalette().sub,
            style = shellText(14.sp, 21.sp),
        )
    }
}

private fun openAccounts() {
    val screen = MainMenuReplacement.create()
    ClientPlatform.setScreen(screen)
    (screen as? PolyPlusLobbyScreen)?.lobby?.openAccounts()
}
