package org.polyfrost.polyplus.client.gui

import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.TitleScreen
//? if > 1.8.9
import com.mojang.realmsclient.RealmsMainScreen
import org.polyfrost.polyplus.client.MainMenuChoice
import org.polyfrost.polyplus.client.PolyPlusMainMenuConfig
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen
import org.polyfrost.polyplus.client.features.ClientImportRuntime
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.gui.lobbyshell.onboardingPending
import org.polyfrost.polyplus.client.gui.screens.servers.ServersShellScreen
import org.polyfrost.polyplus.client.lobby.LOBBY_LOGGER
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.utils.ClientPlatform

object MainMenuReplacement {
    private var playing = false
    private var lobbyFailed = false
    private var vanillaServerList = false

    /** Set while onboarding draws a picture of a vanilla screen, so the lobby's dark join/leave background stays out of it */
    @JvmField
    var drawingVanillaPreview = false

    internal fun choice(): MainMenuChoice {
        val chosen = PolyPlusMainMenuConfig.mainMenu
        return if (chosen == MainMenuChoice.LOBBY && lobbyFailed) MainMenuChoice.VANILLA else chosen
    }

    @JvmStatic
    fun lobbyUnavailable(): Boolean = lobbyFailed

    @JvmStatic
    fun enabled(): Boolean = choice() == MainMenuChoice.LOBBY

    @JvmStatic
    fun replacesTitleScreen(): Boolean = choice() != MainMenuChoice.VANILLA

    // A launcher import opens setup once without changing the player's preferred title screen.
    @JvmStatic
    fun shouldOpenOnTitle(): Boolean = !drawingVanillaPreview &&
        (replacesTitleScreen() || ClientImportRuntime.leftHalfway() || ClientImportRuntime.hasPending())

    @JvmStatic
    fun isMenu(screen: Screen?): Boolean = screen is PolyPlusLobbyScreen || screen is PolyPlusMainMenuScreen

    @JvmStatic
    fun alreadyOpen(): Boolean = ClientPlatform.currentScreen().let { isMenu(it) || it is PolyPlusOnboardingScreen }

    @JvmStatic
    fun create(): Screen = when {
        choice() == MainMenuChoice.LOBBY -> PolyPlusLobbyScreen()
        onboardingPending() -> PolyPlusOnboardingScreen()
        else -> PolyPlusMainMenuScreen()
    }

    @JvmStatic
    fun open() = ClientPlatform.setScreen(create())

    /** The menu picked in setup. Asking for the title screen instead does nothing for the lobby while setup is open */
    fun openAfterSetup() = ClientPlatform.setScreen(if (enabled()) create() else TitleScreen())

    @JvmStatic
    fun switchToLobby() = switchTo(MainMenuChoice.LOBBY)

    @JvmStatic
    fun switchToPolyPlusMenu() = switchTo(MainMenuChoice.POLYPLUS)

    @JvmStatic
    fun switchToVanilla() = switchTo(MainMenuChoice.VANILLA)

    private fun switchTo(choice: MainMenuChoice) {
        PolyPlusMainMenuConfig.mainMenu = choice
        PolyPlusMainMenuConfig.save()
        if (choice != MainMenuChoice.LOBBY) LobbyScene.stop()
        ClientPlatform.setScreen(if (replacesTitleScreen()) create() else TitleScreen())
    }

    fun fallBackToVanilla() {
        val (reason, cause) = runCatching { LobbyScene.failure() }.getOrElse { "unknown" to it }
        LOBBY_LOGGER.error("The lobby can't run because {}, using the vanilla title screen until the next launch", reason, cause)
        lobbyFailed = true
        LobbyScene.stop()
        ClientPlatform.setScreen(
            when {
                ClientPlatform.inWorld() -> null
                onboardingPending() -> PolyPlusOnboardingScreen()
                else -> TitleScreen()
            },
        )
    }

    fun openVanillaServerList(screen: JoinMultiplayerScreen) {
        vanillaServerList = true
        try {
            ClientPlatform.setScreen(screen)
        } finally {
            vanillaServerList = false
        }
    }

    private fun keepsVanillaServerList(): Boolean =
        vanillaServerList || ClientPlatform.currentScreen() is JoinMultiplayerScreen

    @JvmStatic
    fun replaceLists(screen: Screen?): Screen? {
        val inWorld = ClientPlatform.inWorld() && !LobbyScene.terrainActive()
        if (inWorld) playing = true
        val left = playing && !inWorld
        if (left && screen is TitleScreen) playing = false
        if (!enabled()) {
            if (inWorld || screen !is PolyPlusLobbyScreen) return screen
            playing = false
            LobbyScene.stop()
            return TitleScreen()
        }
        if (left && screen is PolyPlusLobbyScreen) {
            playing = false
            screen.showPage(LobbyPage.Home)
            return screen
        }
        if (inWorld) {
            if (screen?.javaClass != JoinMultiplayerScreen::class.java || keepsVanillaServerList()) return screen
            return ServersShellScreen(ClientPlatform.currentScreen())
        }
        //? if > 1.8.9 {
        if (left && screen is RealmsMainScreen) {
            playing = false
            return lobbyPage(LobbyPage.Home)
        }
        //?}
        when (screen?.javaClass) {
            JoinMultiplayerScreen::class.java -> {
                if (!left && keepsVanillaServerList()) return screen
                if (!left) return lobbyPage(LobbyPage.Multiplayer)
                playing = false
                return lobbyPage(LobbyPage.Home)
            }
            SelectWorldScreen::class.java -> return lobbyPage(LobbyPage.Singleplayer)
        }
        return screen
    }

    private fun lobbyPage(page: LobbyPage): Screen {
        val open = ClientPlatform.currentScreen() as? PolyPlusLobbyScreen ?: return PolyPlusLobbyScreen(page)
        open.showPage(page)
        return open
    }
}
