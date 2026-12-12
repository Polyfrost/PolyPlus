package org.polyfrost.polyplus.client.social

import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.ProfileApi
import org.polyfrost.polyplus.client.network.http.responses.LocationKind
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.network.websocket.ServerboundPacket
import org.polyfrost.polyplus.client.party.PartyJoin
import org.polyfrost.polyplus.client.party.PartyPresence
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.net.Inet6Address
import java.net.InetAddress
import java.util.Locale

object ActivityReporter {
    private const val MIN_INTERVAL_MS = 3000L
    private const val SETTINGS_RETRY_MS = 60_000L
    private val IPV4 = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
    private val PRIVATE_SUFFIXES = listOf(".local", ".lan", ".localhost", ".internal", ".home.arpa")
    private val HIDDEN = ServerboundPacket.SetActivity(null)

    @Volatile private var sharing: Boolean? = null
    @Volatile private var loading = false
    @Volatile private var nextLoadAt = 0L
    @Volatile private var lastSent: ServerboundPacket.SetActivity? = null
    @Volatile private var lastSentAt = 0L

    fun setSharing(on: Boolean) {
        if (on && sharing != true) {
            lastSent = null
            lastSentAt = 0L
        }
        sharing = on
    }

    fun tick() {
        if (!PolyConnection.isConnected) {
            lastSent = null
            sharing = null
            return
        }
        val on = sharing ?: return loadSharing()
        val next = if (on) current() else HIDDEN
        if (next == lastSent) return
        val now = System.currentTimeMillis()
        if (now - lastSentAt < MIN_INTERVAL_MS) return
        if (PolyConnection.sendPacket(next).isSuccess) {
            lastSent = next
            lastSentAt = now
        }
    }

    private fun loadSharing() {
        val now = System.currentTimeMillis()
        if (loading || now < nextLoadAt) return
        loading = true
        PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
            ProfileApi.ownSettings()
                .onFailure { nextLoadAt = System.currentTimeMillis() + SETTINGS_RETRY_MS }
            loading = false
        }
    }

    private fun current(): ServerboundPacket.SetActivity = when (PartyPresence.location().kind) {
        LocationKind.Singleplayer -> ServerboundPacket.SetActivity("singleplayer")
        LocationKind.HostedWorld -> ServerboundPacket.SetActivity("hosted")
        LocationKind.Server -> server()
        else -> ServerboundPacket.SetActivity("menu")
    }

    private fun server(): ServerboundPacket.SetActivity {
        val address = PartyJoin.serverAddress() ?: return ServerboundPacket.SetActivity("multiplayer")
        val host = PartyPresence.split(address).first.lowercase(Locale.ROOT).trimEnd('.')
        if (host.isEmpty()) return ServerboundPacket.SetActivity("multiplayer")
        return if (isPrivate(host)) ServerboundPacket.SetActivity("lan") else ServerboundPacket.SetActivity("multiplayer", host)
    }

    private fun isPrivate(host: String): Boolean {
        if (host == "localhost" || PRIVATE_SUFFIXES.any(host::endsWith)) return true
        val literal = IPV4.matches(host) || ':' in host
        if (!literal) return '.' !in host
        val address = runCatching { InetAddress.getByName(host) }.getOrNull() ?: return true
        if (address.isLoopbackAddress || address.isSiteLocalAddress || address.isLinkLocalAddress || address.isAnyLocalAddress) return true
        val bytes = address.address
        if (address is Inet6Address) return (bytes[0].toInt() and 0xFE) == 0xFC
        val first = bytes[0].toInt() and 0xFF
        val second = bytes[1].toInt() and 0xFF
        return first == 100 && second in 64..127
    }
}
