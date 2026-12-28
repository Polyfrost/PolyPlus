package org.polyfrost.polyplus.client.gui.pausescreen

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ServerList
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.polyplus.client.PolyPlusRecentServers
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialHosting
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.Locale

//? if = 1.8.9 {
/*import net.minecraft.client.resources.language.I18n as Lang
*///?}

internal class PausePlace(val eyebrow: String, val title: String, val detail: String)

internal class PauseState(val paused: Boolean, val label: String, val detail: String?)

internal object PauseWorld {
    private const val SEPARATOR = " · "

    private val singleplayer: Boolean get() = SocialHosting.singleplayer

    private val hosted: Boolean get() = P2PSessionManager.currentSessionId != null

    fun state(): PauseState = when {
        PausePlatform.gamePaused() || (singleplayer && !SocialHosting.lanOpen && !hosted && ClientPlatform.currentScreen() is OneClientPauseScreen) -> PauseState(true, "Game paused", null)
        singleplayer && hosted -> PauseState(false, "Not paused", "Hosting for friends")
        singleplayer && SocialHosting.lanOpen -> PauseState(false, "Not paused", "Open to LAN")
        singleplayer -> PauseState(false, "Not paused", null)
        else -> PauseState(false, "Not paused", "Multiplayer")
    }

    private fun gameMode(): String = runCatching {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        mc.gameMode?.playerMode?.shortDisplayName?.let(Platform.i18n()::getUnformattedText)
        //?} else {
        /*mc.gameMode?.gameMode?.toString()?.lowercase()?.replaceFirstChar { it.uppercase() }
        *///?}
    }.getOrNull().orEmpty()

    private fun difficulty(): String = runCatching {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        mc.level?.difficulty?.displayName?.let(Platform.i18n()::getUnformattedText)
        //?} else {
        /*mc.level?.difficulty?.getKey()?.let { Platform.i18n().getUnformattedText(Lang.get(it)) }
        *///?}
    }.getOrNull().orEmpty()

    private fun serverDetail(): String {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        val connection = mc.connection ?: return ""
        val online = connection.onlinePlayers.size
        val ping = connection.getPlayerInfo(ClientPlatform.localPlayerUuid())?.latency ?: 0
        //?} else {
        /*val connection = mc.getConnection() ?: return ""
        val online = connection.getOnlinePlayers().size
        val ping = connection.getPlayerInfo(ClientPlatform.localPlayerUuid())?.getPing() ?: 0
        *///?}
        val address = statusAddress()
        val status = PauseServerCount.result
        val people = when {
            address == null -> online
            status == null -> null
            else -> status.online ?: online
        }
        return listOfNotNull(people?.let { "%,d online".format(Locale.getDefault(), it) }, if (ping > 0) "$ping ms" else null).joinToString(SEPARATOR)
    }

    fun refreshServerCount() {
        statusAddress()?.let(PauseServerCount::request)
    }

    private fun statusAddress(): String? {
        if (singleplayer) return null
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        val server = mc.currentServer?.takeUnless { it.isLan || it.isRealm }
        //?} else {
        /*val server = mc.getCurrentServer()?.takeUnless { it.isLocal }
        *///?}
        return server?.ip?.trim()?.takeUnless { it.isEmpty() || it == P2PSessionManager.P2P_PLACEHOLDER_IP }
    }

    private const val GENERIC_SERVER = "Multiplayer server"

    private var lookupKey: String? = null
    private var lookupName: String? = null

    private fun serverName(): String {
        val mc = Minecraft.getInstance()
        //? if > 1.8.9 {
        val server = mc.currentServer ?: return GENERIC_SERVER
        if (server.isLan || server.isRealm) return server.name?.takeIf { it.isNotBlank() } ?: GENERIC_SERVER
        //?} else {
        /*val server = mc.getCurrentServer() ?: return GENERIC_SERVER
        if (server.isLocal) return server.name?.takeIf { it.isNotBlank() } ?: GENERIC_SERVER
        *///?}
        val ip = server.ip?.trim().orEmpty()
        val name = server.name?.trim().orEmpty()
        val hide = mc.options.hideServerAddress
        val saved = savedName(ip, name)
        if (saved != null && !PolyPlusRecentServers.isRawIp(saved) && !(hide && saved.equals(ip, ignoreCase = true))) return saved
        if (!PolyPlusRecentServers.isDefaultName(name) && !PolyPlusRecentServers.isRawIp(name) && !name.equals(ip, ignoreCase = true)) return name
        return GENERIC_SERVER
    }

    private fun savedName(ip: String, current: String): String? {
        if (ip.isEmpty()) return null
        val key = "$ip\n$current"
        if (key == lookupKey) return lookupName
        lookupKey = key
        lookupName = runCatching {
            val list = ServerList(Minecraft.getInstance())
            list.load()
            val matches = (0 until list.size()).map { list.get(it) }
                .filter { it.ip.trim().equals(ip, ignoreCase = true) && !PolyPlusRecentServers.isDefaultName(it.name) }
            (matches.firstOrNull { it.name.trim() == current } ?: matches.firstOrNull())?.name?.trim()
        }.getOrNull()
        return lookupName
    }

    fun place(): PausePlace {
        if (!singleplayer) return PausePlace("MULTIPLAYER", PauseText.plain(serverName()).ifBlank { GENERIC_SERVER }, serverDetail())
        val name = SocialHosting.worldName?.let(PauseText::plain)?.takeIf { it.isNotBlank() } ?: "World"
        val detail = listOf(gameMode(), difficulty()).map(PauseText::plain).filter { it.isNotBlank() }.joinToString(SEPARATOR)
        return when {
            hosted -> PausePlace("HOSTED WORLD", name, serverDetail())
            SocialHosting.lanOpen -> PausePlace("OPEN TO LAN", name, detail)
            else -> PausePlace("SINGLEPLAYER", name, detail)
        }
    }
}
