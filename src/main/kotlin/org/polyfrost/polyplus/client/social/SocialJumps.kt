package org.polyfrost.polyplus.client.social

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.polyfrost.polyplus.client.gui.PolyPlusLobbyScreen
import org.polyfrost.polyplus.client.gui.SocialOverlayScreen
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.utils.ClientPlatform

internal sealed interface SocialJump {
    class Chat(val player: String) : SocialJump

    class OnlineFriends(val arrivals: List<String>) : SocialJump

    class Profile(val player: String) : SocialJump
}

internal object SocialJumps {
    var pending by mutableStateOf<SocialJump?>(null)
        private set

    fun go(jump: SocialJump) = ClientPlatform.runOnMain {
        pending = jump
        when (val screen = ClientPlatform.currentScreen()) {
            is SocialOverlayScreen -> Unit
            is PolyPlusLobbyScreen -> if (!screen.lobby.setup) screen.showPage(LobbyPage.Social)
            else -> SocialOverlay.open(screen)
        }
    }

    fun take(): SocialJump? {
        val jump = pending
        pending = null
        return jump
    }
}
