package org.polyfrost.polyplus.client.gui.screens.settings

//? if > 1.8.9 {
import net.minecraft.client.gui.screens.Screen
//?} else {
/*import net.minecraft.client.gui.screens.Screen
*///?}
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.gui.pausescreen.OneClientPauseScreen
import org.polyfrost.polyplus.client.gui.screens.Routed
import org.polyfrost.polyplus.client.gui.screens.ScreenRouter
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.Collections
import java.util.WeakHashMap

object SettingsRoutes {
    private var passing: Screen? = null
    private val dialogs = DialogReturn<Screen>()
    private var stand: Screen? = null
    private val kept: MutableSet<Screen> = Collections.newSetFromMap(WeakHashMap())

    internal fun pass(screen: Screen) {
        passing = screen
        ClientPlatform.setScreen(screen)
    }

    internal fun dialogOpened(dialog: Screen, host: Screen?, stand: Screen?) {
        dialogs.opened(dialog, host)
        this.stand = stand
    }

    internal fun leaving(screen: Screen?) {
        //? if > 1.8.9 {
        if (screen == null || !dialogs.tracks(screen)) return
        SettingsPlatform.later {
            dialogs.closed(screen)
            SettingsPlatform.save()
            if (stand != null && ClientPlatform.currentScreen() === stand) ClientPlatform.setScreen(null)
            stand = null
        }
        //?}
    }

    fun route(screen: Screen, origin: ScreenShell?): Routed? {
        if (screen === passing) {
            passing = null
            if (SettingsPlatform.replaces(screen)) kept += screen
            return null
        }
        if (screen in kept) return null
        if (SettingsPlatform.isSodiumScreen(screen)) {
            val host = dialogs.take() ?: return null
            ClientPlatform.setScreen(host)
            return Routed.Consumed
        }
        if (!SettingsPlatform.replaces(screen)) return null
        val shell = origin ?: ScreenRouter.fallbackShell()
        if (origin == ScreenShell.InGame) {
            (ClientPlatform.currentScreen() as? OneClientPauseScreen)?.let { pause ->
                pause.openGameSettings()
                return Routed.Consumed
            }
        }
        if (origin == ScreenShell.Lobby) {
            ScreenRouter.lobby()?.lobby?.let { lobby ->
                lobby.show(LobbyPage.Settings)
                return Routed.Consumed
            }
        }
        return Routed.show(SettingsScreen(shell, SettingsPlatform.parentOf(screen)))
    }
}
