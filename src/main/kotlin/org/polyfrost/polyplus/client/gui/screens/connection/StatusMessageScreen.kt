@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.connection

import org.polyfrost.design.ui.ExperimentalDesignUiApi

//? if > 1.8.9 {
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import net.minecraft.client.gui.screens.GenericMessageScreen
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen
import org.polyfrost.design.ui.components.ProgressBar

class StatusMessageScreen(shell: ScreenShell, val vanilla: GenericMessageScreen) : ShellScreen(shell, null) {
    private val world = TerrainCard.preparing(vanilla.title)

    override val shellTitle: String get() = PauseText.of(vanilla.title)

    override val closeOnEscape: Boolean get() = false

    override val chrome: Boolean get() = false

    override val revealLift: Boolean get() = world != null

    @Composable
    override fun Body() {
        val claim = world
        if (claim != null) TerrainBody(claim, "Preparing the world", null)
        else ConnectionCard(shell, shellTitle, content = { ProgressBar(null, Modifier.fillMaxWidth()) })
    }
}
//?}
