@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.servers

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.mojang.blaze3d.platform.InputConstants
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.ProvidePopupSounds
import org.polyfrost.polyplus.client.gui.lobbyshell.InGameServersPage
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyShell
import org.polyfrost.polyplus.client.gui.screens.PageViewport
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen

internal class ServersShellScreen(parent: Screen?) : ShellScreen(ScreenShell.InGame, parent) {
    private val lobby = LobbyShell(this, LobbyPage.Home, inGame = true)
    private var opened = false

    override val title: String get() = "Servers"

    override fun init() {
        if (!opened) {
            opened = true
            lobby.servers.open()
        }
        super.init()
    }

    override fun removed() {
        opened = false
        lobby.servers.close()
        super.removed()
    }

    override fun tick() {
        super.tick()
        lobby.servers.tick()
    }

    override fun handleKeyPressed(key: Int, modifiers: Int): Boolean {
        if (key == InputConstants.KEY_ESCAPE && lobby.escape()) return true
        return super.handleKeyPressed(key, modifiers)
    }

    @Composable
    override fun Body() {
        Box(Modifier.fillMaxSize()) { InGameServersPage(lobby, ::back) }
    }

    @Composable
    override fun Content() {
        ProvidePopupSounds(false) { PageViewport { Body() } }
    }
}
