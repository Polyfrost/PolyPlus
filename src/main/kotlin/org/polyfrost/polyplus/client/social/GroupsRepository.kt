package org.polyfrost.polyplus.client.social

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.notifications.v1.Notification
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.oneconfig.api.notifications.v1.NotificationsManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.emoji.EmojiRegistry
import org.polyfrost.polyplus.client.network.http.CursorPage
import org.polyfrost.polyplus.client.network.http.GroupsApi
import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.respectingRateLimit
import org.polyfrost.polyplus.client.gui.EditWindow
import org.polyfrost.polyplus.client.network.http.responses.GroupAddsFrom
import org.polyfrost.polyplus.client.network.http.responses.GroupKind
import org.polyfrost.polyplus.client.network.http.responses.GroupLastMessage
import org.polyfrost.polyplus.client.network.http.responses.GroupMessage
import org.polyfrost.polyplus.client.network.http.responses.GroupMessageSessionInvite
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.http.responses.MessageDeletedBy
import org.polyfrost.polyplus.client.network.http.responses.MuteDuration
import org.polyfrost.polyplus.client.network.http.responses.RefusedGroupAdd
import org.polyfrost.polyplus.client.network.http.socialFailure
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.events.WebSocketMessage
import androidx.compose.runtime.mutableStateMapOf
import java.time.Duration
import java.time.Instant
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private class ViewCounts {
    private val counts = ConcurrentHashMap<Int, Int>()

    fun add(id: Int) {
        counts.merge(id, 1, Int::plus)
    }

    fun remove(id: Int) {
        counts.computeIfPresent(id) { _, count -> (count - 1).takeIf { it > 0 } }
    }

    operator fun contains(id: Int): Boolean = counts.containsKey(id)
}

object GroupsRepository {
    private val LOGGER = LogManager.getLogger()

    val groupsPaging = PagedList<GroupSummary, Int>("chats", { it.id }, ::fetchGroups)
    val groups = groupsPaging.items

    private val messagesByGroup = ConcurrentHashMap<Int, MutableStateFlow<List<GroupMessage>>>()
    private const val MAX_CACHED_MESSAGES = 200
    private const val DEFAULT_MESSAGE_PAGE = 50L
    private val DELETED_REPORTABLE = Duration.ofDays(30)

    private val _historyStarts = MutableStateFlow<Set<Int>>(emptySet())
    val historyStarts: StateFlow<Set<Int>> = _historyStarts

    private const val PENDING_ID_BASE = Long.MAX_VALUE - 1_000_000L
    private val pendingIdCounter = AtomicLong(0)

    private const val MAX_TRACKED_TOASTS = 50

    private val shownConversations = ViewCounts()
    private val readingConversations = ViewCounts()
    private val messageToasts = ConcurrentHashMap<Int, CopyOnWriteArrayList<Notification>>()

    private val readThrough = ConcurrentHashMap<Int, Long>()
    private val readFence = ConcurrentHashMap<Int, Long>()
    private val refreshTicket = AtomicLong(0)
    private val knownMutes = ConcurrentHashMap<Int, Instant>()
    private val muteTimers = ConcurrentHashMap<Int, Pair<String, Job>>()

    private const val MARK_READ_BASE_BACKOFF_MS = 2_000L
    private const val MARK_READ_MAX_BACKOFF_MS = 60_000L
    private val markReadFailures = ConcurrentHashMap<Int, Int>()
    private val markReadRetryAt = ConcurrentHashMap<Int, Long>()
    private val markReadPending = ConcurrentHashMap<Int, Long>()

    private const val TOO_FAST_WAIT_MS = 10_000L
    private const val MILLIS_PER_SECOND = 1_000L

    private val _failedSends = MutableStateFlow<Set<Long>>(emptySet())
    val failedSends: StateFlow<Set<Long>> = _failedSends
    private val sendKeys = ConcurrentHashMap<Long, String>()

    private val _tooFast = MutableStateFlow<Map<Int, TooFast>>(emptyMap())
    val tooFast: StateFlow<Map<Int, TooFast>> = _tooFast

    private val _heldDrafts = MutableStateFlow<Map<Int, String>>(emptyMap())
    val heldDrafts: StateFlow<Map<Int, String>> = _heldDrafts

    private val drafts = mutableStateMapOf<Int, String>()

    @Volatile
    private var draftsAccount: String? = null

    private val _actionErrors = MutableStateFlow<Map<Int, String>>(emptyMap())
    val actionErrors: StateFlow<Map<Int, String>> = _actionErrors

    class TooFast(val until: Long)

    sealed interface GroupNote {
        val at: Instant

        data class OwnerChanged(val key: String, override val at: Instant, val owner: String, val previous: String? = null) : GroupNote

        data class NotAdded(override val at: Instant, val refused: List<RefusedGroupAdd>) : GroupNote

        data class MemberLeft(override val at: Instant, val player: String, val removedBy: String? = null) : GroupNote
    }

    private const val NOT_ADDED_MERGE_MS = 10_000L
    private const val OWNER_LEFT_MATCH_MS = 10_000L
    private const val MAX_GROUP_REFRESH_PAGES = 10

    private val _notes = MutableStateFlow<Map<Int, List<GroupNote>>>(emptyMap())
    val notes: StateFlow<Map<Int, List<GroupNote>>> = _notes

    fun isPending(messageId: Long): Boolean = messageId >= PENDING_ID_BASE

    fun earlyInitialize() {
        PolyPlusClient.SCOPE.launch {
            groups.map { list -> list.map { it.id to it.mutedUntil } }.distinctUntilChanged().collect { watchMuteExpiry() }
        }
        eventHandler<WebSocketMessage> { event ->
            when (val packet = event.packet) {
                is ClientboundPacket.GroupMessageReceived -> onMessageReceived(packet)
                is ClientboundPacket.GroupMessageEdited -> onMessageEdited(packet)
                is ClientboundPacket.GroupMessageDeleted -> onMessageDeleted(packet)
                is ClientboundPacket.GroupUnreadChanged -> onUnreadChanged(packet)
                is ClientboundPacket.GroupOwnerChanged -> onOwnerChanged(packet)
                is ClientboundPacket.GroupMemberLeft -> onMemberLeft(packet)
                is ClientboundPacket.GroupMuteChanged -> applyMute(packet.groupId, packet.mutedUntil)
                else -> Unit
            }
        }
    }

    /** Flow of loaded messages for a group. Empty until [loadMessages] has been called at least once. */
    fun messagesFlow(groupId: Int): StateFlow<List<GroupMessage>> =
        // no asStateFlow() wrapper: a fresh instance per call makes collectAsState resubscribe on every
        // recomposition, briefly dropping the subscription appendOrReplace uses to detect an open conversation
        messagesByGroup.getOrPut(groupId) { MutableStateFlow(emptyList()) }

    fun refreshGroups(): Job = groupsPaging.refresh()

    fun onConnected(): Job {
        knownMutes.clear()
        return refreshGroups()
    }

    fun syncGroups(): Job = groupsPaging.syncHead()

    private suspend fun fetchGroups(cursor: String?): Result<CursorPage<GroupSummary>> {
        // conversations cached after the request started may be missing from its (then stale) response, so they're kept
        val cached = messagesByGroup.keys.toSet()
        val ticket = refreshTicket.incrementAndGet()
        return GroupsApi.listPage(cursor).map { page ->
            if (cursor == null && page.cursor == null) messagesByGroup.keys.removeAll(cached - page.items.mapTo(HashSet()) { it.id })
            page.copy(items = page.items.map { if (it.hasUnread && ticket <= (readFence[it.id] ?: 0L)) it.copy(unread = false, unreadCount = it.unreadCount?.let { 0 }) else it })
        }
    }

    fun reset() {
        messagesByGroup.clear()
        _historyStarts.value = emptySet()
        _failedSends.value = emptySet()
        sendKeys.clear()
        _tooFast.value = emptyMap()
        _heldDrafts.value = emptyMap()
        drafts.clear()
        _actionErrors.value = emptyMap()
        _notes.value = emptyMap()
        readThrough.clear()
        readFence.clear()
        knownMutes.clear()
        markReadFailures.clear()
        markReadRetryAt.clear()
        markReadPending.clear()
        messageToasts.keys.toList().forEach(::clearMessageToasts)
        groupsPaging.clear()
        refreshGroups()
    }

    fun openDirectMessage(player: String, onResult: (Result<GroupSummary>) -> Unit = {}) = PolyPlusClient.SCOPE.launch {
        val result = GroupsApi.openDirectMessage(player)
        result.onSuccess { summary -> upsertGroup(summary) }
            .onFailure {
                LOGGER.error("Failed to open DM with $player", it)
                emitRefusal("Couldn't open that conversation", it)
            }
        onResult(result)
    }

    fun createGroup(name: String, members: List<String>, onResult: (Result<GroupSummary>) -> Unit = {}) = PolyPlusClient.SCOPE.launch {
        val result = GroupsApi.createGroup(name, members)
        result.onSuccess { created ->
            upsertGroup(created.group)
            if (created.refused.isNotEmpty()) addNote(created.group.id, GroupNote.NotAdded(Instant.now(), created.refused))
        }
            .onFailure {
                LOGGER.error("Failed to create group $name", it)
                emitRefusal("Couldn't create group", it)
            }
        onResult(result.map { it.group })
    }

    fun addMember(groupId: Int, player: String, onResult: (Boolean) -> Unit = {}) = PolyPlusClient.SCOPE.launch {
        val result = GroupsApi.addMember(groupId, player)
        result.onSuccess {
            groupsPaging.update { list ->
                list.map { if (it.id == groupId && it.members.none { member -> PartyRepository.samePlayer(member, player) }) it.copy(members = it.members + player) else it }
            }
        }
            .onFailure {
                LOGGER.error("Failed to add $player to group $groupId", it)
                val failure = it.socialFailure()
                if (SocialFailure.isGroupAddsClosed(failure)) notAdded(groupId, RefusedGroupAdd(failure.player ?: player, failure.groupAddsFrom ?: GroupAddsFrom.Nobody, failure.message.orEmpty()))
                else emitRefusal("Couldn't add member", it)
            }
        onResult(result.isSuccess)
    }

    private fun emitRefusal(fallback: String, error: Throwable) {
        val failure = error.socialFailure()
        if (SocialFailure.isGroupAddsClosed(failure)) {
            val player = failure.player
            val from = failure.groupAddsFrom
            val text = if (player != null && from != null) groupAddsRefusal(PlayerNamesRepository.nameOr(player), from) else failure.message
            SocialErrors.emit(text ?: fallback)
            return
        }
        val message = failure.message?.takeIf { SocialFailure.isBlocked(failure) }
        if (message != null) SocialErrors.emit(message) else SocialErrors.emit(fallback, error)
    }

    private fun addNote(groupId: Int, note: GroupNote) {
        _notes.update { notes -> notes + (groupId to notes[groupId].orEmpty() + note) }
    }

    private fun notAdded(groupId: Int, refused: RefusedGroupAdd) {
        val now = Instant.now()
        _notes.update { notes ->
            val current = notes[groupId].orEmpty()
            val last = current.lastOrNull() as? GroupNote.NotAdded
            val merged = if (last != null && Duration.between(last.at, now).toMillis() < NOT_ADDED_MERGE_MS) {
                current.dropLast(1) + last.copy(refused = last.refused.filterNot { it.player == refused.player } + refused)
            } else {
                current + GroupNote.NotAdded(now, listOf(refused))
            }
            notes + (groupId to merged)
        }
    }

    fun groupAddsRefusal(name: String, from: GroupAddsFrom): String = when (from) {
        GroupAddsFrom.Friends -> "$name only lets friends add them to group chats."
        GroupAddsFrom.FriendsOfFriends -> "$name only lets friends and friends of friends add them to group chats."
        GroupAddsFrom.Nobody -> "$name doesn't let people add them to group chats."
    }

    fun leaveAndBlock(groupId: Int, player: String) = PolyPlusClient.SCOPE.launch {
        val self = ChatIdentity.selfId()
        GroupsApi.removeMember(groupId, self)
            .onSuccess { groupsPaging.removeIf { it.id == groupId } }
            .onFailure {
                LOGGER.error("Failed to leave group $groupId", it)
                SocialErrors.emit("Couldn't leave the group", it)
                return@launch
            }
        FriendsRepository.blockNow(player).onFailure { SocialErrors.emit("Couldn't block player", it) }
    }

    fun makeOwner(groupId: Int, player: String, onLeft: () -> Unit) = PolyPlusClient.SCOPE.launch {
        GroupsApi.setOwner(groupId, player)
            .onSuccess { setOwner(groupId, player) }
            .onFailure {
                LOGGER.error("Failed to make $player the owner of group $groupId", it)
                val failure = it.socialFailure()
                when {
                    SocialFailure.isNotMember(failure) -> ClientPlatform.runOnMain(onLeft)
                    SocialFailure.isAccountUnavailable(failure) -> SocialErrors.emit("This player can't be the group owner.")
                    else -> SocialErrors.emit(failure.message?.takeIf { SocialFailure.isForbidden(failure) } ?: "Couldn't change the group owner")
                }
            }
    }

    private fun setOwner(groupId: Int, owner: String) {
        groupsPaging.update { list -> list.map { if (it.id == groupId && it.owner != owner) it.copy(owner = owner) else it } }
    }

    private fun onOwnerChanged(packet: ClientboundPacket.GroupOwnerChanged) {
        setOwner(packet.groupId, packet.owner)
        val key = "owner:${packet.owner}:${packet.previous}"
        val line = GroupNote.OwnerChanged(key, Instant.now(), packet.owner, packet.previous)
        _notes.update { notes ->
            val current = notes[packet.groupId].orEmpty()
            if ((current.lastOrNull() as? GroupNote.OwnerChanged)?.key == key) notes else notes + (packet.groupId to current + line)
        }
        val previous = packet.previous ?: return
        PolyPlusClient.SCOPE.launch {
            val group = refreshGroup(packet.groupId) ?: return@launch
            if (group.members.any { PartyRepository.samePlayer(it, previous) }) return@launch
            _notes.update { notes ->
                val current = notes[packet.groupId].orEmpty()
                ownerLeft(current, line, previous)?.let { notes + (packet.groupId to it) } ?: notes
            }
        }
    }

    private fun ownerLeft(current: List<GroupNote>, line: GroupNote.OwnerChanged, player: String, removedBy: String? = null): List<GroupNote>? {
        val at = current.indexOf(line)
        if (at < 0) return null
        val existing = current.indexOfFirst { it is GroupNote.MemberLeft && it.at == line.at }
        if (existing >= 0) {
            if (removedBy == null) return null
            return current.toMutableList().also { it[existing] = GroupNote.MemberLeft(line.at, player, removedBy) }
        }
        return current.take(at) + GroupNote.MemberLeft(line.at, player, removedBy) + current.drop(at)
    }

    private suspend fun refreshGroup(groupId: Int): GroupSummary? {
        val pages = if (groups.value.any { it.id == groupId }) MAX_GROUP_REFRESH_PAGES else 1
        var cursor: String? = null
        repeat(pages) {
            val page = respectingRateLimit { GroupsApi.listPage(cursor) }.getOrElse {
                LOGGER.error("Failed to refresh group $groupId", it)
                return null
            }
            val fresh = page.items.firstOrNull { it.id == groupId }
            if (fresh != null) {
                groupsPaging.update { list -> list.map { if (it.id == groupId) it.copy(members = fresh.members, owner = fresh.owner) else it } }
                return fresh
            }
            cursor = page.cursor ?: return null
        }
        return null
    }

    fun mute(groupId: Int, duration: MuteDuration) = PolyPlusClient.SCOPE.launch {
        GroupsApi.mute(groupId, duration)
            .onSuccess { applyMute(groupId, it.mutedUntil) }
            .onFailure {
                LOGGER.error("Failed to mute group $groupId", it)
                SocialErrors.emit("Couldn't mute this chat", it)
            }
    }

    fun unmute(groupId: Int) = PolyPlusClient.SCOPE.launch {
        GroupsApi.unmute(groupId)
            .onSuccess { applyMute(groupId, null) }
            .onFailure {
                LOGGER.error("Failed to unmute group $groupId", it)
                SocialErrors.emit("Couldn't unmute this chat", it)
            }
    }

    fun isMuted(groupId: Int): Boolean {
        val summary = groups.value.firstOrNull { it.id == groupId } ?: return knownMutes[groupId]?.isAfter(Instant.now()) == true
        return summary.muted
    }

    private fun applyMute(groupId: Int, mutedUntil: String?) {
        val until = mutedUntil?.let { runCatching { Instant.parse(it) }.getOrNull() }
        if (until == null) knownMutes.remove(groupId) else knownMutes[groupId] = until
        groupsPaging.update { list -> list.map { if (it.id == groupId && it.mutedUntil != mutedUntil) it.copy(mutedUntil = mutedUntil) else it } }
    }

    private fun watchMuteExpiry() {
        val timed = groups.value.filter { it.mutedUntil != null && it.mutedUntilInstant != null && !it.mutedForever }.associateBy { it.id }
        muteTimers.keys.filter { timed[it]?.mutedUntil != muteTimers[it]?.first }.forEach { muteTimers.remove(it)?.second?.cancel() }
        timed.values.forEach { summary ->
            val mutedUntil = summary.mutedUntil ?: return@forEach
            val until = summary.mutedUntilInstant ?: return@forEach
            if (muteTimers.containsKey(summary.id)) return@forEach
            val timer = PolyPlusClient.SCOPE.launch {
                delay(Duration.between(Instant.now(), until).toMillis().coerceAtLeast(0))
                muteTimers.computeIfPresent(summary.id) { _, entry -> entry.takeIf { it.first != mutedUntil } }
                groupsPaging.update { list -> list.map { if (it.id == summary.id && it.mutedUntil == mutedUntil) it.copy(mutedUntil = null) else it } }
            }
            muteTimers.put(summary.id, mutedUntil to timer)?.second?.cancel()
        }
    }

    fun removeMember(groupId: Int, player: String) = PolyPlusClient.SCOPE.launch {
        GroupsApi.removeMember(groupId, player).onSuccess { dropMember(groupId, player) }
            .onFailure {
                LOGGER.error("Failed to remove $player from group $groupId", it)
                SocialErrors.emit("Couldn't remove member", it)
            }
    }

    private fun dropMember(groupId: Int, player: String) {
        if (PartyRepository.samePlayer(player, ChatIdentity.selfId())) {
            groupsPaging.removeIf { it.id == groupId }
            return
        }
        groupsPaging.update { list ->
            list.map { group ->
                if (group.id == groupId && group.members.any { PartyRepository.samePlayer(it, player) }) {
                    group.copy(members = group.members.filterNot { PartyRepository.samePlayer(it, player) })
                } else {
                    group
                }
            }
        }
    }

    private fun onMemberLeft(packet: ClientboundPacket.GroupMemberLeft) {
        dropMember(packet.groupId, packet.player)
        if (PartyRepository.samePlayer(packet.player, ChatIdentity.selfId())) return
        val now = Instant.now()
        _notes.update { notes ->
            val current = notes[packet.groupId].orEmpty()
            val handOff = current.lastOrNull {
                it is GroupNote.OwnerChanged &&
                    it.previous?.let { previous -> PartyRepository.samePlayer(previous, packet.player) } == true &&
                    Duration.between(it.at, now).toMillis() < OWNER_LEFT_MATCH_MS
            } as? GroupNote.OwnerChanged
            val next = if (handOff == null) {
                current + GroupNote.MemberLeft(now, packet.player, packet.removedBy)
            } else {
                ownerLeft(current, handOff, packet.player, packet.removedBy) ?: current
            }
            notes + (packet.groupId to next)
        }
    }

    fun loadMessages(groupId: Int, before: Long? = null, limit: Long? = null) = PolyPlusClient.SCOPE.launch {
        GroupsApi.history(groupId, before, limit)
            .onSuccess { history ->
                EditWindow.seconds = history.editWindowSecs
                val page = history.messages
                val flow = messagesByGroup.getOrPut(groupId) { MutableStateFlow(emptyList()) }
                flow.value = if (before == null) {
                    page.sortedBy { it.id } + flow.value.filter { isPending(it.id) }
                } else {
                    (page + flow.value).distinctBy { it.id }.sortedBy { it.id }
                }
                if (page.size < (limit ?: DEFAULT_MESSAGE_PAGE)) {
                    _historyStarts.value += groupId
                } else if (before == null) {
                    _historyStarts.value -= groupId
                }
            }
            .onFailure { LOGGER.error("Failed to load messages for group $groupId", it) }
    }

    fun sendMessage(groupId: Int, content: String, idempotencyKey: String? = null) = PolyPlusClient.SCOPE.launch {
        val selfId = ChatIdentity.selfId()
        val tempId = PENDING_ID_BASE + pendingIdCounter.getAndIncrement()
        _tooFast.value -= groupId
        appendOrReplace(
            groupId,
            GroupMessage(id = tempId, sender = selfId, content = content, sentAt = Instant.now().toString(), editedAt = null),
        )
        deliver(groupId, tempId, content, idempotencyKey ?: UUID.randomUUID().toString())
    }

    private suspend fun deliver(groupId: Int, tempId: Long, content: String, key: String) {
        GroupsApi.sendMessage(groupId, content, key)
            .onSuccess { message ->
                sendKeys.remove(tempId)
                removeMessage(groupId, tempId)
                appendOrReplace(groupId, message)
            }
            .onFailure {
                LOGGER.error("Failed to send message to group $groupId", it)
                val failure = it.socialFailure()
                if (SocialFailure.isRateLimited(failure)) {
                    sendKeys.remove(tempId)
                    removeMessage(groupId, tempId)
                    holdTooFast(groupId, content, failure.retryAfterSeconds)
                } else {
                    sendKeys[tempId] = key
                    _failedSends.value += tempId
                    directRefused(groupId, failure)
                }
            }
    }

    private fun directRefused(groupId: Int, failure: SocialFailure) {
        if (!SocialFailure.isDirectRefusal(failure)) return
        val unavailable = SocialFailure.isAccountUnavailable(failure)
        val group = groups.value.firstOrNull { it.id == groupId && it.kind == GroupKind.Dm } ?: return
        if (unavailable) {
            groupsPaging.update { list -> list.map { if (it.id == groupId) it.copy(peerUnavailable = true) else it } }
            return
        }
        group.members.firstOrNull { !PartyRepository.samePlayer(it, ChatIdentity.selfId()) }?.let(FriendsRepository::friendshipEnded)
    }

    private fun holdTooFast(groupId: Int, content: String, retryAfterSeconds: Long?) {
        val wait = retryAfterSeconds?.let { it * MILLIS_PER_SECOND } ?: TOO_FAST_WAIT_MS
        val held = TooFast(System.currentTimeMillis() + wait)
        _tooFast.value += groupId to held
        holdDraft(groupId, content)
        PolyPlusClient.SCOPE.launch {
            delay(wait)
            if (_tooFast.value[groupId] === held) _tooFast.value -= groupId
        }
    }

    fun retrySend(groupId: Int, messageId: Long) = PolyPlusClient.SCOPE.launch {
        if (messageId !in _failedSends.value) return@launch
        val message = messagesByGroup[groupId]?.value?.firstOrNull { it.id == messageId } ?: return@launch
        _failedSends.value -= messageId
        deliver(groupId, messageId, message.content, sendKeys[messageId] ?: UUID.randomUUID().toString())
    }

    fun discardFailedSend(groupId: Int, messageId: Long) {
        _failedSends.value -= messageId
        sendKeys.remove(messageId)
        removeMessage(groupId, messageId)
    }

    fun holdDraft(groupId: Int, content: String) {
        draftsAccount = ChatIdentity.localId()
        _heldDrafts.update { held -> held + (groupId to (held[groupId]?.let { "$it\n$content" } ?: content)) }
    }

    fun draft(groupId: Int): String = drafts[groupId].orEmpty()

    fun setDraft(groupId: Int, text: String) {
        draftsAccount = ChatIdentity.localId()
        if (text.isEmpty()) drafts.remove(groupId) else drafts[groupId] = text
    }

    fun updateHeldDraft(groupId: Int, text: String) {
        _heldDrafts.update { drafts ->
            when {
                groupId !in drafts -> drafts
                text.isBlank() -> drafts - groupId
                else -> drafts + (groupId to text)
            }
        }
    }

    fun accountRefreshed() {
        val owner = draftsAccount ?: return
        if (owner == ChatIdentity.localId()) return
        draftsAccount = null
        _heldDrafts.value = emptyMap()
        drafts.clear()
    }

    fun clearActionError(groupId: Int) {
        _actionErrors.value -= groupId
    }

    fun actionFailed(groupId: Int, text: String) {
        _actionErrors.value += groupId to text
    }

    fun editMessage(groupId: Int, messageId: Long, content: String, onResult: (Result<GroupMessage>) -> Unit = {}) = PolyPlusClient.SCOPE.launch {
        val result = GroupsApi.editMessage(groupId, messageId, content)
        result.onSuccess { message ->
            clearActionError(groupId)
            replaceMessage(groupId, message)
        }
            .onFailure {
                LOGGER.error("Failed to edit message $messageId in group $groupId", it)
                directRefused(groupId, it.socialFailure())
            }
        onResult(result)
    }

    fun deleteMessage(groupId: Int, messageId: Long, deletedBy: MessageDeletedBy = MessageDeletedBy.Sender) = PolyPlusClient.SCOPE.launch {
        GroupsApi.deleteMessage(groupId, messageId)
            .onSuccess {
                clearActionError(groupId)
                markDeleted(groupId, messageId, deletedBy)
            }
            .onFailure {
                if (SocialFailure.isUnavailable(it.socialFailure())) {
                    clearActionError(groupId)
                    markDeleted(groupId, messageId, deletedBy)
                    return@onFailure
                }
                LOGGER.error("Failed to delete message $messageId in group $groupId", it)
                actionFailed(groupId, "Couldn't delete the message. Try again.")
            }
    }

    fun recentMessagesFrom(messages: List<GroupMessage>, player: String, limit: Int): List<GroupMessage> =
        messages.filter { !isPending(it.id) && stillReportable(it) && it.sessionInvite == null && PartyRepository.samePlayer(it.sender, player) }
            .takeLast(limit)

    private fun stillReportable(message: GroupMessage): Boolean {
        val deletedAt = message.deletedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return true
        return Instant.now().isBefore(deletedAt.plus(DELETED_REPORTABLE))
    }

    suspend fun reportHistory(groupId: Int): List<GroupMessage> =
        GroupsApi.messages(groupId).getOrElse {
            LOGGER.warn("Failed to load messages to report in group $groupId", it)
            emptyList()
        }

    suspend fun findDirectMessage(player: String): Int? {
        val dm = { group: GroupSummary -> group.kind == GroupKind.Dm && group.members.any { PartyRepository.samePlayer(it, player) } }
        groups.value.firstOrNull(dm)?.let { return it.id }
        var cursor: String? = null
        do {
            val page = respectingRateLimit { GroupsApi.listPage(cursor) }.getOrElse {
                LOGGER.warn("Failed to look up the DM with $player", it)
                return null
            }
            page.items.firstOrNull(dm)?.let { return it.id }
            cursor = page.cursor
        } while (cursor != null)
        return null
    }

    private fun replaceMessage(groupId: Int, message: GroupMessage) {
        val flow = messagesByGroup[groupId]
        if (flow == null || flow.value.none { it.id == message.id }) {
            appendOrReplace(groupId, message)
            return
        }
        flow.value = flow.value.map { if (it.id == message.id) message else it }
        refreshPreview(groupId, message.id)
    }

    private fun markDeleted(groupId: Int, messageId: Long, deletedBy: MessageDeletedBy) {
        messagesByGroup[groupId]?.let { flow ->
            val now = Instant.now().toString()
            flow.value = flow.value.map { message ->
                if (message.id != messageId || message.deleted) message else message.copy(content = "", deletedAt = now, deletedBy = deletedBy)
            }
        }
        refreshPreview(groupId, messageId)
    }

    private fun refreshPreview(groupId: Int, messageId: Long) {
        val summary = groups.value.firstOrNull { it.id == groupId } ?: return
        if (summary.lastMessage == null) return
        val cached = messagesByGroup[groupId]?.value.orEmpty().filterNot { isPending(it.id) }
        val newest = cached.lastOrNull { !it.deleted }
        if (cached.none { it.id == messageId } || newest == null) {
            fetchPreview(groupId, summary.lastMessage)
            return
        }
        if (newest.id > messageId) return
        val last = GroupLastMessage(content = newest.content, sender = newest.sender, sentAt = newest.sentAt)
        if (summary.lastMessage == last) return
        groupsPaging.update { list -> list.map { if (it.id == groupId) it.copy(lastMessage = last) else it } }
    }

    private fun fetchPreview(groupId: Int, shown: GroupLastMessage?) = PolyPlusClient.SCOPE.launch {
        val page = GroupsApi.messages(groupId).getOrElse {
            LOGGER.warn("Failed to refresh the preview of group $groupId", it)
            syncGroups()
            return@launch
        }
        val newest = page.filter { !it.deleted }.maxByOrNull { it.id }
        if (newest == null && page.size >= DEFAULT_MESSAGE_PAGE) {
            syncGroups()
            return@launch
        }
        val last = newest?.let { GroupLastMessage(content = it.content, sender = it.sender, sentAt = it.sentAt) }
        groupsPaging.update { list -> list.map { if (it.id == groupId && it.lastMessage == shown) it.copy(lastMessage = last) else it } }
    }

    fun conversationShown(groupId: Int) = shownConversations.add(groupId)

    fun conversationHidden(groupId: Int) = shownConversations.remove(groupId)

    fun readingStarted(groupId: Int) = readingConversations.add(groupId)

    fun readingStopped(groupId: Int) = readingConversations.remove(groupId)

    fun newestMessage(groupId: Int): GroupMessage? = messagesByGroup[groupId]?.value?.lastOrNull { !isPending(it.id) }

    fun markRead(groupId: Int, messageId: Long, onResult: (Boolean) -> Unit = {}) {
        if (isPending(messageId)) {
            onResult(false)
            return
        }
        clearMessageToasts(groupId)
        if (System.currentTimeMillis() < (markReadRetryAt[groupId] ?: 0L)) {
            markReadPending.merge(groupId, messageId) { a, b -> maxOf(a, b) }
            onResult(false)
            return
        }
        val reported = readThrough[groupId]
        val unread = groups.value.any { it.id == groupId && it.hasUnread }
        if (!unread && reported != null && reported >= messageId) {
            onResult(true)
            return
        }
        val target = maxOf(messageId, reported ?: messageId)
        readThrough[groupId] = target
        readFence[groupId] = Long.MAX_VALUE
        groupsPaging.update { list -> list.map { if (it.id == groupId && it.hasUnread) it.copy(unread = false, unreadCount = it.unreadCount?.let { 0 }) else it } }
        PolyPlusClient.SCOPE.launch {
            val result = GroupsApi.markRead(groupId, target)
            readFence.replace(groupId, Long.MAX_VALUE, if (result.isSuccess) refreshTicket.get() else 0L)
            onResult(result.isSuccess)
            result.onSuccess {
                markReadFailures.remove(groupId)
                markReadRetryAt.remove(groupId)
                applyUnread(it.groupId, it.unread)
            }
            result.onFailure {
                LOGGER.error("Failed to mark group $groupId read up to $target", it)
                val failures = markReadFailures.merge(groupId, 1, Int::plus) ?: 1
                val backoff = minOf(MARK_READ_BASE_BACKOFF_MS shl (failures - 1).coerceAtMost(5), MARK_READ_MAX_BACKOFF_MS)
                markReadRetryAt[groupId] = System.currentTimeMillis() + backoff
                readThrough.remove(groupId)
                syncGroups()
                delay(backoff)
                val pending = markReadPending.remove(groupId)
                val latest = if (groupId in readingConversations) messagesByGroup[groupId]?.value?.lastOrNull { !isPending(it.id) }?.id ?: target else null
                val retry = listOfNotNull(pending, latest).maxOrNull()
                if (retry != null) markRead(groupId, retry)
            }
        }
    }

    fun acknowledge(groupId: Int, messageId: Long?, notAfter: Instant, onResult: (Long?) -> Unit) {
        if (messageId != null) {
            markRead(groupId, messageId) { ok -> onResult(if (ok) messageId else null) }
            return
        }
        PolyPlusClient.SCOPE.launch {
            val newest = GroupsApi.messages(groupId).getOrNull()
                ?.filter { !isPending(it.id) && runCatching { !Instant.parse(it.sentAt).isAfter(notAfter) }.getOrDefault(false) }
                ?.maxByOrNull { it.id }
            if (newest == null) onResult(null) else markRead(groupId, newest.id) { ok -> onResult(if (ok) newest.id else null) }
        }
    }

    private fun clearMessageToasts(groupId: Int) {
        messageToasts.remove(groupId)?.forEach { notification ->
            Notifications.dismiss(notification)
            NotificationsManager.removeFromHistory(notification)
        }
    }

    fun claimSpecialChatGroup(groupId: Int) = PolyPlusClient.SCOPE.launch {
        GroupsApi.claim(groupId)
            .onSuccess { summary ->
                upsertGroup(summary)
                SpecialChatRepository.refreshTargets()
            }
            .onFailure {
                LOGGER.error("Failed to convert group $groupId into a normal chat", it)
                SocialErrors.emit("Couldn't convert this chat", it)
            }
    }

    private fun upsertGroup(summary: GroupSummary) {
        groupsPaging.putFirst(summary)
    }

    private fun appendOrReplace(groupId: Int, message: GroupMessage): Job? {
        val flow = messagesByGroup.getOrPut(groupId) { MutableStateFlow(emptyList()) }
        // an open conversation is left untrimmed so older pages the user scrolled back to stay loaded
        // it's cut back to the recent window on the first message after it closes
        val limit = if (flow.subscriptionCount.value > 0) Int.MAX_VALUE else MAX_CACHED_MESSAGES
        flow.value = withMessage(flow.value, message, limit)
        return touchGroupSummary(groupId, message)
    }

    internal fun withMessage(messages: List<GroupMessage>, message: GroupMessage, limit: Int): List<GroupMessage> {
        val merged = if (messages.isEmpty() || messages.last().id < message.id) {
            messages + message
        } else {
            (messages.filterNot { it.id == message.id } + message).sortedBy { it.id }
        }
        return if (merged.size > limit) merged.takeLast(limit) else merged
    }

    private fun touchGroupSummary(groupId: Int, message: GroupMessage): Job? {
        if (isPending(message.id)) return null
        val newest = messagesByGroup[groupId]?.value?.lastOrNull { !isPending(it.id) }
        if (newest != null && newest.id != message.id) return null
        HiddenConversations.messageArrived(groupId, message.id)
        val existing = groups.value.firstOrNull { it.id == groupId }
        if (existing == null) return syncGroups()
        val selfId = ChatIdentity.selfId()
        val last = GroupLastMessage(content = message.content, sender = message.sender, sentAt = message.sentAt)
        val unread = message.sender != selfId && groupId !in readingConversations
        if (unread) readFence.remove(groupId)
        groupsPaging.update { list ->
            val (touched, rest) = list.partition { it.id == groupId }
            touched.map { it.copy(lastMessage = last, unread = it.unread || unread, unreadCount = if (unread) it.unreadCount?.coerceAtLeast(1) else it.unreadCount) } + rest
        }
        return null
    }

    private fun onUnreadChanged(packet: ClientboundPacket.GroupUnreadChanged) {
        if (groupsPaging.isLoaded && groups.value.none { it.id == packet.groupId }) syncGroups()
        applyUnread(packet.groupId, packet.unread)
    }

    private fun applyUnread(groupId: Int, count: Int) {
        val unread = count.coerceAtLeast(0)
        groupsPaging.update { list ->
            list.map { if (it.id == groupId && (it.unreadCount != unread || it.unread != unread > 0)) it.copy(unread = unread > 0, unreadCount = unread) else it }
        }
    }

    private fun removeMessage(groupId: Int, messageId: Long) {
        messagesByGroup[groupId]?.let { flow ->
            flow.value = flow.value.filterNot { it.id == messageId }
        }
    }

    private fun onMessageReceived(packet: ClientboundPacket.GroupMessageReceived) {
        val sync = appendOrReplace(
            packet.groupId,
            GroupMessage(
                id = packet.messageId,
                sender = packet.sender,
                content = packet.content,
                sentAt = packet.sentAt ?: Instant.now().toString(),
                editedAt = null,
                sessionInvite = packet.sessionInviteId?.let {
                    GroupMessageSessionInvite(id = it, sessionId = "", status = packet.sessionInviteStatus ?: "pending")
                },
                sentByStaff = packet.sentByStaff,
            ),
        )
        if (packet.sessionInviteId != null) return
        if (groups.value.any { it.id == packet.groupId } || knownMutes.containsKey(packet.groupId)) {
            notifyMessageReceived(packet.groupId, packet.messageId, packet.sender, packet.content)
        } else {
            PolyPlusClient.SCOPE.launch {
                (sync ?: syncGroups()).join()
                notifyMessageReceived(packet.groupId, packet.messageId, packet.sender, packet.content)
            }
        }
    }

    private fun notifyMessageReceived(groupId: Int, messageId: Long, sender: String, content: String) {
        if (groupId in shownConversations || SocialOverlay.isShowing()) return
        if (PlayerStatusRepository.isBusy()) return
        if (isMuted(groupId)) return
        val selfId = ChatIdentity.selfId()
        if (sender == selfId) return
        if (FriendsRepository.isBlocked(sender)) return
        if (!NotificationDedup.shouldNotify("group_message:$messageId")) return

        val groupName = groups.value.firstOrNull { it.id == groupId }?.takeIf { it.kind == GroupKind.Group }?.name
        val title = { name: String -> groupName?.let { "[$it] $name" } ?: name }
        // the toast font has no emoji glyphs, so raw unicode emoji would draw as nothing
        val text = EmojiRegistry.toShortcodes(content, always = true)
        val preview = if (text.length > 80) text.take(77) + "..." else text
        val notice = Notifications.info(title(PlayerNamesRepository.nameOr(sender)), preview)
        PlayerNamesRepository.whenResolved(sender) { notice.update(title = title(it)) }
        val toasts = messageToasts.computeIfAbsent(groupId) { CopyOnWriteArrayList() }
        toasts.add(notice)
        while (toasts.size > MAX_TRACKED_TOASTS) toasts.removeAt(0)
    }

    private fun onMessageEdited(packet: ClientboundPacket.GroupMessageEdited) {
        messagesByGroup[packet.groupId]?.let { flow -> editCached(flow, packet) }
        if (packet.sessionInviteStatus == null) refreshPreview(packet.groupId, packet.messageId)
    }

    private fun editCached(flow: MutableStateFlow<List<GroupMessage>>, packet: ClientboundPacket.GroupMessageEdited) {
        flow.value = flow.value.map { message ->
            if (message.id != packet.messageId) return@map message
            val invite = message.sessionInvite
            message.copy(
                content = packet.content,
                editedAt = if (packet.sessionInviteStatus == null) packet.editedAt ?: Instant.now().toString() else message.editedAt,
                sessionInvite = if (invite != null && packet.sessionInviteStatus != null) {
                    invite.copy(status = packet.sessionInviteStatus)
                } else {
                    invite
                },
            )
        }
    }

    private fun onMessageDeleted(packet: ClientboundPacket.GroupMessageDeleted) {
        if (isPending(packet.messageId)) removeMessage(packet.groupId, packet.messageId) else markDeleted(packet.groupId, packet.messageId, packet.deletedBy)
    }
}
