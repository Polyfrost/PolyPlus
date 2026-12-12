package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.responses.SocialSettings
import org.polyfrost.polyplus.client.network.http.responses.SocialSettingsPatch
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.events.WebSocketMessage

object SocialSettingsRepository {
    private val LOGGER = LogManager.getLogger()

    private val lock = Mutex()

    private val state = Any()

    private var confirmed: SocialSettings? = null

    private var pending = listOf<PendingChange>()

    private val _settings = MutableStateFlow<SocialSettings?>(null)
    val settings: StateFlow<SocialSettings?> = _settings.asStateFlow()

    @Volatile
    private var applyingRemote = false

    val current: SocialSettings
        get() = _settings.value ?: SocialSettings(
            notifyFriendsOnline = PolyPlusConfig.friendOnlinePopups,
            notifyBestFriendsOnly = PolyPlusConfig.friendOnlineBestOnly,
        )

    internal fun earlyInitialize() {
        eventHandler<WebSocketMessage> { event ->
            val packet = event.packet
            if (packet is ClientboundPacket.SocialSettingsChanged) applyRemote(packet.settings())
        }
    }

    fun refresh() = PolyPlusClient.SCOPE.launch {
        lock.withLock {
            SocialApi.socialSettings()
                .onSuccess(::applyRemote)
                .onFailure { LOGGER.warn("Failed to load social settings", it) }
        }
    }

    fun update(change: (SocialSettings) -> SocialSettings) {
        val queued = synchronized(state) {
            val before = current
            val after = change(before)
            if (after == before) return
            if (confirmed == null) confirmed = before
            PendingChange(SocialSettingsPatch.between(before, after)).also { pending += it }
        }
        publish(recordingChanged = false)
        PolyPlusClient.SCOPE.launch {
            lock.withLock {
                SocialApi.putSocialSettings(queued.patch)
                    .onSuccess { saved -> settle(queued, saved) }
                    .onFailure {
                        LOGGER.error("Failed to save social settings", it)
                        SocialErrors.emit("Couldn't save your social settings", it)
                        settle(queued, null)
                    }
            }
        }
    }

    internal fun onPopupsSwitched(enabled: Boolean) {
        if (!applyingRemote) update { it.copy(notifyFriendsOnline = enabled) }
    }

    internal fun onBestOnlySwitched(enabled: Boolean) {
        if (!applyingRemote) update { it.copy(notifyBestFriendsOnly = enabled) }
    }

    private fun applyRemote(settings: SocialSettings) {
        synchronized(state) { confirmed = settings }
        publish(recordingChanged = true)
    }

    private fun settle(change: PendingChange, saved: SocialSettings?) {
        synchronized(state) {
            pending -= change
            if (saved != null) confirmed = saved
        }
        publish(recordingChanged = true)
    }

    private fun publish(recordingChanged: Boolean) {
        val shown = synchronized(state) {
            val base = confirmed ?: return
            pending.fold(base) { settings, change -> change.patch.applyTo(settings) }.also {
                _settings.value = it
                applyLocal(it)
            }
        }
        if (recordingChanged) RecentPlayersRepository.onRecordingChanged(shown.recordEncounters)
    }

    private class PendingChange(val patch: SocialSettingsPatch)

    private fun applyLocal(settings: SocialSettings) {
        if (PolyPlusConfig.friendOnlinePopups == settings.notifyFriendsOnline &&
            PolyPlusConfig.friendOnlineBestOnly == settings.notifyBestFriendsOnly
        ) {
            return
        }
        applyingRemote = true
        try {
            PolyPlusConfig.friendOnlinePopups = settings.notifyFriendsOnline
            PolyPlusConfig.friendOnlineBestOnly = settings.notifyBestFriendsOnly
            PolyPlusConfig.save()
        } finally {
            applyingRemote = false
        }
    }
}
