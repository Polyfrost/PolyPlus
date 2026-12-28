package org.polyfrost.polyplus.client.gui.pausescreen

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ServerData
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.gui.serveredit.ServerStatusProbe

/**
 * The player count a server reports in its status ping. A network's tab list only covers the backend
 * the player is on.
 */
internal object PauseServerCount {
    const val REFRESH_MILLIS = 60_000L
    private const val TIMEOUT_MILLIS = 5_000L
    private const val KEEP_MILLIS = 5 * REFRESH_MILLIS

    class Result(val online: Int?, val at: Long)

    private var address: String? = null
    private var probe: ServerStatusProbe? = null
    private var startedAt = 0L

    /** Null until the first ping to the current address has been answered or has failed. */
    var result by mutableStateOf<Result?>(null)
        private set

    init {
        eventHandler<TickEvent.End> { tick() }
    }

    fun request(ip: String) {
        val now = System.currentTimeMillis()
        if (ip != address) {
            probe?.close()
            probe = null
            address = ip
            result = null
        } else if (probe != null || now - startedAt < REFRESH_MILLIS) {
            return
        }
        startedAt = now
        probe = ServerStatusProbe(Minecraft.getInstance(), null).also {
            it.reset(ip)
            it.ping()
        }
    }

    private fun tick() {
        val current = probe ?: return
        current.tick()
        val online = current.data.players?.online()
        val pinging = current.data.state() == ServerData.State.PINGING
        if (online == null && pinging && System.currentTimeMillis() - startedAt < TIMEOUT_MILLIS) return
        current.close()
        probe = null
        // some servers hide their count by reporting 0 or -1
        val count = online?.takeIf { it > 0 }
        val known = result?.takeIf { it.online != null && startedAt - it.at < KEEP_MILLIS }
        if (count != null || known == null) result = Result(count, startedAt)
    }
}
