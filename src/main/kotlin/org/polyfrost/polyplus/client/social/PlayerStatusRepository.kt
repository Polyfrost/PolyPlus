package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.AccountApi
import org.polyfrost.polyplus.client.network.http.isSignInBlocked
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus

object PlayerStatusRepository {
    private val LOGGER = LogManager.getLogger()

    private val lock = Mutex()

    private val _status = MutableStateFlow(PlayerStatus.Online)
    val status = _status.asStateFlow()

    private val _customStatus = MutableStateFlow<String?>(null)
    val customStatus = _customStatus.asStateFlow()

    fun isBusy(): Boolean = _status.value == PlayerStatus.Busy

    fun setCustomStatus(text: String) {
        val trimmed = text.trim().take(CUSTOM_STATUS_MAX_LENGTH).takeIf { it.isNotEmpty() }
        if (trimmed == _customStatus.value) return
        val previous = _customStatus.value
        _customStatus.value = trimmed
        PolyPlusClient.SCOPE.launch {
            (if (trimmed == null) AccountApi.clearCustomStatus() else AccountApi.setCustomStatus(trimmed))
                .onFailure {
                    LOGGER.error("Failed to set custom status", it)
                    SocialErrors.emit("Couldn't change what you're up to", it)
                    if (_customStatus.value == trimmed) _customStatus.value = previous
                }
        }
    }

    fun refresh() = PolyPlusClient.SCOPE.launch {
        lock.withLock { load() }
    }

    @Volatile private var requested: PlayerStatus? = null

    fun set(status: PlayerStatus) {
        if (status == _status.value) return
        _status.value = status
        requested = status
        PolyPlusClient.SCOPE.launch {
            lock.withLock {
                val target = requested ?: return@withLock
                requested = null
                AccountApi.setStatus(target)
                    .onSuccess { if (requested == null) _status.value = target }
                    .onFailure {
                        LOGGER.error("Failed to set status to $target", it)
                        SocialErrors.emit("Couldn't change your status", it)
                        load()
                    }
            }
        }
    }

    private suspend fun load() {
        AccountApi.status()
            .onSuccess { if (it != PlayerStatus.Unknown && requested == null) _status.value = it }
            .onFailure {
                if (it.isSignInBlocked()) LOGGER.debug("Failed to load account status: {}", it.toString())
                else LOGGER.warn("Failed to load account status", it)
            }
        AccountApi.customStatus()
            .onSuccess { _customStatus.value = it }
            .onFailure {
                if (it.isSignInBlocked()) LOGGER.debug("Failed to load custom status: {}", it.toString())
                else LOGGER.warn("Failed to load custom status", it)
            }
    }

    const val CUSTOM_STATUS_MAX_LENGTH = 80
}
