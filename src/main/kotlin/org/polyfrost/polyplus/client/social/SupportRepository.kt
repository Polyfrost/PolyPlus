package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.Dispatchers
import kotlinx.serialization.json.JsonObject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.notifications.v1.Notification
import org.polyfrost.oneconfig.api.notifications.v1.NotificationAction
import org.polyfrost.oneconfig.api.notifications.v1.NotificationPosition
import org.polyfrost.oneconfig.api.notifications.v1.NotificationType
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.SupportApi
import org.polyfrost.polyplus.client.network.http.SupportApiException
import org.polyfrost.polyplus.client.network.http.SupportCreateResult
import org.polyfrost.polyplus.client.network.http.SupportPostResult
import org.polyfrost.polyplus.client.network.http.responses.SupportArticle
import org.polyfrost.polyplus.client.network.http.responses.SupportCreateTicketRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportFulfilRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportIncident
import org.polyfrost.polyplus.client.network.http.responses.SupportIncidentChoice
import org.polyfrost.polyplus.client.network.http.responses.SupportKnownIncident
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.network.http.responses.SupportLimits
import org.polyfrost.polyplus.client.network.http.responses.SupportLinkNotice
import org.polyfrost.polyplus.client.network.http.responses.SupportMessage
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.support.HELP_ICON
import org.polyfrost.polyplus.client.network.http.responses.SupportPostMessageRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportProject
import org.polyfrost.polyplus.client.network.http.responses.SupportRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportSettings
import org.polyfrost.polyplus.client.network.http.responses.SupportTestBuild
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketSummary
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketView
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.SparkCompat
import org.polyfrost.polyplus.compat.SparkProfile
import org.polyfrost.polyplus.events.WebSocketMessage
import org.polyfrost.polyplus.libs.ktor.http.HttpStatusCode
import java.io.File
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object SupportRepository {
    private val LOGGER = LogManager.getLogger("polyplus/support")

    const val OPEN_TICKET_CAP = 3
    const val LAUNCHER_CLOSED = "Open OneClient, then go to Get help and open this ticket."
    const val EDIT_WINDOW_MS = 15L * 60L * 1000L
    private const val TYPING_MS = 8_000L
    private const val PREVIEW_CHARS = 80
    const val SPARK_SECONDS = 60
    private const val SPARK_ICON = SOCIAL_ASSETS + "zap.svg"
    private const val SPARK_DONE_ICON = SOCIAL_ASSETS + "check.svg"
    private const val KNOWN_ICON = SOCIAL_ASSETS + "alert-triangle.svg"
    const val OUTCOME_FIXED = "fixed"
    const val OUTCOME_STILL_BROKEN = "still_broken"
    const val OUTCOME_NEW_PROBLEM = "new_problem"
    private val SPARK_DONE_TINT = PolyColor(0xFF23A55A.toInt())
    private const val SPARK_POLL_MS = 500L
    private const val SPARK_LIMIT_MS = (SPARK_SECONDS + 150) * 1000L
    private const val OPEN_TICKET_PROPERTY = "polyplus.openSupportTicket"
    private const val OPEN_TICKET_WAIT_MS = 45_000L
    private const val READ_ATTEMPTS = 4
    private const val READ_RETRY_MS = 2_000L
    private const val OFF_PAGE_PAGES = 10
    private const val NOT_SENT = "This message wasn't sent."
    private const val NOT_OPENED = "Support didn't open it."
    private const val OPENING_SLACK_MS = 10L * 60L * 1000L
    private const val OPENING_RETRY_MS = 30_000L
    private const val OPENING_RETRY_MAX_MS = 5L * 60L * 1000L
    private const val KNOWN_REFRESH_MS = 5L * 60L * 1000L

    val OPEN_STATUSES = setOf("open", "pending", "on_hold")

    private val OPENINGS_SERIALIZER = MapSerializer(String.serializer(), ListSerializer(QueuedOpening.serializer()))

    sealed interface PendingState {
        data object Sending : PendingState

        data class Queued(val queueId: Long) : PendingState

        data class Failed(val text: String, val refused: Boolean = false) : PendingState
    }

    data class PendingMessage(
        val key: String,
        val ticketId: String,
        val content: String,
        val files: List<SupportFiles.PickedFile>,
        val state: PendingState,
        val uploaded: Map<String, String> = emptyMap(),
        val createdAt: Long = System.currentTimeMillis(),
    ) {
        val attachmentIds: List<String> get() = files.mapNotNull { uploaded[it.name] }
    }

    @Serializable
    data class QueuedOpening(
        val key: String,
        val queueId: Long,
        val category: String,
        val content: String,
        val leftOut: List<String> = emptyList(),
        val failed: String? = null,
        val createdAt: Long = System.currentTimeMillis(),
        val screenshots: List<String> = emptyList(),
        val attachLog: Boolean = false,
        val projectId: String? = null,
        val incident: SupportIncidentChoice? = null,
        val voice: JsonObject? = null,
        val attachVoice: Boolean = true,
    ) {
        val title: String get() = content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "New ticket"
    }

    sealed interface RequestState {
        data object Sending : RequestState

        data class Missing(val closest: SupportFiles.PickedFile?) : RequestState

        data class Failed(val text: String, val tooBig: Boolean = false, val name: String? = null, val file: SupportFiles.PickedFile? = null) : RequestState

        data class Sent(val name: String, val sizeBytes: Long, val redacted: Boolean, val files: Int = 1, val missed: List<String> = emptyList()) : RequestState

        data class WrongFile(val name: String) : RequestState
    }

    sealed interface SparkState {
        data class Running(val startedAt: Long, val seconds: Int) : SparkState

        data object Uploading : SparkState

        data class Done(val url: String) : SparkState

        data class Failed(val text: String) : SparkState
    }

    private val _tickets = MutableStateFlow<List<SupportTicketSummary>>(emptyList())
    val tickets: StateFlow<List<SupportTicketSummary>> = _tickets.asStateFlow()

    private val _offPage = MutableStateFlow<Map<String, SupportTicketSummary>>(emptyMap())
    val offPage: StateFlow<Map<String, SupportTicketSummary>> = _offPage.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()
    enum class LaunchTicket { Opening, Failed, Unreachable }
    private val _launchTicket = MutableStateFlow<LaunchTicket?>(null)
    val launchTicket: StateFlow<LaunchTicket?> = _launchTicket.asStateFlow()
    private val _newFrom = MutableStateFlow<Map<String, Long>>(emptyMap())
    val newFrom: StateFlow<Map<String, Long>> = _newFrom.asStateFlow()

    private val _hasMore = MutableStateFlow(false)
    val hasMore: StateFlow<Boolean> = _hasMore.asStateFlow()

    @Volatile
    private var cursor: String? = null

    private val _unread = MutableStateFlow(0L)
    val unread: StateFlow<Long> = _unread.asStateFlow()

    private val views = ConcurrentHashMap<String, MutableStateFlow<SupportTicketView?>>()
    private val viewErrors = ConcurrentHashMap<String, MutableStateFlow<String?>>()

    private val _requests = MutableStateFlow<List<SupportRequest>>(emptyList())
    val requests: StateFlow<List<SupportRequest>> = _requests.asStateFlow()

    private val fulfilJobs = ConcurrentHashMap<String, Job>()
    private val createJobs = ConcurrentHashMap.newKeySet<Job>()
    private val sparkJobs = ConcurrentHashMap<String, Job>()
    private val sparkToasts = ConcurrentHashMap<String, Notification>()

    private val _requestStates = MutableStateFlow<Map<String, RequestState>>(emptyMap())
    val requestStates: StateFlow<Map<String, RequestState>> = _requestStates.asStateFlow()

    private val _spark = MutableStateFlow<Map<String, SparkState>>(emptyMap())
    val spark: StateFlow<Map<String, SparkState>> = _spark.asStateFlow()

    private val _linkNotice = MutableStateFlow<SupportLinkNotice?>(null)
    val linkNotice: StateFlow<SupportLinkNotice?> = _linkNotice.asStateFlow()

    private val _linkPending = MutableStateFlow<ClientboundPacket.SupportLinkPending?>(null)
    val linkPending: StateFlow<ClientboundPacket.SupportLinkPending?> = _linkPending.asStateFlow()

    private val _typing = MutableStateFlow<Map<String, Long>>(emptyMap())
    val typing: StateFlow<Map<String, Long>> = _typing.asStateFlow()

    private val _pending = MutableStateFlow<List<PendingMessage>>(emptyList())
    val pending: StateFlow<List<PendingMessage>> = _pending.asStateFlow()

    private val _openings = MutableStateFlow<List<QueuedOpening>>(emptyList())
    val openings: StateFlow<List<QueuedOpening>> = _openings.asStateFlow()

    private val _limits = MutableStateFlow(SupportLimits())
    val limits: StateFlow<SupportLimits> = _limits.asStateFlow()

    private val _settings = MutableStateFlow<SupportSettings?>(null)
    val settings: StateFlow<SupportSettings?> = _settings.asStateFlow()

    private val _limitsLoadedAt = MutableStateFlow(0L)
    val limitsLoadedAt: StateFlow<Long> = _limitsLoadedAt.asStateFlow()

    private val _projects = MutableStateFlow<List<SupportProject>>(emptyList())
    val projects: StateFlow<List<SupportProject>> = _projects.asStateFlow()

    private val testBuilds = ConcurrentHashMap<String, MutableStateFlow<List<SupportTestBuild>>>()

    private val _replyPrompts = MutableStateFlow<Map<String, String>>(emptyMap())
    val replyPrompts: StateFlow<Map<String, String>> = _replyPrompts.asStateFlow()

    private val _known = MutableStateFlow<List<SupportKnownIncident>>(emptyList())
    val known: StateFlow<List<SupportKnownIncident>> = _known.asStateFlow()

    private val _focusedIncident = MutableStateFlow<String?>(null)
    val focusedIncident: StateFlow<String?> = _focusedIncident.asStateFlow()

    private val knownLock = Any()

    data class LeftOutFile(val name: String, val at: Long, val handled: Boolean = false)

    private val _leftOut = MutableStateFlow<Map<String, List<LeftOutFile>>>(emptyMap())
    val leftOut: StateFlow<Map<String, List<LeftOutFile>>> = _leftOut.asStateFlow()

    private val drafts = ConcurrentHashMap<String, String>()

    private val readUpTo = ConcurrentHashMap<String, Long>()

    @Volatile
    private var account: String? = null

    @Volatile
    private var generation = 0

    @Volatile
    private var openTicketId: String? = null

    @Volatile
    private var openTicketRefusedFor: String? = null

    @Volatile
    private var openTicketTried = false

    private val notifiedFile: File
        get() = File(FabricLoader.getInstance().gameDir.toFile(), "polyplus/support/notified.json")

    private val notified: MutableMap<String, Long> by lazy { loadNotified() }

    private val openingsFile: File
        get() = File(FabricLoader.getInstance().gameDir.toFile(), "polyplus/support/openings.json")

    private val openingsLock = Any()

    private val storedOpenings: MutableMap<String, List<QueuedOpening>> by lazy { loadOpenings() }

    private val creating = ConcurrentHashMap.newKeySet<String>()
    private val earlyOpened = ConcurrentHashMap<String, String>()
    private val earlyRefused = ConcurrentHashMap<Long, String>()

    @Volatile
    private var openingCheck: Job? = null
    private var knownPoll: Job? = null

    private val _reuse = MutableStateFlow<QueuedOpening?>(null)
    val reuse: StateFlow<QueuedOpening?> = _reuse.asStateFlow()

    fun earlyInitialize() {
        watchOpenTicketProperty()
        eventHandler<WebSocketMessage> { event ->
            when (val packet = event.packet) {
                is ClientboundPacket.SupportMessageReceived -> onMessage(packet.ticketId, packet.message)
                is ClientboundPacket.SupportMessageUpdated -> onMessageUpdated(packet)
                is ClientboundPacket.SupportTicketUpdated -> onTicketUpdated(packet)
                is ClientboundPacket.SupportRequestAdded -> onRequestAdded(packet)
                is ClientboundPacket.SupportRequestUpdated -> onRequestUpdated(packet)
                is ClientboundPacket.SupportQueuedMessageRefused -> onRefused(packet)
                is ClientboundPacket.SupportTyping -> onTyping(packet.ticketId)
                is ClientboundPacket.SupportLinkPending -> _linkPending.value = packet
                is ClientboundPacket.SupportLinkNoticeUpdated -> {
                    _linkNotice.value = packet.notice
                    DiscordLink.refresh()
                }
                is ClientboundPacket.SupportTestBuildUpdated -> upsertTestBuild(packet.ticketId, packet.testBuild)
                is ClientboundPacket.SupportOpenTicket -> SupportNavigation.open(packet.ticketId)
                else -> Unit
            }
        }
        PolyPlusClient.SCOPE.launch {
            PlayerStatusRepository.status.collect { status ->
                if (status != PlayerStatus.Busy) notifyKnown(_known.value)
            }
        }
    }

    fun syncAccount() {
        val id = ChatIdentity.localId()
        val previous = account
        account = id
        if (previous != null && previous != id) reset()
        if (previous != id) synchronized(openingsLock) { _openings.value = storedOpenings[id].orEmpty() }
    }

    private fun reset() {
        generation++
        createJobs.forEach { it.cancel() }
        createJobs.clear()
        fulfilJobs.values.forEach { it.cancel() }
        fulfilJobs.clear()
        if (sparkJobs.isNotEmpty()) SparkCompat.cancelProfile()
        sparkJobs.values.forEach { it.cancel() }
        sparkJobs.clear()
        sparkToasts.keys.toList().forEach(::dismissSparkToast)
        cursor = null
        _tickets.value = emptyList()
        _offPage.value = emptyMap()
        _loaded.value = false
        _loadError.value = null
        _newFrom.value = emptyMap()
        _hasMore.value = false
        _unread.value = 0L
        views.values.forEach { it.value = null }
        viewErrors.values.forEach { it.value = null }
        testBuilds.values.forEach { it.value = emptyList() }
        _replyPrompts.value = emptyMap()
        _known.value = emptyList()
        _focusedIncident.value = null
        _requests.value = emptyList()
        _requestStates.value = emptyMap()
        _spark.value = emptyMap()
        _linkNotice.value = null
        _linkPending.value = null
        _typing.value = emptyMap()
        _pending.value = emptyList()
        openingCheck?.cancel()
        synchronized(openingsLock) {
            _openings.value = emptyList()
            creating.clear()
            earlyOpened.clear()
            earlyRefused.clear()
        }
        _reuse.value = null
        _limits.value = SupportLimits()
        _limitsLoadedAt.value = 0L
        _leftOut.value = emptyMap()
        drafts.clear()
        readUpTo.clear()
        uploadedForKey.clear()
        SupportNavigation.go(SupportRoute.Home)
    }

    fun onConnected() {
        syncAccount()
        PolyPlusClient.SCOPE.launch {
            runCatching { SupportRedaction.refresh() }
            refreshSettings()
            refreshKnown()
            refreshLimits().join()
            refreshTickets().join()
            reconcilePending()
            checkOpenings()
            refreshRequests()
            refreshLinkNotice()
            notifyUnreadOnConnect()
            openTicketFromProperty()
        }
        knownPoll?.cancel()
        knownPoll = PolyPlusClient.SCOPE.launch {
            while (true) {
                delay(KNOWN_REFRESH_MS)
                if (!PolyConnection.isConnected) break
                refreshKnown()
            }
        }
    }

    fun ticketFlow(id: String): StateFlow<SupportTicketView?> = views.getOrPut(id) { MutableStateFlow(null) }

    fun ticketError(id: String): StateFlow<String?> = viewErrors.getOrPut(id) { MutableStateFlow(null) }

    fun testBuildsFlow(id: String): StateFlow<List<SupportTestBuild>> = testBuilds.getOrPut(id) { MutableStateFlow(emptyList()) }

    fun takeDraft(ticketId: String): String? = drafts.remove(ticketId)

    fun summary(id: String): SupportTicketSummary? = _tickets.value.firstOrNull { it.id == id } ?: _offPage.value[id]

    fun openTickets(): List<SupportTicketSummary> = (_tickets.value + _offPage.value.values).filter { it.status in OPEN_STATUSES }

    fun refreshTickets(): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.tickets()
        if (gen != generation) return@launch
        result.onSuccess { page ->
            cursor = page.next
            _hasMore.value = page.next != null
            _tickets.value = page.items
            val shown = page.items.mapTo(HashSet()) { it.id }
            _offPage.value = _offPage.value.filterKeys { it !in shown }
            _loadError.value = null
            recountUnread()
        }.onFailure {
            LOGGER.warn("Couldn't load support tickets", it)
            _loadError.value = "Couldn't load your tickets. Check your connection and try again."
        }
        _loaded.value = true
        result.getOrNull()?.let { page -> loadOffPage(gen, page.next) }
    }

    private suspend fun loadOffPage(gen: Int, after: String?) {
        if (after == null) {
            _offPage.value = emptyMap()
            recountUnread()
            return
        }
        val found = HashMap<String, SupportTicketSummary>()
        var next: String? = null
        var pages = 0
        do {
            val page = SupportApi.tickets(next, unread = true).getOrElse { return }
            if (gen != generation) return
            page.items.associateByTo(found) { it.id }
            next = page.next
        } while (next != null && ++pages < OFF_PAGE_PAGES)
        next = after
        pages = 0
        while (next != null && pages++ < OFF_PAGE_PAGES) {
            if (openCount(found) >= _limits.value.openTickets.used) break
            val page = SupportApi.tickets(next).getOrNull() ?: break
            if (gen != generation) return
            page.items.filter { it.status in OPEN_STATUSES }.associateByTo(found) { it.id }
            next = page.next
        }
        if (gen != generation) return
        val shown = _tickets.value.mapTo(HashSet()) { it.id }
        _offPage.value = found.filterKeys { it !in shown }
        recountUnread()
    }

    private fun openCount(found: Map<String, SupportTicketSummary>): Int {
        val shown = _tickets.value
        val ids = shown.mapTo(HashSet()) { it.id }
        return shown.count { it.status in OPEN_STATUSES } + found.values.count { it.status in OPEN_STATUSES && it.id !in ids }
    }

    fun loadMoreTickets(): Job = PolyPlusClient.SCOPE.launch {
        val next = cursor ?: return@launch
        val gen = generation
        val result = SupportApi.tickets(next)
        if (gen != generation) return@launch
        result.onSuccess { page ->
            cursor = page.next
            _hasMore.value = page.next != null
            val known = _tickets.value.mapTo(HashSet()) { it.id }
            _tickets.value = _tickets.value + page.items.filter { it.id !in known }
            val shown = page.items.mapTo(HashSet()) { it.id }
            _offPage.value = _offPage.value.filterKeys { it !in shown }
            recountUnread()
        }
    }

    fun refreshLimits(): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.limits()
        if (gen != generation) return@launch
        result.onSuccess {
            _limits.value = it
            _limitsLoadedAt.value = System.currentTimeMillis()
        }
    }

    fun refreshSettings(): Job = PolyPlusClient.SCOPE.launch {
        SupportApi.settings().onSuccess { _settings.value = it }
    }

    fun discordUrl(): String = _settings.value?.discordBotUrl?.takeIf { it.isNotBlank() } ?: PolyPlusConstants.DISCORD_URL

    private fun loadProjects() = PolyPlusClient.SCOPE.launch {
        if (_projects.value.isNotEmpty()) return@launch
        SupportApi.projects().onSuccess { list ->
            _projects.value = list
            SupportClientInfo.knownProjectModIds = list.flatMapTo(HashSet()) { it.modIds }
        }
    }

    fun refreshKnown(): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        loadProjects().join()
        val mods = SupportClientInfo.polyfrostMods().mapTo(LinkedHashSet()) { it.id }
        val result = SupportApi.knownIncidents(mods)
        if (gen != generation) return@launch
        result.onSuccess { list ->
            _known.value = list
            notifyKnown(list)
        }
    }

    fun clearFocusedIncident() {
        _focusedIncident.value = null
    }

    private fun notifyKnown(list: List<SupportKnownIncident>) {
        val forAccount = account ?: return
        if (PlayerStatusRepository.isBusy()) return
        val fresh = synchronized(knownLock) {
            list.filter { incident ->
                val project = incident.project
                val key = "$forAccount:incident:${incident.id}"
                if (!incident.affectsYou || incident.projectId == null || project.isNullOrBlank() || key in notified) {
                    false
                } else {
                    notified[key] = 1L
                    true
                }
            }
        }
        if (fresh.isEmpty()) return
        saveNotified()
        ClientPlatform.runOnMain {
            fresh.forEach { incident ->
                runCatching {
                    Notifications.builder("PolyPlus", "Known issue in ${incident.project}: ${incident.title}")
                        .icon(KNOWN_ICON)
                        .position(toastPosition())
                        .action(NotificationAction("Details", primary = true, onClick = {
                            _focusedIncident.value = incident.id
                            SupportNavigation.go(SupportRoute.Home)
                            SupportNavigation.open()
                        }))
                        .send()
                }
            }
        }
    }

    fun refreshRequests(): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.requests()
        if (gen != generation) return@launch
        result.onSuccess { _requests.value = it }
    }

    fun refreshLinkNotice(): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.linkNotice()
        if (gen != generation) return@launch
        result.onSuccess { _linkNotice.value = it }
    }

    fun dismissLinkNotice() {
        _linkNotice.value = null
        PolyPlusClient.SCOPE.launch { SupportApi.dismissLinkNotice() }
    }

    fun clearLinkPending() {
        _linkPending.value = null
    }

    fun loadTicket(id: String): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.ticket(id)
        if (gen != generation) return@launch
        result.onSuccess { fresh ->
            val flow = views.getOrPut(id) { MutableStateFlow(null) }
            val view = flow.value?.let { keepHistory(it, fresh) } ?: fresh
            flow.value = view
            viewErrors[id]?.value = null
            dropDelivered(fresh.messages)
            upsertSummary(view.summary())
            markRead(view)
        }.onFailure {
            LOGGER.warn("Couldn't load support ticket {}", id, it)
            viewErrors.getOrPut(id) { MutableStateFlow(null) }.value = when ((it as? SupportApiException)?.status) {
                403, 404 -> "This ticket isn't on this account."
                else -> "Couldn't load this ticket. Try again in a moment."
            }
        }
        val builds = SupportApi.testBuilds(id)
        if (gen != generation) return@launch
        builds.onSuccess { list -> testBuilds.getOrPut(id) { MutableStateFlow(emptyList()) }.value = list }
    }

    private fun dropDelivered(messages: List<SupportMessage>) {
        val keys = messages.mapNotNullTo(HashSet()) { message -> message.idempotencyKey.takeIf { message.fromContact } }
        if (keys.isEmpty()) return
        if (_pending.value.none { it.key in keys }) return
        _pending.value = _pending.value.filterNot { it.key in keys }
    }

    private suspend fun reconcilePending() {
        val gen = generation
        val waiting = _pending.value.filter { it.state !is PendingState.Sending }
        if (waiting.isEmpty()) return
        val queuedLeft = SupportApi.limits().getOrNull()?.queued?.used
        if (gen != generation) return
        val delivered = HashSet<String>()
        val checked = HashSet<String>()
        for (ticketId in waiting.mapTo(LinkedHashSet()) { it.ticketId }) {
            val followUps = (_tickets.value + _offPage.value.values).filter { it.previousTicketId == ticketId }.map { it.id }
            var complete = true
            for (id in listOf(ticketId) + followUps) {
                val view = if (views[id]?.value != null) {
                    loadTicket(id).join()
                    views[id]?.value?.takeIf { viewErrors[id]?.value == null }
                } else {
                    SupportApi.ticket(id).getOrNull()
                }
                if (gen != generation) return
                if (view == null) {
                    complete = false
                    continue
                }
                view.messages.mapNotNullTo(delivered) { message -> message.idempotencyKey.takeIf { message.fromContact } }
            }
            if (complete) checked += ticketId
        }
        val keys = waiting.mapTo(HashSet()) { it.key }
        _pending.value = _pending.value.mapNotNull { bubble ->
            when {
                bubble.key !in keys -> bubble
                bubble.key in delivered -> null
                bubble.state is PendingState.Queued && queuedLeft == 0L && bubble.ticketId in checked ->
                    bubble.copy(state = PendingState.Failed(NOT_SENT), uploaded = emptyMap())
                else -> bubble
            }
        }
    }

    private fun checkOpenings() {
        openingCheck?.cancel()
        val gen = generation
        openingCheck = PolyPlusClient.SCOPE.launch {
            var wait = OPENING_RETRY_MS
            while (gen == generation && !reconcileOpenings(gen)) {
                delay(wait)
                wait = (wait * 2).coerceAtMost(OPENING_RETRY_MAX_MS)
            }
        }
    }

    private suspend fun reconcileOpenings(gen: Int): Boolean {
        val waiting = _openings.value.filter { it.failed == null }
        if (waiting.isEmpty()) return true
        val queuedLeft = SupportApi.limits().getOrNull()?.queued?.used ?: return false
        if (gen != generation) return true
        val opened = openedSince(gen, waiting.minOf { it.createdAt } - OPENING_SLACK_MS) ?: return false
        if (gen != generation) return true
        val keys = waiting.mapTo(HashSet()) { it.key }
        val delivered = ArrayList<QueuedOpening>()
        editOpenings { list ->
            list.mapNotNull { opening ->
                when {
                    opening.key !in keys || opening.failed != null -> opening
                    opening.key in opened -> {
                        delivered += opening
                        null
                    }
                    queuedLeft == 0L -> opening.copy(failed = NOT_OPENED)
                    else -> opening
                }
            }
        }
        delivered.forEach { opening -> opened[opening.key]?.let { id -> if (opening.leftOut.isNotEmpty()) addLeftOut(id, opening.leftOut) } }
        if (delivered.isNotEmpty()) refreshTickets()
        return queuedLeft == 0L
    }

    private suspend fun openedSince(gen: Int, since: Long): Map<String, String>? {
        val opened = HashMap<String, String>()
        var next: String? = null
        var pages = 0
        do {
            val page = SupportApi.tickets(next).getOrElse { return null }
            if (gen != generation) return opened
            val recent = page.items.filter { (parseTime(it.createdAt) ?: 0L) >= since }
            for (ticket in recent) {
                var view = SupportApi.ticket(ticket.id).getOrElse { return null }
                var older = 0
                while (true) {
                    if (gen != generation) return opened
                    view.messages.forEach { message -> message.idempotencyKey?.takeIf { message.fromContact }?.let { opened[it] = ticket.id } }
                    if (!view.hasMore) break
                    val oldest = view.messages.minOfOrNull { it.id } ?: break
                    if (++older > OFF_PAGE_PAGES) return null
                    view = SupportApi.ticket(ticket.id, before = oldest).getOrElse { return null }
                }
            }
            next = page.next.takeIf { recent.size == page.items.size }
        } while (next != null && ++pages < OFF_PAGE_PAGES)
        return opened
    }

    private fun keepHistory(old: SupportTicketView, fresh: SupportTicketView): SupportTicketView {
        val oldest = fresh.messages.minOfOrNull { it.id } ?: return fresh
        val older = old.messages.filter { it.id < oldest }
        if (older.isEmpty()) return fresh
        return fresh.copy(messages = older + fresh.messages, hasMore = old.hasMore)
    }

    fun loadOlder(id: String): Job = PolyPlusClient.SCOPE.launch {
        val flow = views[id] ?: return@launch
        val view = flow.value ?: return@launch
        val oldest = view.messages.minOfOrNull { it.id } ?: return@launch
        val gen = generation
        val result = SupportApi.ticket(id, before = oldest)
        if (gen != generation) return@launch
        result.onSuccess { older ->
            val current = flow.value ?: return@onSuccess
            val known = current.messages.mapTo(HashSet()) { it.id }
            flow.value = current.copy(
                messages = (older.messages.filter { it.id !in known } + current.messages).sortedBy { it.id },
                hasMore = older.hasMore,
            )
        }
    }

    fun markViewed(ticketId: String) {
        views[ticketId]?.value?.let(::markRead)
    }

    private fun markRead(view: SupportTicketView) {
        if (!SupportNavigation.viewing(view.id)) return
        val last = view.messages.maxOfOrNull { it.id } ?: return
        val unread = maxOf(view.unread, summary(view.id)?.unread ?: 0L)
        if (unread == 0L) return
        view.messages.filter { it.fromTeam }.takeLast(unread.toInt()).firstOrNull()?.let { first -> _newFrom.value = _newFrom.value + (view.id to first.id) }
        updateSummary(view.id) { it.copy(unread = 0) }
        views[view.id]?.let { flow -> flow.value = flow.value?.copy(unread = 0) }
        sendRead(view.id, last)
    }

    private fun sendRead(ticketId: String, messageId: Long) {
        if ((readUpTo[ticketId] ?: 0L) >= messageId) return
        readUpTo.merge(ticketId, messageId) { a, b -> maxOf(a, b) }
        val gen = generation
        PolyPlusClient.SCOPE.launch {
            repeat(READ_ATTEMPTS) { attempt ->
                if (gen != generation) return@launch
                if (SupportApi.markRead(ticketId, messageId).isSuccess) return@launch
                delay(READ_RETRY_MS * (attempt + 1))
            }
            readUpTo.remove(ticketId, messageId)
        }
    }

    fun dismissLaunchTicket() {
        _launchTicket.value = null
    }

    fun forgetLaunchTicket() {
        openTicketId = null
        _launchTicket.value = null
    }

    fun retryLaunchTicket() {
        if (openTicketId == null) return
        _launchTicket.value = LaunchTicket.Opening
        openTicketFromProperty()
    }

    fun clearNewFrom(ticketId: String) {
        _newFrom.value = _newFrom.value - ticketId
    }

    private fun recountUnread() {
        _unread.value = _tickets.value.sumOf { it.unread } + _offPage.value.values.sumOf { it.unread }
    }

    private fun upsertSummary(summary: SupportTicketSummary) {
        val list = _tickets.value
        when {
            list.any { it.id == summary.id } -> _tickets.value = list.map { if (it.id == summary.id) summary else it }
            summary.id in _offPage.value -> _offPage.value = _offPage.value + (summary.id to summary)
            else -> _tickets.value = listOf(summary) + list
        }
        recountUnread()
    }

    private fun updateSummary(id: String, change: (SupportTicketSummary) -> SupportTicketSummary) {
        _tickets.value = _tickets.value.map { if (it.id == id) change(it) else it }
        _offPage.value[id]?.let { _offPage.value = _offPage.value + (id to change(it)) }
        recountUnread()
    }

    private fun updateView(id: String, change: (SupportTicketView) -> SupportTicketView) {
        val flow = views[id] ?: return
        flow.value = flow.value?.let(change)
    }

    fun articles(category: String?, query: String?, onResult: (List<SupportArticle>) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val list = SupportApi.articles(category, query).map { it.articles }.getOrDefault(emptyList())
        ClientPlatform.runOnMain { onResult(list) }
    }

    fun incidents(category: String?, projectId: String?, onResult: (List<SupportIncident>) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val list = SupportApi.incidentBanner(category, projectId).getOrDefault(emptyList())
        ClientPlatform.runOnMain { onResult(list) }
    }

    data class NewTicket(
        val category: String,
        val content: String,
        val files: List<SupportFiles.PickedFile>,
        val projectId: String?,
        val incident: SupportIncidentChoice?,
        val idempotencyKey: String,
        val voice: JsonObject? = null,
        val attachVoice: Boolean = true,
    )

    sealed interface CreateResult {
        data class Created(val ticket: SupportTicketView, val leftOut: List<String>) : CreateResult

        data object Queued : CreateResult

        data class Failed(val text: String) : CreateResult
    }

    private val uploadedForKey = ConcurrentHashMap<String, MutableMap<String, String>>()

    fun createTicket(form: NewTicket, onResult: (CreateResult) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        SupportRedaction.ready()
        if (gen != generation) return@launch
        val uploaded = uploadedForKey.getOrPut(form.idempotencyKey) { ConcurrentHashMap() }
        val leftOut = mutableListOf<String>()
        for (file in form.files) {
            if (uploaded.containsKey(file.name)) continue
            if (SupportFiles.tooBig(file, _limits.value)) {
                leftOut += file.name
                continue
            }
            val upload = SupportFiles.upload(file)
            if (gen != generation) return@launch
            when (val result = upload) {
                is SupportFiles.UploadResult.Done -> uploaded[file.name] = result.id
                is SupportFiles.UploadResult.TooBig -> leftOut += file.name
                is SupportFiles.UploadResult.Failed -> {
                    ClientPlatform.runOnMain { onResult(CreateResult.Failed(result.message)) }
                    return@launch
                }
            }
        }
        val request = SupportCreateTicketRequest(
            category = form.category,
            content = form.content,
            attachmentIds = form.files.mapNotNull { uploaded[it.name] },
            clientInfo = SupportClientInfo.build(form.voice?.takeIf { form.attachVoice }),
            projectId = form.projectId,
            language = language(),
            incidentChoice = form.incident,
            idempotencyKey = form.idempotencyKey,
        )
        if (gen != generation) return@launch
        creating += form.idempotencyKey
        try {
            postNewTicket(form, request, leftOut, gen, onResult)
        } finally {
            forgetCreate(form.idempotencyKey)
        }
    }.also { job ->
        createJobs += job
        job.invokeOnCompletion { createJobs -= job }
    }

    private suspend fun postNewTicket(form: NewTicket, request: SupportCreateTicketRequest, leftOut: List<String>, gen: Int, onResult: (CreateResult) -> Unit) {
        val created = SupportApi.createTicket(request)
        if (gen != generation) return
        val result = created.fold(
            onSuccess = { outcome ->
                uploadedForKey.remove(form.idempotencyKey)
                refreshLimits()
                when (outcome) {
                    is SupportCreateResult.Created -> {
                        val view = outcome.ticket
                        views.getOrPut(view.id) { MutableStateFlow(null) }.value = view
                        upsertSummary(view.summary())
                        if (leftOut.isNotEmpty()) addLeftOut(view.id, leftOut)
                        CreateResult.Created(view, leftOut)
                    }
                    is SupportCreateResult.Queued -> {
                        queueOpening(
                            QueuedOpening(
                                form.idempotencyKey,
                                outcome.queueId,
                                form.category,
                                form.content,
                                leftOut,
                                screenshots = form.files.filter { it.kind == SupportFiles.Kind.SCREENSHOT }.mapNotNull { it.source?.path },
                                attachLog = form.files.any { it.kind == SupportFiles.Kind.LOG },
                                projectId = form.projectId,
                                incident = form.incident,
                                voice = form.voice,
                                attachVoice = form.attachVoice,
                            ),
                        )
                        CreateResult.Queued
                    }
                }
            },
            onFailure = { CreateResult.Failed(errorText(it, "Couldn't send your ticket. Try again in a moment.")) },
        )
        ClientPlatform.runOnMain { onResult(result) }
    }

    private fun queueOpening(opening: QueuedOpening) {
        val deliveredTo = synchronized(openingsLock) {
            val ticketId = earlyOpened.remove(opening.key)
            if (ticketId == null) {
                val refused = earlyRefused.remove(opening.queueId)
                editOpenings { list -> list.filterNot { it.key == opening.key } + opening.copy(failed = refused) }
            }
            ticketId
        }
        if (deliveredTo != null && opening.leftOut.isNotEmpty()) addLeftOut(deliveredTo, opening.leftOut)
    }

    private fun forgetCreate(key: String) {
        synchronized(openingsLock) {
            creating -= key
            earlyOpened.remove(key)
            if (creating.isEmpty()) earlyRefused.clear()
        }
    }

    private fun takeOpening(key: String, ticketId: String): QueuedOpening? = synchronized(openingsLock) {
        val found = _openings.value.firstOrNull { it.key == key }
        if (found != null) {
            editOpenings { list -> list.filterNot { it.key == key } }
        } else if (key in creating) {
            earlyOpened[key] = ticketId
        }
        found
    }

    private fun editOpenings(change: (List<QueuedOpening>) -> List<QueuedOpening>) {
        synchronized(openingsLock) {
            val current = _openings.value
            val list = change(current)
            if (list == current) return
            _openings.value = list
            val id = account?.takeIf { it.isNotEmpty() } ?: return
            if (list.isEmpty()) storedOpenings.remove(id) else storedOpenings[id] = list
            runCatching {
                val file = openingsFile
                file.parentFile?.mkdirs()
                file.writeText(PolyPlusClient.JSON.encodeToString(OPENINGS_SERIALIZER, HashMap(storedOpenings)))
            }.onFailure { LOGGER.warn("Couldn't save queued support tickets", it) }
        }
    }

    private fun loadOpenings(): MutableMap<String, List<QueuedOpening>> = runCatching {
        val file = openingsFile.takeIf { it.isFile } ?: return@runCatching HashMap<String, List<QueuedOpening>>()
        HashMap(PolyPlusClient.JSON.decodeFromString(OPENINGS_SERIALIZER, file.readText()))
    }.onFailure { LOGGER.warn("Couldn't read queued support tickets", it) }.getOrElse { HashMap() }

    fun reuseOpening(key: String) {
        val opening = _openings.value.firstOrNull { it.key == key && it.failed != null } ?: return
        _reuse.value = opening
        SupportNavigation.go(SupportRoute.NewTicket(opening.category))
    }

    fun takeReuse(): QueuedOpening? = _reuse.value.also { _reuse.value = null }

    private fun addLeftOut(ticketId: String, names: List<String>) {
        val now = System.currentTimeMillis()
        _leftOut.value = _leftOut.value + (ticketId to _leftOut.value[ticketId].orEmpty() + names.map { LeftOutFile(it, now) })
    }

    private fun handleLeftOut(ticketId: String) {
        val files = _leftOut.value[ticketId] ?: return
        _leftOut.value = _leftOut.value + (ticketId to files.map { it.copy(handled = true) })
    }

    fun continueTicket(ticketId: String, text: String) {
        if (text.isNotBlank()) drafts[ticketId] = text
        SupportNavigation.go(SupportRoute.Ticket(ticketId))
    }

    fun send(ticketId: String, content: String, files: List<SupportFiles.PickedFile>): Job {
        val key = UUID.randomUUID().toString()
        val bubble = PendingMessage(key, ticketId, content, files, PendingState.Sending)
        _pending.value = _pending.value + bubble
        _replyPrompts.value = _replyPrompts.value - ticketId
        return PolyPlusClient.SCOPE.launch { deliver(key) }
    }

    fun answerTestBuild(ticketId: String, buildId: String, outcome: String, onResult: (String?) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.answerTestBuild(buildId, outcome)
        if (gen != generation) return@launch
        val error = result.fold(
            onSuccess = { build ->
                upsertTestBuild(ticketId, build.copy(followUpTicketId = null))
                val follow = build.followUpTicketId
                val target = follow ?: ticketId
                val prompts = if (follow != null) _replyPrompts.value - ticketId else _replyPrompts.value
                _replyPrompts.value = when (outcome) {
                    OUTCOME_STILL_BROKEN -> prompts + (target to "What happened?")
                    OUTCOME_NEW_PROBLEM -> prompts + (target to "What's the new problem?")
                    else -> prompts - target
                }
                if (follow != null) {
                    loadTicket(follow)
                    if (SupportNavigation.viewing(ticketId)) {
                        ClientPlatform.runOnMain { SupportNavigation.go(SupportRoute.Ticket(follow)) }
                    }
                }
                null
            },
            onFailure = { errorText(it, "Couldn't save your answer. Try again in a moment.") },
        )
        loadTicket(ticketId)
        ClientPlatform.runOnMain { onResult(error) }
    }

    fun retry(key: String): Job = PolyPlusClient.SCOPE.launch {
        setPending(key) { it.copy(state = PendingState.Sending) }
        deliver(key)
    }

    private suspend fun deliver(key: String) {
        val gen = generation
        val bubble = _pending.value.firstOrNull { it.key == key } ?: return
        val uploaded = bubble.uploaded.toMutableMap()
        val tooBig = mutableListOf<String>()
        for (file in bubble.files) {
            if (uploaded.containsKey(file.name)) continue
            if (SupportFiles.tooBig(file, _limits.value)) {
                tooBig += file.name
                continue
            }
            when (val result = SupportFiles.upload(file)) {
                is SupportFiles.UploadResult.Done -> uploaded[file.name] = result.id
                is SupportFiles.UploadResult.TooBig -> tooBig += file.name
                is SupportFiles.UploadResult.Failed -> {
                    if (gen == generation) setPending(key) { it.copy(uploaded = uploaded, state = PendingState.Failed(result.message)) }
                    return
                }
            }
        }
        if (gen != generation) return
        if (tooBig.isNotEmpty()) addLeftOut(bubble.ticketId, tooBig)
        val files = bubble.files.filterNot { it.name in tooBig }
        if (bubble.content.isBlank() && files.none { uploaded.containsKey(it.name) }) {
            _pending.value = _pending.value.filterNot { it.key == key }
            return
        }
        setPending(key) { it.copy(files = files, uploaded = uploaded) }
        post(key, gen)
    }

    private suspend fun post(key: String, gen: Int) {
        val bubble = _pending.value.firstOrNull { it.key == key } ?: return
        val sent = SupportApi.postMessage(bubble.ticketId, SupportPostMessageRequest(bubble.content, bubble.attachmentIds, key))
        if (gen != generation) return
        sent
            .onSuccess { result ->
                when (result) {
                    is SupportPostResult.Posted -> {
                        _pending.value = _pending.value.filterNot { it.key == key }
                        val follow = result.posted.followUp
                        if (follow != null) {
                            views.getOrPut(follow.id) { MutableStateFlow(null) }.value = follow
                            upsertSummary(follow.summary())
                        }
                        addMessage(follow?.id ?: bubble.ticketId, result.posted.message)
                        if (follow != null && SupportNavigation.viewing(bubble.ticketId)) {
                            ClientPlatform.runOnMain { SupportNavigation.go(SupportRoute.Ticket(follow.id)) }
                        }
                    }
                    is SupportPostResult.Queued -> setPending(key) { it.copy(state = PendingState.Queued(result.queueId)) }
                }
            }
            .onFailure { error ->
                setPending(key) { it.copy(state = PendingState.Failed(errorText(error, "Couldn't send."))) }
            }
    }

    fun deleteOpening(key: String): Job = PolyPlusClient.SCOPE.launch {
        val opening = _openings.value.firstOrNull { it.key == key } ?: return@launch
        if (opening.failed != null) {
            editOpenings { list -> list.filterNot { it.key == key } }
            return@launch
        }
        SupportApi.deleteQueued(opening.queueId)
            .onSuccess {
                editOpenings { list -> list.filterNot { it.key == key } }
                refreshLimits()
            }
            .onFailure { SocialErrors.emit(errorText(it, "Couldn't delete that ticket.")) }
    }

    fun editOpening(key: String, content: String, onResult: (String?) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val opening = _openings.value.firstOrNull { it.key == key && it.failed == null }
        val error = opening?.let {
            SupportApi.editQueued(it.queueId, content).fold(
                onSuccess = {
                    editOpenings { list -> list.map { item -> if (item.key == key) item.copy(content = content) else item } }
                    null
                },
                onFailure = { error -> errorText(error, "Couldn't change that ticket.") },
            )
        }
        ClientPlatform.runOnMain { onResult(error) }
    }

    fun editPending(key: String, content: String, onResult: (String?) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val bubble = _pending.value.firstOrNull { it.key == key }
        val queued = bubble?.state as? PendingState.Queued
        val error = if (queued != null) {
            SupportApi.editQueued(queued.queueId, content).fold(
                onSuccess = {
                    setPending(key) { it.copy(content = content) }
                    null
                },
                onFailure = { errorText(it, "Couldn't change that message.") },
            )
        } else {
            if (bubble != null) setPending(key) { it.copy(content = content) }
            null
        }
        ClientPlatform.runOnMain { onResult(error) }
    }

    fun deletePending(key: String): Job = PolyPlusClient.SCOPE.launch {
        val bubble = _pending.value.firstOrNull { it.key == key } ?: return@launch
        val queued = bubble.state as? PendingState.Queued
        if (queued != null) {
            SupportApi.deleteQueued(queued.queueId)
                .onSuccess { _pending.value = _pending.value.filterNot { it.key == key } }
                .onFailure { SocialErrors.emit(errorText(it, "Couldn't delete that message.")) }
        } else {
            _pending.value = _pending.value.filterNot { it.key == key }
        }
    }

    private fun setPending(key: String, change: (PendingMessage) -> PendingMessage) {
        _pending.value = _pending.value.map { if (it.key == key) change(it) else it }
    }

    fun canEdit(message: SupportMessage): Boolean {
        if (!message.fromContact || message.deleted || message.channel == "discord") return false
        val sent = parseTime(message.createdAt) ?: return false
        return System.currentTimeMillis() - sent < EDIT_WINDOW_MS
    }

    fun editMessage(ticketId: String, messageId: Long, content: String): Job = PolyPlusClient.SCOPE.launch {
        SupportApi.editMessage(ticketId, messageId, content)
            .onSuccess { updated -> updateView(ticketId) { view -> view.copy(messages = view.messages.map { if (it.id == messageId) updated else it }) } }
            .onFailure { SocialErrors.emit(errorText(it, "Couldn't change that message.")) }
    }

    fun deleteMessage(ticketId: String, messageId: Long): Job = PolyPlusClient.SCOPE.launch {
        SupportApi.deleteMessage(ticketId, messageId)
            .onSuccess { updateView(ticketId) { view -> view.copy(messages = view.messages.filterNot { it.id == messageId }) } }
            .onFailure { SocialErrors.emit(errorText(it, "Couldn't delete that message.")) }
    }

    fun solve(ticketId: String, selfResolved: Boolean): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val result = SupportApi.solve(ticketId, selfResolved)
        if (gen != generation) return@launch
        result
            .onSuccess { view ->
                val flow = views.getOrPut(ticketId) { MutableStateFlow(null) }
                flow.value = flow.value?.let { keepHistory(it, view) } ?: view
                upsertSummary(view.summary())
            }
            .onFailure { SocialErrors.emit(errorText(it, "Couldn't mark this as solved. Try again in a moment.")) }
    }

    fun rate(ticketId: String, up: Boolean): Job = PolyPlusClient.SCOPE.launch {
        val gen = generation
        val rating = if (up) 1 else -1
        val before = views[ticketId]?.value?.rating ?: summary(ticketId)?.rating
        updateSummary(ticketId) { it.copy(rating = rating) }
        updateView(ticketId) { it.copy(rating = rating) }
        val result = SupportApi.rate(ticketId, up)
        if (gen != generation) return@launch
        result.onFailure {
            if ((views[ticketId]?.value?.rating ?: summary(ticketId)?.rating) == rating) {
                updateSummary(ticketId) { it.copy(rating = before) }
                updateView(ticketId) { it.copy(rating = before) }
            }
            SocialErrors.emit(errorText(it, "Couldn't save your rating. Try again in a moment."))
        }
    }

    fun openInDiscord(ticketId: String, onNeedsLink: () -> Unit): Job = PolyPlusClient.SCOPE.launch {
        SupportApi.openInDiscord(ticketId)
            .onSuccess { ClientPlatform.openUri(it.url) }
            .onFailure { error ->
                when ((error as? SupportApiException)?.code) {
                    "discord_not_linked" -> ClientPlatform.runOnMain(onNeedsLink)
                    else -> SocialErrors.emit(errorText(error, "Couldn't open Discord. Try again in a moment."))
                }
            }
    }

    fun startLink(): Job = PolyPlusClient.SCOPE.launch {
        SupportApi.startLink()
            .onSuccess { ClientPlatform.openUri(it.url) }
            .onFailure { SocialErrors.emit(errorText(it, "Couldn't start linking. Try again in a moment.")) }
    }

    fun confirmLink(code: String, onResult: (String?) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val error = SupportApi.confirmLink(code.trim().uppercase()).fold(
            onSuccess = {
                _linkPending.value = null
                refreshTickets()
                DiscordLink.refresh()
                null
            },
            onFailure = {
                when ((it as? SupportApiException)?.code) {
                    "wrong_code" -> "That code doesn't match. Check the code in your browser and try again."
                    "expired" -> "This code has expired. Start linking again."
                    else -> errorText(it, "Couldn't link Discord. Try again in a moment.")
                }
            },
        )
        ClientPlatform.runOnMain { onResult(error) }
    }

    fun openInLauncher(ticketId: String, onResult: (String?) -> Unit): Job = PolyPlusClient.SCOPE.launch {
        val error = SupportApi.openInLauncher(ticketId).fold(
            onSuccess = { null },
            onFailure = {
                if ((it as? SupportApiException)?.code == "not_connected") {
                    LAUNCHER_CLOSED
                } else {
                    errorText(it, "Couldn't reach OneClient. Try again in a moment.")
                }
            },
        )
        ClientPlatform.runOnMain { onResult(error) }
    }

    fun cancelFulfil(request: SupportRequest) {
        fulfilJobs.remove(request.id)?.cancel()
        _requestStates.value = _requestStates.value - request.id
    }

    fun fulfil(request: SupportRequest, file: SupportFiles.PickedFile? = SupportFiles.forRequest(request.kind)): Job = PolyPlusClient.SCOPE.launch {
        if (file == null) {
            setRequestState(request.id, RequestState.Missing(SupportFiles.closestTo(request.kind)))
            return@launch
        }
        setRequestState(request.id, RequestState.Sending)
        SupportRedaction.ready()
        val pieces = file.parts.take(_limits.value.attachmentsPerMessage.coerceAtLeast(1)).ifEmpty { listOf(file) }
        pieces.firstOrNull { SupportFiles.tooBig(it, _limits.value) }?.let { big ->
            setRequestState(request.id, RequestState.Failed(SupportFiles.tooBigMessage(big.name), tooBig = true, name = big.name))
            return@launch
        }
        val gen = generation
        val ids = pieces.map { piece ->
            when (val result = SupportFiles.upload(piece)) {
                is SupportFiles.UploadResult.Done -> result.id
                is SupportFiles.UploadResult.TooBig -> return@launch setRequestState(request.id, RequestState.Failed(result.message, tooBig = true, name = piece.name, file = file))
                is SupportFiles.UploadResult.Failed -> return@launch setRequestState(request.id, RequestState.Failed(result.message, name = piece.name, file = file))
            }
        }
        val result = SupportApi.fulfilRequest(request.ticketId, request.id, SupportFulfilRequest(attachmentIds = ids))
        if (gen != generation) return@launch
        result
            .onSuccess { fulfilled ->
                val status = fulfilled?.request?.status ?: "fulfilled"
                if (status == "fulfilled") {
                    val accepted = fulfilled?.message?.attachments
                    if (accepted == null) {
                        setRequestState(request.id, RequestState.Sent(file.name, pieces.sumOf { it.sizeBytes }, file.text, pieces.size))
                    } else {
                        val unmatched = accepted.mapTo(mutableListOf()) { it.fileName }
                        val missed = pieces.filterNot { unmatched.remove(SupportFiles.uploadName(it.name)) }.map { it.name }
                        setRequestState(request.id, RequestState.Sent(file.name, accepted.sumOf { it.sizeBytes }, file.text, accepted.size, missed))
                    }
                } else {
                    setRequestState(request.id, RequestState.WrongFile(file.name))
                }
                setRequestStatus(request.id, status)
                loadTicket(request.ticketId)
            }
            .onFailure { setRequestState(request.id, RequestState.Failed(errorText(it, SupportFiles.CONNECTION_HINT), name = file.name, file = file)) }
    }.also { job ->
        fulfilJobs[request.id] = job
        job.invokeOnCompletion { fulfilJobs.remove(request.id, job) }
    }

    fun decline(request: SupportRequest): Job = PolyPlusClient.SCOPE.launch {
        SupportApi.declineRequest(request.ticketId, request.id)
            .onSuccess { setRequestStatus(request.id, "declined") }
            .onFailure { SocialErrors.emit(errorText(it, "Couldn't decline the request.")) }
    }

    fun startSpark(request: SupportRequest) {
        if (!SparkCompat.installed) {
            sparkFailed(request, "Install spark from Modrinth and restart the game, then press Start here.")
            return
        }
        if (!SparkCompat.startProfile(SPARK_SECONDS, quiet = true)) {
            sparkFailed(request, "spark couldn't start a profile. Wait for any other profile to finish, then try again.")
            return
        }
        val startedAt = System.currentTimeMillis()
        setSpark(request.id, SparkState.Running(startedAt, SPARK_SECONDS))
        ClientPlatform.runOnMain {
            runCatching {
                sparkToasts[request.id] = Notifications.builder(sparkRecordingTitle(0L), "Play like you normally do, and do what causes the lag.")
                    .icon(SPARK_ICON)
                    .position(NotificationPosition.TOP_CENTER)
                    .persistent()
                    .progress { ((System.currentTimeMillis() - startedAt) / (SPARK_SECONDS * 1000f)).coerceIn(0f, 1f) }
                    .type(NotificationType.INFO)
                    .action(NotificationAction("Cancel", onClick = { cancelSpark(request) }))
                    .send()
            }
        }
        sparkJobs[request.id] = PolyPlusClient.SCOPE.launch {
            while (System.currentTimeMillis() - startedAt < SPARK_LIMIT_MS) {
                delay(SPARK_POLL_MS)
                updateSparkToast(request.id, System.currentTimeMillis() - startedAt)
                when (val profile = SparkCompat.profile) {
                    is SparkProfile.Done -> {
                        setSpark(request.id, SparkState.Uploading)
                        SupportApi.fulfilRequest(request.ticketId, request.id, SupportFulfilRequest(sparkUrl = profile.url))
                            .onSuccess {
                                setSpark(request.id, SparkState.Done(profile.url))
                                setRequestStatus(request.id, "fulfilled")
                                loadTicket(request.ticketId)
                                sparkSent(request)
                            }
                            .onFailure { sparkFailed(request, errorText(it, "The profile finished but couldn't be sent. Try again.")) }
                        return@launch
                    }
                    is SparkProfile.Uploading -> setSpark(request.id, SparkState.Uploading)
                    is SparkProfile.Idle -> if (System.currentTimeMillis() - startedAt > SPARK_POLL_MS * 4) {
                        sparkFailed(request, "spark stopped before the profile finished. Try again.")
                        return@launch
                    }
                    is SparkProfile.Running -> Unit
                }
            }
            sparkFailed(request, "The profile took too long to finish. Try again.")
        }
    }

    fun cancelSpark(request: SupportRequest) {
        sparkJobs.remove(request.id)?.cancel()
        SparkCompat.cancelProfile()
        _spark.value = _spark.value - request.id
        dismissSparkToast(request.id)
    }

    private fun sparkRecordingTitle(elapsedMs: Long): String {
        val seconds = (elapsedMs / 1000L).coerceIn(0L, SPARK_SECONDS.toLong())
        return "Recording a spark profile · ${clock(seconds)} of ${clock(SPARK_SECONDS.toLong())}"
    }

    private fun clock(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)

    private fun updateSparkToast(requestId: String, elapsedMs: Long) {
        val toast = sparkToasts[requestId] ?: return
        val title = sparkRecordingTitle(elapsedMs)
        if (toast.title == title) return
        ClientPlatform.runOnMain { runCatching { toast.update(title, null, null, null) } }
    }

    private fun toastPosition(): NotificationPosition =
        if (ClientPlatform.inWorld() && !LobbyScene.terrainActive()) NotificationPosition.BOTTOM_RIGHT else NotificationPosition.TOP_RIGHT

    private fun dismissSparkToast(requestId: String) {
        val toast = sparkToasts.remove(requestId) ?: return
        ClientPlatform.runOnMain { runCatching { Notifications.dismiss(toast) } }
    }

    private fun sparkFailed(request: SupportRequest, text: String) {
        setSpark(request.id, SparkState.Failed(text))
        dismissSparkToast(request.id)
        if (SupportNavigation.viewing(request.ticketId) || PlayerStatusRepository.isBusy()) return
        ClientPlatform.runOnMain {
            runCatching {
                Notifications.builder("The spark profile didn't finish", text)
                    .icon(SPARK_ICON)
                    .position(NotificationPosition.TOP_CENTER)
                    .action(NotificationAction("Open ticket", onClick = { SupportNavigation.open(request.ticketId) }))
                    .action(NotificationAction("Try again", primary = true, onClick = { startSpark(request) }))
                    .send()
            }
        }
    }

    private fun sparkSent(request: SupportRequest) {
        dismissSparkToast(request.id)
        if (SupportNavigation.viewing(request.ticketId) || PlayerStatusRepository.isBusy()) return
        val ticket = summary(request.ticketId)
        val number = request.ticketNumber ?: ticket?.number
        val where = number?.let { "It's on ticket #$it." } ?: "It's on your ticket."
        val discord = if (ticket?.source == "discord") " We've told you on Discord too." else ""
        ClientPlatform.runOnMain {
            runCatching {
                Notifications.builder("Got your spark profile, thanks.", where + discord)
                    .icon(SPARK_DONE_ICON)
                    .iconTint(SPARK_DONE_TINT)
                    .position(NotificationPosition.TOP_CENTER)
                    .action(NotificationAction("Close", onClick = {}))
                    .action(NotificationAction("Open ticket", primary = true, onClick = { SupportNavigation.open(request.ticketId) }))
                    .send()
            }
        }
    }

    private fun askSpark(request: SupportRequest) {
        val ticket = summary(request.ticketId)
        val number = request.ticketNumber ?: ticket?.number
        val where = when {
            number == null -> ""
            ticket?.source == "discord" -> "For your ticket #$number on Discord. "
            else -> "For your ticket #$number. "
        }
        Notifications.builder("Support asked for a performance profile.", "${where}It records 60 seconds of your game to find what's causing the lag.")
            .icon(SPARK_ICON)
            .position(NotificationPosition.TOP_CENTER)
            .persistent()
            .action(NotificationAction("Not now", onClick = {}))
            .action(NotificationAction("Start", primary = true, onClick = { startSpark(request) }))
            .send()
    }

    private fun setSpark(requestId: String, state: SparkState) {
        _spark.value = _spark.value + (requestId to state)
    }

    private fun setRequestState(requestId: String, state: RequestState) {
        _requestStates.value = _requestStates.value + (requestId to state)
    }

    private fun setRequestStatus(requestId: String, status: String) {
        _requests.value = _requests.value.map { if (it.id == requestId) it.copy(status = status) else it }
    }

    private fun onMessage(ticketId: String, message: SupportMessage) {
        val delivered = message.idempotencyKey?.let { key -> _pending.value.firstOrNull { it.key == key } }
        message.idempotencyKey?.let { key -> _pending.value = _pending.value.filterNot { it.key == key } }
        val opened = message.idempotencyKey?.takeIf { message.fromContact }?.let { key -> takeOpening(key, ticketId) }
        if (opened != null) {
            if (opened.leftOut.isNotEmpty()) addLeftOut(ticketId, opened.leftOut)
            refreshLimits()
        }
        if (message.fromTeam) _typing.value = _typing.value - ticketId
        if (message.fromContact && message.channel == "discord" && message.attachments.isNotEmpty()) handleLeftOut(ticketId)
        addMessage(ticketId, message)
        val known = summary(ticketId)
        val viewing = SupportNavigation.viewing(ticketId)
        if (known == null) {
            refreshTickets()
        } else if (message.fromTeam && !viewing) {
            updateSummary(ticketId) { it.copy(unread = it.unread + 1) }
        }
        views[ticketId]?.value?.let(::markRead)
        if (message.fromTeam && viewing) sendRead(ticketId, message.id)
        if (delivered != null && delivered.ticketId != ticketId && SupportNavigation.viewing(delivered.ticketId)) {
            ClientPlatform.runOnMain { SupportNavigation.go(SupportRoute.Ticket(ticketId)) }
        }
        if (message.fromTeam) notifyReply(ticketId, known?.number, message)
    }

    private fun addMessage(ticketId: String, message: SupportMessage) {
        updateView(ticketId) { view ->
            if (view.messages.any { it.id == message.id }) {
                view.copy(messages = view.messages.map { if (it.id == message.id) message else it })
            } else {
                view.copy(messages = (view.messages + message).sortedBy { it.id })
            }
        }
    }

    private fun onMessageUpdated(packet: ClientboundPacket.SupportMessageUpdated) {
        updateView(packet.ticketId) { view ->
            view.copy(
                messages = view.messages.map {
                    if (it.id != packet.messageId) it else it.copy(content = packet.content ?: it.content, deleted = packet.deleted)
                },
            )
        }
    }

    private fun onTicketUpdated(packet: ClientboundPacket.SupportTicketUpdated) {
        val id = packet.ticketId
        val before = summary(id)
        val cached = views[id]?.value
        val viewing = SupportNavigation.viewing(id)
        if (before == null) {
            refreshTickets()
        } else {
            val unread = if (viewing) 0 else packet.unread
            updateSummary(id) { it.copy(status = packet.status, resolution = packet.resolution, slot = packet.slot, unread = unread) }
        }
        updateView(id) { it.copy(status = packet.status, resolution = packet.resolution, slot = packet.slot) }
        if (packet.status !in OPEN_STATUSES) refreshLimits()
        val changed = (before != null && (before.status != packet.status || before.resolution != packet.resolution)) ||
            (cached != null && (cached.status != packet.status || cached.resolution != packet.resolution))
        if (viewing || changed) loadTicket(id)
        if (viewing && packet.unread > 0) cached?.messages?.maxOfOrNull { it.id }?.let { sendRead(id, it) }
    }

    private fun onRequestAdded(packet: ClientboundPacket.SupportRequestAdded) {
        val request = packet.request.copy(ticketId = packet.request.ticketId.ifEmpty { packet.ticketId })
        _requests.value = _requests.value.filterNot { it.id == request.id } + request
        if (SupportNavigation.viewing(request.ticketId)) return
        if (!NotificationDedup.shouldNotify("support_request:${request.id}")) return
        if (PlayerStatusRepository.isBusy()) return
        val number = request.ticketNumber ?: summary(request.ticketId)?.number
        val where = number?.let { "Ticket #$it · " }.orEmpty()
        if (request.kind == "spark_profile") {
            ClientPlatform.runOnMain { runCatching { askSpark(request) } }
            return
        }
        PolyPlusClient.SCOPE.launch {
            val title = "${askerName(request)} asked for ${requestLabel(request.kind)}"
            ClientPlatform.runOnMain { runCatching { notifyRequest(request, title, where) } }
        }
    }

    private suspend fun askerName(request: SupportRequest): String {
        val messages = views[request.ticketId]?.value?.messages
            ?: SupportApi.ticket(request.ticketId).getOrNull()?.messages.orEmpty()
        val asking = messages.firstOrNull { it.id == request.messageId && it.fromTeam } ?: messages.lastOrNull { it.fromTeam }
        return asking?.authorName ?: "Support"
    }

    private fun notifyRequest(request: SupportRequest, title: String, where: String) {
        if (request.kind == "screenshot") {
            Notifications.builder(title, "${where}Pick one to send.")
                .icon(requestIcon(request.kind))
                .position(toastPosition())
                .action(NotificationAction("Open", primary = true, onClick = { SupportNavigation.open(request.ticketId) }))
                .send()
        } else {
            Notifications.builder(title, "${where}PolyPlus finds it and takes out private details.")
                .icon(requestIcon(request.kind))
                .position(toastPosition())
                .action(NotificationAction("Send", primary = true, onClick = { fulfil(request) }))
                .send()
        }
    }

    private fun onRequestUpdated(packet: ClientboundPacket.SupportRequestUpdated) {
        setRequestStatus(packet.requestId, packet.status)
    }

    private fun onRefused(packet: ClientboundPacket.SupportQueuedMessageRefused) {
        _pending.value = _pending.value.map {
            if ((it.state as? PendingState.Queued)?.queueId == packet.queueId) it.copy(state = PendingState.Failed(packet.text, refused = true), uploaded = emptyMap()) else it
        }
        val refusedOpening = synchronized(openingsLock) {
            val known = _openings.value.any { it.queueId == packet.queueId && it.failed == null }
            if (known) {
                editOpenings { list -> list.map { if (it.queueId == packet.queueId) it.copy(failed = packet.text) else it } }
            } else if (packet.ticketId == null && creating.isNotEmpty()) {
                earlyRefused[packet.queueId] = packet.text
            }
            known
        }
        if (refusedOpening) refreshLimits()
    }

    private fun onTyping(ticketId: String) {
        _typing.value = _typing.value + (ticketId to System.currentTimeMillis() + TYPING_MS)
    }

    fun isTyping(ticketId: String, now: Long = System.currentTimeMillis()): Boolean = (_typing.value[ticketId] ?: 0L) > now

    private fun upsertTestBuild(ticketId: String, build: SupportTestBuild) {
        val flow = testBuilds.getOrPut(ticketId) { MutableStateFlow(emptyList()) }
        flow.value = if (flow.value.any { it.id == build.id }) flow.value.map { if (it.id == build.id) build else it } else flow.value + build
    }

    private fun notifyReply(ticketId: String, number: Long?, message: SupportMessage) {
        val messageId = message.id
        if (SupportNavigation.viewing(ticketId)) return
        if (!NotificationDedup.shouldNotify("support_message:$messageId")) return
        val key = notifiedKey(ticketId)
        if ((notified[key] ?: 0L) >= messageId) return
        notified[key] = messageId
        saveNotified()
        if (PlayerStatusRepository.isBusy()) return
        val title = number?.let { "Support replied to ticket #$it" } ?: "Support replied to your ticket"
        ClientPlatform.runOnMain {
            runCatching {
                Notifications.builder(title, replyPreview(message))
                    .icon(HELP_ICON)
                    .position(toastPosition())
                    .action(NotificationAction("Open", primary = true, onClick = { SupportNavigation.open(ticketId) }))
                    .send()
            }
        }
    }

    private fun previewCut(head: String): String {
        val clause = maxOf(head.lastIndexOf(". "), head.lastIndexOf(", "), head.lastIndexOf("; "))
        val cut = if (clause >= PREVIEW_CHARS / 2) head.substring(0, clause) else head.substringBeforeLast(' ')
        return cut.trimEnd(',', ';', ':', '.', ' ')
    }

    private fun replyPreview(message: SupportMessage): String {
        val author = when (message.authorKind) {
            "staff" -> "${message.authorName ?: "Polyfrost team"} · Polyfrost team"
            "auto" -> message.authorName ?: "Polyfrost Support"
            else -> message.authorName ?: "Support"
        }
        val text = message.content.orEmpty().replace(Regex("""\*\*|__|`"""), "").replace(Regex("""\s+"""), " ").trim()
        val body = if (text.length > PREVIEW_CHARS) previewCut(text.take(PREVIEW_CHARS + 1)) + "…" else text
        return if (body.isEmpty()) author else "$author: $body"
    }

    private suspend fun notifyUnreadOnConnect() {
        val unread = SupportApi.tickets(unread = true).getOrNull()?.items.orEmpty().filter { it.unread > 0 }
        for (ticket in unread) {
            val view = SupportApi.ticket(ticket.id).getOrNull() ?: continue
            val last = latestUnreadReply(view) ?: continue
            notifyReply(ticket.id, ticket.number, last)
        }
    }

    private fun latestUnreadReply(view: SupportTicketView): SupportMessage? {
        if (view.unread <= 0L) return null
        return view.messages
            .filter { !it.fromContact && !it.deleted }
            .sortedBy { it.id }
            .takeLast(view.unread.coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
            .lastOrNull { it.fromTeam }
    }

    private fun openTicketFromProperty() {
        val id = openTicketId ?: return
        val forAccount = account
        if (forAccount != null && forAccount == openTicketRefusedFor) return
        openTicketTried = true
        val gen = generation
        PolyPlusClient.SCOPE.launch {
            val result = SupportApi.ticket(id)
            if (gen != generation || openTicketId != id) return@launch
            result
                .onSuccess { view ->
                    openTicketId = null
                    openTicketRefusedFor = null
                    views.getOrPut(id) { MutableStateFlow(null) }.value = view
                    _launchTicket.value = null
                    SupportNavigation.open(id)
                }
                .onFailure { error ->
                    if ((error as? SupportApiException)?.status == HttpStatusCode.NotFound.value) {
                        openTicketRefusedFor = forAccount
                        _launchTicket.value = LaunchTicket.Failed
                    } else {
                        _launchTicket.value = LaunchTicket.Unreachable
                    }
                    SupportNavigation.go(SupportRoute.Home)
                    SupportNavigation.open()
                }
        }
    }

    private fun watchOpenTicketProperty() {
        val id = System.getProperty(OPEN_TICKET_PROPERTY)?.trim()?.takeIf { it.isNotEmpty() } ?: return
        openTicketId = id
        _launchTicket.value = LaunchTicket.Opening
        PolyPlusClient.SCOPE.launch {
            delay(OPEN_TICKET_WAIT_MS)
            if (openTicketTried) return@launch
            _launchTicket.value = null
            ClientPlatform.runOnMain {
                runCatching {
                    Notifications.builder("PolyPlus", "Couldn't open support ticket $id yet. It opens once you're signed in to PolyPlus.").send()
                }
            }
        }
    }

    private fun notifiedKey(ticketId: String): String = "${ChatIdentity.localId()}:$ticketId"

    private fun loadNotified(): MutableMap<String, Long> = runCatching {
        val file = notifiedFile.takeIf { it.isFile } ?: return@runCatching ConcurrentHashMap<String, Long>()
        ConcurrentHashMap(PolyPlusClient.JSON.decodeFromString(MapSerializer(String.serializer(), Long.serializer()), file.readText()))
    }.getOrElse { ConcurrentHashMap() }

    private fun saveNotified() {
        val snapshot = HashMap(notified)
        PolyPlusClient.SCOPE.launch(Dispatchers.IO) {
            runCatching {
                val file = notifiedFile
                file.parentFile?.mkdirs()
                file.writeText(PolyPlusClient.JSON.encodeToString(MapSerializer(String.serializer(), Long.serializer()), snapshot))
            }.onFailure { LOGGER.debug("Couldn't save support notification state", it) }
        }
    }

    private fun requestIcon(kind: String): String = SOCIAL_ASSETS + when (kind) {
        "launcher_log" -> "folder.svg"
        "mod_list" -> "list.svg"
        "screenshot" -> "image-01.svg"
        else -> "file-04.svg"
    }

    fun requestLabel(kind: String): String = when (kind) {
        "latest_log" -> "your latest log"
        "crash_report" -> "your crash report"
        "launcher_log" -> "your launcher logs"
        "hs_err" -> "the Java crash file"
        "spark_profile" -> "a performance profile"
        "screenshot" -> "a screenshot"
        "mod_list" -> "your mod list"
        else -> "a file"
    }

    fun language(): String = runCatching {
        //? if > 1.8.9 {
        Minecraft.getInstance().languageManager.selected
        //?} else {
        /*Minecraft.getInstance().getLanguageManager().getLanguage().getCode()
        *///?}
    }.getOrDefault("en_us").substringBefore('_').lowercase()

    fun errorText(error: Throwable, fallback: String): String {
        val api = error as? SupportApiException ?: return fallback
        if (api.code == "queue_full") {
            val retry = api.retryAfter
            return when {
                retry == null -> api.playerMessage ?: "Too many messages are waiting to send. Try again in a few minutes."
                retry < 90 -> "Too many messages are waiting to send. Try again in a minute."
                else -> "Too many messages are waiting to send. Try again in ${(retry + 59) / 60} minutes."
            }
        }
        return api.playerMessage ?: fallback
    }

    fun parseTime(value: String?): Long? = value?.takeIf { it.isNotBlank() }?.let { runCatching { Instant.parse(it).toEpochMilli() }.getOrNull() }
}
