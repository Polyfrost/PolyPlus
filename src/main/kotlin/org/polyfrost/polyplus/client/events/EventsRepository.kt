@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.events

import org.polyfrost.design.ui.ExperimentalDesignUiApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.apache.logging.log4j.LogManager
import org.polyfrost.design.ui.a11y.A11y
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CosmeticCatalog
import org.polyfrost.polyplus.client.lobby.LobbySeason
import org.polyfrost.polyplus.client.network.http.EventsApi
import org.polyfrost.polyplus.client.network.http.PolyAuthorization
import org.polyfrost.polyplus.client.network.http.isSignInBlocked
import org.polyfrost.polyplus.libs.ktor.client.plugins.ResponseException
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus
import org.polyfrost.polyplus.client.social.SocialErrors
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import org.polyfrost.polyplus.privacy.PrivacyConsent
import java.time.Duration
import java.time.Instant
import java.util.UUID

internal data class SlotKey(val eventId: Int, val slot: String)

internal object EventsRepository {
    private const val REFRESH_MS = 5 * 60_000L
    private const val RETRY_MS = 60_000L
    private const val BOUNDARY_SLACK_MS = 2_000L
    private const val MAX_WAIT_MS = 6 * 60 * 60_000L

    private val LOGGER = LogManager.getLogger()

    var events by mutableStateOf<List<PlayerEvent>>(emptyList())
        private set
    var loading by mutableStateOf(false)
        private set
    var loaded by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    var claiming by mutableStateOf<SlotKey?>(null)
        private set
    var justOpened by mutableStateOf<SlotKey?>(null)
        private set
    var claims by mutableIntStateOf(0)
        private set
    var opened by mutableStateOf<PlayerEvent?>(null)
        private set
    private var epoch by mutableIntStateOf(0)

    private var fetchedAt = 0L
    private var generation = 0
    private val recorded = HashMap<SlotKey, EventGrant>()
    private var job: Job? = null
    private var queued = false
    private var inFlight = false
    private var claimJob: Job? = null
    private var owner: UUID? = null
    private var boundary: Job? = null

    val enabled: Boolean
        get() = PrivacyConsent.allowsOnlineServices()

    fun running(now: Instant = Instant.now()): List<PlayerEvent> {
        epoch
        return if (enabled) events.filter { it.runningAt(now) } else emptyList()
    }

    fun readyCount(now: Instant = Instant.now()): Int = running(now).sumOf { event -> event.slots.count { it.readyAt(now) } }

    fun refresh(force: Boolean = false) {
        if (!enabled) {
            clear()
            return
        }
        val id = ClientPlatform.localPlayerUuid()
        if (id != owner) {
            if (owner != null) reset()
            owner = id
        }
        if (inFlight) {
            if (force) queued = true
            return
        }
        if (!force && loaded && System.currentTimeMillis() - fetchedAt < if (failed) RETRY_MS else REFRESH_MS) return
        if (!force && PolyAuthorization.isSignInBlocked()) {
            if (!loaded) failed = true
            return
        }
        loading = true
        inFlight = true
        val launched = generation
        job = PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
            val result = EventsApi.active()
            result.exceptionOrNull()?.let {
                if (it.isSignInBlocked()) LOGGER.debug("Failed to load events: {}", it.toString())
                else LOGGER.warn("Failed to load events", it)
            }
            ClientPlatform.runOnMain {
                if (launched != generation) return@runOnMain
                inFlight = false
                job = null
                result.getOrNull()?.let { events = withRecorded(it.sortedBy { event -> event.startsAt }) }
                fetchedAt = System.currentTimeMillis()
                failed = result.isFailure
                loading = false
                loaded = true
                sync()
                Snapshot.sendApplyNotifications()
                if (queued) {
                    queued = false
                    refresh(force = true)
                }
            }
        }
    }

    fun reset() {
        job?.cancel()
        job = null
        clear()
    }

    fun claim(event: PlayerEvent, slot: EventSlot) {
        if (claiming != null || !slot.readyAt(Instant.now())) return
        val key = SlotKey(event.id, slot.slot)
        claiming = key
        val launched = generation
        val account = ClientPlatform.localPlayerUuid()
        claimJob = PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
            val result = when {
                ClientPlatform.localPlayerUuid() != account -> Result.failure(IllegalStateException("Account changed"))
                else -> EventsApi.claim(event.id, slot.slot)
            }
            ClientPlatform.runOnMain {
                if (launched != generation) return@runOnMain
                claiming = null
                result.onSuccess { grant ->
                    record(key, grant)
                    claims++
                    opened = event.copy(slots = event.slots.map { if (it.slot == slot.slot) it.copy(status = SlotStatus.Claimed, granted = grant) else it })
                    justOpened = key
                    if (owner == ClientPlatform.localPlayerUuid() && (grant.cosmeticIds.isNotEmpty() || grant.emoteIds.isNotEmpty())) {
                        PolyPlusClient.SCOPE.launch { runSuspendCatching { CosmeticCatalog.refreshPlayer() } }
                    }
                    A11y.announce("Reward claimed")
                }.onFailure {
                    LOGGER.warn("Failed to claim event reward {}/{}", event.id, slot.slot, it)
                    claimError(it)?.let(SocialErrors::emit) ?: SocialErrors.emit("Couldn't claim that reward. Try again in a moment.", it)
                    refresh(force = true)
                }
                Snapshot.sendApplyNotifications()
            }
        }
    }

    fun settle(key: SlotKey) {
        if (justOpened == key) justOpened = null
    }

    private fun record(key: SlotKey, grant: EventGrant) {
        recorded[key] = grant
        events = withRecorded(events)
        sync()
    }

    private fun withRecorded(fetched: List<PlayerEvent>): List<PlayerEvent> {
        if (recorded.isEmpty()) return fetched
        return fetched.map { event ->
            event.copy(
                slots = event.slots.map { slot ->
                    val grant = recorded[SlotKey(event.id, slot.slot)]
                    if (grant != null && slot.granted == null) slot.copy(status = SlotStatus.Claimed, granted = grant) else slot
                },
            )
        }
    }

    private fun claimError(error: Throwable): String? = when ((error as? ResponseException)?.response?.status?.value) {
        409 -> "You already claimed this one."
        410 -> "This one has closed."
        400 -> "That isn't ready to claim yet."
        else -> null
    }

    private fun clear() {
        generation++
        claimJob?.cancel()
        claimJob = null
        recorded.clear()
        boundary?.cancel()
        boundary = null
        events = emptyList()
        loaded = false
        failed = false
        loading = false
        claiming = null
        justOpened = null
        opened = null
        queued = false
        inFlight = false
        fetchedAt = 0L
        LobbySeason.snow = false
    }

    private fun sync() {
        val now = Instant.now()
        LobbySeason.snow = running(now).any { it.theme == EventTheme.Advent }
        boundary?.cancel()
        val next = events
            .flatMap { event -> event.slots.flatMap { listOf(it.opensAt, it.closesAt) } + event.endsAt }
            .filter { it.isAfter(now) }
            .minOrNull() ?: return
        val wait = (Duration.between(now, next).toMillis() + BOUNDARY_SLACK_MS).coerceAtMost(MAX_WAIT_MS)
        boundary = PolyPlusClient.SCOPE.launch {
            delay(wait)
            ClientPlatform.runOnMain {
                epoch++
                refresh(force = true)
            }
        }
    }
}
