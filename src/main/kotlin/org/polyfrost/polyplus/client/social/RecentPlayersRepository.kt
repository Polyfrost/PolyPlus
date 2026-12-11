package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.RecentPlayer
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.events.WebSocketMessage
import java.util.concurrent.ConcurrentHashMap

object RecentPlayersRepository {
    private val LOGGER = LogManager.getLogger()

    const val UNDO_MS = 6_000L

    val paging = PagedList<RecentPlayer, String>("recently played with", { it.player.lowercase() }, SocialApi::recentPage)
    val players = paging.items

    private val _removing = MutableStateFlow<List<String>>(emptyList())
    val removing: StateFlow<List<String>> = _removing.asStateFlow()

    private val pendingRemovals = ConcurrentHashMap<String, Job>()

    @Volatile
    private var loadedOnce = false

    internal fun earlyInitialize() {
        eventHandler<WebSocketMessage> { event ->
            when (val packet = event.packet) {
                is ClientboundPacket.FriendRemoved -> if (loadedOnce) paging.syncHead()
                is ClientboundPacket.FriendRequestUpdated -> if (loadedOnce) paging.syncHead()
                else -> Unit
            }
        }
    }

    fun ensureLoaded() {
        if (loadedOnce) return
        loadedOnce = true
        paging.refresh()
    }

    fun refresh() {
        loadedOnce = true
        paging.refresh()
    }

    fun refreshHead() {
        loadedOnce = true
        paging.syncHead()
    }

    internal fun onRecordingChanged(recording: Boolean) {
        if (!loadedOnce) return
        if (recording) paging.refresh() else paging.clear()
    }

    fun remove(player: String) {
        val key = player.lowercase()
        if (pendingRemovals.containsKey(key)) return
        _removing.update { it + player }
        pendingRemovals[key] = PolyPlusClient.SCOPE.launch {
            delay(UNDO_MS)
            if (pendingRemovals.remove(key) == null) return@launch
            SocialApi.removeRecent(player)
                .onSuccess { paging.removeIf { PartyRepository.samePlayer(it.player, player) } }
                .onFailure {
                    LOGGER.error("Failed to remove $player from recently played with", it)
                    SocialErrors.emit("Couldn't remove them from this list", it)
                }
            _removing.update { list -> list.filterNot { PartyRepository.samePlayer(it, player) } }
        }
    }

    fun undo(player: String) {
        pendingRemovals.remove(player.lowercase())?.cancel()
        _removing.update { list -> list.filterNot { PartyRepository.samePlayer(it, player) } }
    }

    fun isRemoving(player: String, removing: List<String> = _removing.value): Boolean =
        removing.any { PartyRepository.samePlayer(it, player) }
}
