package org.polyfrost.polyplus.client.gui.screens.connection

import net.minecraft.client.gui.screens.Screen
//? if > 1.8.9 {
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import net.minecraft.client.gui.screens.GenericMessageScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import org.polyfrost.polyplus.client.gui.screens.ScreenRouter
import org.polyfrost.polyplus.client.network.p2p.P2PConnectionContext
//?} elif = 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import org.polyfrost.polyplus.client.gui.screens.ScreenRouter
import org.polyfrost.polyplus.client.network.p2p.P2PConnectionContext
import org.polyfrost.polyplus.client.utils.ClientPlatform
*///?}
import org.polyfrost.polyplus.client.gui.screens.Routed
import org.polyfrost.polyplus.client.gui.screens.ScreenShell

object ConnectionRoutes {
    fun route(screen: Screen, origin: ScreenShell?): Routed? {
        //? if > 1.8.9 {
        val shell = ScreenRouter.contextShell()
        val custom: Screen? = when (screen.javaClass) {
            ConnectScreen::class.java ->
                if (P2PConnectionContext.hasPendingJoin()) null else ConnectingScreen(shell, screen as ConnectScreen)

            DisconnectedScreen::class.java -> DisconnectedShellScreen(shell, screen as DisconnectedScreen)

            GenericMessageScreen::class.java ->
                if (replacesMessage(screen.title)) StatusMessageScreen(shell, screen as GenericMessageScreen) else null

            else -> null
        }
        return custom?.let { Routed.show(it) }
        //?} elif = 1.8.9 {
        /*val type = screen.javaClass
        if (type != ConnectScreen::class.java && type != DisconnectedScreen::class.java) return null
        val shell = ScreenRouter.contextShell()
        if (!Minecraft.getInstance().isSameThread) {
            ClientPlatform.runOnMain { ClientPlatform.setScreen(screen) }
            return Routed.Consumed
        }
        val custom: Screen? = when (type) {
            ConnectScreen::class.java ->
                if (P2PConnectionContext.hasPendingJoin()) null else ConnectingScreen(shell, screen as ConnectScreen)
            DisconnectedScreen::class.java -> DisconnectedShellScreen(shell, screen as DisconnectedScreen)
            else -> null
        }
        return custom?.let { Routed.show(it) }
        *///?}
    }

    fun isConnectionScreen(screen: Screen?): Boolean =
        //? if > 1.8.9 {
        screen is ConnectingScreen || screen is StatusMessageScreen || screen is DisconnectedShellScreen
        //?} else {
        /*screen is ConnectingScreen || screen is DisconnectedShellScreen
        *///?}

    //? if > 1.8.9 {
    private val vanillaMessages = setOf(
        "createWorld.preparing",
        "dataPack.validation.working",
        "menu.savingLevel",
        "multiplayer.applyingPack",
        "recover_world.restoring",
        "selectWorld.data_read",
        "selectWorld.resource_load",
    )

    // other mods look for their own message screen to close it, so theirs can't be replaced
    internal fun replacesMessage(title: Component): Boolean =
        title === TerrainCard.PREPARING || (title.contents as? TranslatableContents)?.key in vanillaMessages
    //?}
}
