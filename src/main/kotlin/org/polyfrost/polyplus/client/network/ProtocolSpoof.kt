package org.polyfrost.polyplus.client.network

//? if >= 26.4 {
/*import net.minecraft.client.multiplayer.ServerData
import net.minecraft.client.multiplayer.ServerStatusPinger
import org.polyfrost.polyplus.client.gui.serveredit.pingInto
import org.polyfrost.polyplus.client.lobby.LobbyCompat
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager

/**
 * Lets 26.4.1 clients join servers that still run 26.4.
 *
 * 26.4.1 bumped the protocol only for Realms and payload size changes, and Velocity and ViaVersion
 * treat both versions alike, so servers whose latest status ping reported 26.4 get its protocol.
 */
object ProtocolSpoof {
    private const val CLIENT_PROTOCOL = 779 // 26.4.1
    private const val SERVER_PROTOCOL = 778 // 26.4
    private const val PING_TIMEOUT_MS = 3_000L

    /**
     * Pings [server] if it has no status yet, so [protocolFor] knows its version. Blocks for up to
     * a few seconds, so it must not be called on the render thread.
     */
    @JvmStatic
    fun pingIfMissing(server: ServerData) {
        if (LobbyCompat.protocolVersion() != CLIENT_PROTOCOL || server.isRealm || server.ip == P2PSessionManager.P2P_PLACEHOLDER_IP) return
        if (server.state() == ServerData.State.SUCCESSFUL || server.state() == ServerData.State.INCOMPATIBLE) return
        val pinger = ServerStatusPinger()
        server.setState(ServerData.State.PINGING)
        try {
            pinger.pingInto(server, {}, {})
            // shortcut: a failed resolve or status leaves the state at PINGING, so those joins wait out the timeout; track the ping's own result if that shows up
            val deadline = System.currentTimeMillis() + PING_TIMEOUT_MS
            while (server.state() == ServerData.State.PINGING && System.currentTimeMillis() < deadline) {
                // the status request stays queued until a tick if the channel went active after it was sent
                pinger.tick()
                Thread.sleep(10)
            }
        } finally {
            pinger.removeAll()
            if (server.state() == ServerData.State.PINGING) server.setState(ServerData.State.INITIAL)
        }
    }

    /**
     * Returns the protocol version to send in the handshake to [server] in place of [protocol].
     */
    @JvmStatic
    fun protocolFor(server: ServerData?, protocol: Int): Int =
        if (protocol == CLIENT_PROTOCOL && server != null && !server.isRealm && server.protocol == SERVER_PROTOCOL) SERVER_PROTOCOL else protocol
}
*///?}
