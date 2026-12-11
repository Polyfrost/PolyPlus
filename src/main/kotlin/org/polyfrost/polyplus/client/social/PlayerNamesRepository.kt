package org.polyfrost.polyplus.client.social

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.PlayersApi
import org.polyfrost.polyplus.client.network.http.isSignInBlocked
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

object PlayerNamesRepository {
    private val LOGGER = LogManager.getLogger()
    private val lock = Mutex()
    private val inFlight = mutableSetOf<String>()

    // far above what any social screen shows at once
    private const val MAX_UNREFERENCED_NAMES = 2048

    private val _names = MutableStateFlow<Map<String, String>>(emptyMap())
    val names = _names.asStateFlow()

    fun resolve(ids: Collection<String>) = PolyPlusClient.SCOPE.launch {
        val toFetch = lock.withLock {
            val missing = ids.filter { it !in _names.value && it !in inFlight }
            inFlight.addAll(missing)
            missing
        }
        if (toFetch.isEmpty()) return@launch

        PlayersApi.resolve(toFetch)
            .onSuccess { resolved ->
                _names.update { current ->
                    val merged = current + resolved
                    if (merged.size <= MAX_UNREFERENCED_NAMES) return@update merged
                    // names the social lists still reference are kept, as conversation search reads them without resolving
                    // of the rest, Map.plus keeps insertion order, so the earliest resolved go first
                    val referenced = referencedIds()
                    val evictable = merged.keys.filter { it !in referenced }
                    if (evictable.size <= MAX_UNREFERENCED_NAMES) merged
                    else merged - evictable.take(evictable.size - MAX_UNREFERENCED_NAMES).toSet()
                }
            }
            .onFailure {
                if (it.isSignInBlocked()) LOGGER.debug("Failed to resolve {} player name(s): {}", toFetch.size, it.toString())
                else LOGGER.error("Failed to resolve {} player name(s)", toFetch.size, it)
            }

        lock.withLock { inFlight.removeAll(toFetch.toSet()) }
    }

    private fun referencedIds(): Set<String> = buildSet {
        FriendsRepository.friends.value.mapTo(this) { it.player }
        FriendsRepository.incomingRequests.value.mapTo(this) { it.player }
        FriendsRepository.outgoingRequests.value.mapTo(this) { it.player }
        GroupsRepository.groups.value.forEach { addAll(it.members) }
        SessionsRepository.incomingInvites.value.mapTo(this) { it.sender }
    }

    fun nameOr(uuid: String): String = _names.value[uuid] ?: shortId(uuid)

    private suspend fun fetchName(uuid: String): String? {
        repeat(5) { attempt ->
            _names.value[uuid]?.let { return it }
            resolve(listOf(uuid)).join()
            _names.value[uuid]?.let { return it }
            if (attempt < 4) delay(1500)
        }
        return null
    }

    fun whenResolved(uuid: String, block: (String) -> Unit) {
        resolve(listOf(uuid))
        PolyPlusClient.SCOPE.launch {
            withTimeoutOrNull(5_000) { names.mapNotNull { it[uuid] }.first() }?.let(block)
        }
    }

    @Composable
    fun displayName(uuid: String): String {
        val resolvedNames by names.collectAsState()
        // keyed on presence too, so a name evicted while still shown is resolved again
        LaunchedEffect(uuid, uuid in resolvedNames) { fetchName(uuid) }
        return resolvedNames[uuid] ?: shortId(uuid)
    }
}

private fun shortId(uuid: String): String = uuid.take(8)
