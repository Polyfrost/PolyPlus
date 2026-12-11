package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.CosmeticSync
import org.polyfrost.polyplus.client.network.http.SocialApi
import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.respectingRateLimit
import org.polyfrost.polyplus.client.network.http.responses.Activity
import org.polyfrost.polyplus.client.network.http.responses.BlockedPlayer
import org.polyfrost.polyplus.client.network.http.responses.Friend
import org.polyfrost.polyplus.client.network.http.responses.FriendRequest
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.network.http.socialFailure
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.events.WebSocketMessage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.temporal.ChronoUnit
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

object FriendsRepository {
    private val LOGGER = LogManager.getLogger()
    private const val ACCEPTED = "accepted"
    private const val JUST_ONLINE_MS = 120_000L

    @Volatile
    private var fetchedIncomingOnce = false

    val friendsPaging = PagedList<Friend, String>("friends list", { it.player }) { cursor ->
        SocialApi.friendsPage(cursor).onSuccess { page -> page.items.forEach(::index) }
    }
    val friends = friendsPaging.items

    data class FriendState(
        val online: Boolean,
        val notifyOnline: Boolean,
        val bestFriend: Boolean,
        val status: PlayerStatus = PlayerStatus.Unknown,
        val activity: Activity? = null,
        val customStatus: String? = null,
        val lastSeenAt: String? = null,
    )

    private fun stateOf(friend: Friend): FriendState = FriendState(
        friend.online || friend.status.isOnline,
        friend.notifyOnline,
        friend.bestFriend,
        friend.status,
        friend.activity,
        friend.customStatus,
        friend.lastSeenAt,
    )

    private val friendStates = ConcurrentHashMap<String, FriendState>()

    private val _indexChanges = MutableStateFlow(0)
    val indexChanges: StateFlow<Int> = _indexChanges.asStateFlow()

    val mutedFriends: StateFlow<List<String>> = combine(friends, indexChanges) { loaded, _ ->
        val keys = loaded.mapTo(HashSet()) { stateKey(it.player) }
        val unlisted = friendStates.entries.filter { (key, state) -> !state.notifyOnline && key !in keys }.map { it.key }.sorted()
        loaded.filter { !it.notifyOnline }.map { it.player } + unlisted
    }.stateIn(PolyPlusClient.SCOPE, SharingStarted.Eagerly, emptyList())

    private fun indexChanged() = _indexChanges.update { it + 1 }

    @Volatile
    private var indexJob: Job? = null

    @Volatile
    private var indexed = false

    private fun stateKey(player: String): String =
        runCatching { UUID.fromString(player).toString() }.getOrElse { player.lowercase() }

    private fun index(friend: Friend) {
        friendStates[stateKey(friend.player)] = stateOf(friend)
        indexChanged()
    }

    private fun indexAll(reindex: Boolean) {
        if (!reindex && (indexed || indexJob?.isActive == true)) return
        indexJob?.cancel()
        indexed = false
        if (!friendsPaging.hasMore.value && !friendsPaging.failed.value) {
            keepIndexed(emptySet())
            indexed = true
            return
        }
        indexJob = PolyPlusClient.SCOPE.launch {
            val seen = HashSet<String>()
            var cursor: String? = null
            do {
                val page = respectingRateLimit { SocialApi.friendsPage(cursor) }.getOrElse {
                    LOGGER.warn("Failed to load every friend for online pop-ups", it)
                    return@launch
                }
                page.items.forEach { friend ->
                    index(friend)
                    seen += stateKey(friend.player)
                }
                cursor = page.cursor
            } while (cursor != null)
            keepIndexed(seen)
            indexed = true
        }
    }

    private fun keepIndexed(seen: Set<String>) {
        val listed = friends.value.mapTo(HashSet(seen)) { stateKey(it.player) }
        if (friendStates.keys.retainAll(listed)) indexChanged()
    }

    private val _blockedIds = MutableStateFlow<Set<String>>(emptySet())
    val blockedIds: StateFlow<Set<String>> = _blockedIds.asStateFlow()

    private val blockEdits = ConcurrentHashMap<String, Boolean>()

    @Volatile
    private var blockIndexJob: Job? = null

    @Volatile
    private var blocksIndexed = false

    private fun markBlocked(player: String, on: Boolean) {
        val key = stateKey(player)
        if (blockIndexJob?.isActive == true) blockEdits[key] = on
        _blockedIds.update { if (on) it + key else it - key }
    }

    private fun indexBlocked(reindex: Boolean) {
        if (!reindex && (blocksIndexed || blockIndexJob?.isActive == true)) return
        blockIndexJob?.cancel()
        blockEdits.clear()
        blockIndexJob = PolyPlusClient.SCOPE.launch {
            val ids = respectingRateLimit { SocialApi.blockedIds() }.getOrElse {
                LOGGER.warn("Failed to load blocked player ids", it)
                return@launch
            }
            val found = ids.mapTo(HashSet(), ::stateKey)
            blockEdits.forEach { (key, on) -> if (on) found += key else found -= key }
            blockEdits.clear()
            _blockedIds.value = found
            blocksIndexed = true
        }
    }

    @Volatile
    private var friendUuids: Set<UUID> = emptySet()

    fun isFriend(uuid: UUID): Boolean = uuid in friendUuids

    fun isFriend(player: String): Boolean = friends.value.any { PartyRepository.samePlayer(it.player, player) }

    fun friend(player: String): Friend? = friends.value.firstOrNull { PartyRepository.samePlayer(it.player, player) }

    fun isIndexedFriend(player: String): Boolean = friendStates.containsKey(stateKey(player))

    fun friendState(player: String): FriendState? =
        friend(player)?.let(::stateOf) ?: friendStates[stateKey(player)]

    fun isBlocked(player: String): Boolean =
        stateKey(player) in _blockedIds.value || blocked.value.any { PartyRepository.samePlayer(it.player, player) }

    private val _justOnline = MutableStateFlow<Set<String>>(emptySet())
    val justOnline: StateFlow<Set<String>> = _justOnline.asStateFlow()

    private fun markJustOnline(player: String, online: Boolean) {
        val key = player.lowercase()
        if (!online) {
            _justOnline.update { it - key }
            return
        }
        _justOnline.update { it + key }
        PolyPlusClient.SCOPE.launch {
            delay(JUST_ONLINE_MS)
            if (friend(player)?.online == true) _justOnline.update { it - key }
        }
    }

    private val _closedToRequests = MutableStateFlow<Set<String>>(emptySet())
    val closedToRequests: StateFlow<Set<String>> = _closedToRequests.asStateFlow()

    fun markClosedToRequests(player: String, closed: Boolean) {
        val key = player.lowercase()
        _closedToRequests.update { if (closed) it + key else it - key }
    }

    fun isClosedToRequests(player: String, closed: Set<String> = _closedToRequests.value): Boolean = player.lowercase() in closed

    private val _failedRequests = MutableStateFlow<Set<String>>(emptySet())
    val failedRequests: StateFlow<Set<String>> = _failedRequests.asStateFlow()

    private val _relationshipChanges = MutableStateFlow(0)
    val relationshipChanges: StateFlow<Int> = _relationshipChanges.asStateFlow()

    private fun relationshipChanged() = _relationshipChanges.update { it + 1 }

    private fun forgetFriend(player: String) {
        friendStates.remove(stateKey(player))
        indexChanged()
        relationshipChanged()
    }

    val incomingPaging = PagedList<FriendRequest, Int>("incoming friend requests", { it.id }) { cursor ->
        SocialApi.incomingRequestsPage(cursor).onSuccess { page -> if (cursor == null) notifyNewRequests(page.items) }
    }
    val incomingRequests = incomingPaging.items

    val outgoingPaging = PagedList<FriendRequest, Int>("outgoing friend requests", { it.id }, SocialApi::outgoingRequestsPage)
    val outgoingRequests = outgoingPaging.items

    val blockedPaging = PagedList<BlockedPlayer, String>("blocked players", { it.player }, SocialApi::blockedPage)
    val blocked = blockedPaging.items

    fun earlyInitialize() {
        SocialSettingsRepository.earlyInitialize()
        OwnProfileSettings.earlyInitialize()
        RecentPlayersRepository.earlyInitialize()
        PolyPlusClient.SCOPE.launch {
            friends.map { list -> list.map { it.player } }.distinctUntilChanged().collect { players ->
                friendUuids = players.mapNotNullTo(HashSet()) { runCatching { UUID.fromString(it) }.getOrNull() }
                CosmeticSync.watchFriends(players)
            }
        }
        eventHandler<WebSocketMessage> { event ->
            when (val packet = event.packet) {
                is ClientboundPacket.FriendRequestReceived -> {
                    incomingPaging.putFirst(FriendRequest(packet.requestId, packet.sender, Instant.now().toString()))
                    notifyFriendRequest(packet.requestId, packet.sender)
                }
                is ClientboundPacket.FriendRequestUpdated -> onRequestUpdated(packet)
                is ClientboundPacket.ReferralRedeemed -> onReferralRedeemed(packet.player)
                is ClientboundPacket.FriendRemoved -> friendshipEnded(packet.player)
                is ClientboundPacket.FriendPresenceChanged -> onFriendPresence(packet)
                is ClientboundPacket.FriendSettingsChanged -> applyFriendSettings(packet.friend, packet.notifyOnline, packet.bestFriend)
                is ClientboundPacket.BlocksChanged ->
                    if (packet.blocked) onBlocked(packet.player, syncList = blockedPaging.isLoaded) else onUnblocked(packet.player)
                else -> {}
            }
            Unit
        }
    }

    fun presence(player: String, friends: List<Friend>, party: Party?): Boolean? =
        party?.member(player)?.online ?: friends.firstOrNull { it.player.equals(player, ignoreCase = true) }?.online

    private fun onFriendPresence(packet: ClientboundPacket.FriendPresenceChanged) {
        val status = packet.status
        val online = status.isOnline
        val key = stateKey(packet.player)
        val known = friendStates[key]
        val base = known ?: FriendState(false, notifyOnline = true, bestFriend = false)
        friendStates[key] = base.copy(
            online = online,
            status = status,
            activity = packet.activity.takeIf { online },
            customStatus = packet.customStatus.takeIf { online },
            lastSeenAt = when {
                online -> null
                base.online && base.activity != null -> lastSeenAt(packet.at)
                else -> base.lastSeenAt
            },
        )
        indexChanged()
        friendsPaging.update { list ->
            list.map {
                if (!PartyRepository.samePlayer(it.player, packet.player)) return@map it
                val lastSeen = when {
                    online -> null
                    it.online && it.activity != null -> lastSeenAt(packet.at)
                    else -> it.lastSeenAt
                }
                it.copy(online = online, status = status, activity = packet.activity.takeIf { online }, customStatus = packet.customStatus.takeIf { online }, lastSeenAt = lastSeen)
            }
        }
        if (known == null && !indexed) return
        val wasOnline = known?.online == true
        if (online != wasOnline && !(online && packet.quiet)) markJustOnline(packet.player, online)
        if (online && !wasOnline && !packet.quiet) FriendOnlineNotices.onCameOnline(known?.notifyOnline ?: true, known?.bestFriend ?: false, packet.player, status)
    }

    private fun lastSeenAt(at: String?): String =
        (at?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: Instant.now()).truncatedTo(ChronoUnit.MINUTES).toString()

    private fun applyFriendSettings(player: String, notify: Boolean, best: Boolean) {
        friendStates.compute(stateKey(player)) { _, state ->
            state?.copy(notifyOnline = notify, bestFriend = best) ?: FriendState(false, notify, best).takeIf { indexed }
        }
        indexChanged()
        friendsPaging.update { list ->
            list.map { if (PartyRepository.samePlayer(it.player, player)) it.copy(notifyOnline = notify, bestFriend = best) else it }
        }
    }

    fun setNotifyOnline(player: String, notify: Boolean) = PolyPlusClient.SCOPE.launch {
        val before = friendState(player) ?: return@launch
        applyFriendSettings(player, notify, before.bestFriend)
        SocialApi.setFriendNotify(player, notify).onFailure {
            LOGGER.error("Failed to change online pop-ups for $player", it)
            SocialErrors.emit("Couldn't change pop-ups for this friend", it)
            friendState(player)?.let { now -> applyFriendSettings(player, before.notifyOnline, now.bestFriend) }
        }
    }

    fun setBestFriend(player: String, best: Boolean) = PolyPlusClient.SCOPE.launch {
        val before = friendState(player) ?: return@launch
        applyFriendSettings(player, before.notifyOnline, best)
        SocialApi.setBestFriend(player, best).onFailure {
            LOGGER.error("Failed to change best friend for $player", it)
            SocialErrors.emit(if (best) "Couldn't mark them as a best friend" else "Couldn't remove them from best friends", it)
            friendState(player)?.let { now -> applyFriendSettings(player, now.notifyOnline, before.bestFriend) }
        }
    }

    private fun onRequestUpdated(packet: ClientboundPacket.FriendRequestUpdated) {
        incomingPaging.removeIf { it.id == packet.requestId }
        outgoingPaging.removeIf { it.id == packet.requestId }
        if (packet.status == ACCEPTED) {
            relationshipChanged()
            friendsPaging.syncHead()
        }
    }

    private fun onReferralRedeemed(player: String) {
        val same = samePlayer(player)
        incomingPaging.removeIf { same(it.player) }
        outgoingPaging.removeIf { same(it.player) }
        relationshipChanged()
        friendsPaging.syncHead()
        val text = { name: String -> "$name used your referral code" }
        val notice = Notifications.info("PolyPlus", text(PlayerNamesRepository.nameOr(player)))
        PlayerNamesRepository.whenResolved(player) { notice.update(message = text(it)) }
    }

    fun refreshAll(reindex: Boolean = false) {
        PlayerStatusRepository.refresh()
        SocialSettingsRepository.refresh()
        indexBlocked(reindex)
        PolyPlusClient.SCOPE.launch {
            friendsPaging.refresh().join()
            indexAll(reindex)
            incomingPaging.refresh().join()
            outgoingPaging.refresh().join()
            blockedPaging.refresh().join()
        }
    }

    private fun notifyNewRequests(fresh: List<FriendRequest>) {
        val known = incomingRequests.value.mapTo(HashSet()) { it.id }
        if (fetchedIncomingOnce) {
            fresh.filter { it.id !in known }.forEach { notifyFriendRequest(it.id, it.player) }
        }
        fetchedIncomingOnce = true
    }

    private fun samePlayer(player: String): (String) -> Boolean = { PartyRepository.samePlayer(it, player) }

    private val _acceptErrors = MutableStateFlow<Map<Int, String>>(emptyMap())
    val acceptErrors: StateFlow<Map<Int, String>> = _acceptErrors.asStateFlow()

    fun acceptRequest(id: Int) = PolyPlusClient.SCOPE.launch {
        _acceptErrors.update { it - id }
        SocialApi.acceptRequest(id)
            .onSuccess {
                incomingPaging.removeIf { it.id == id }
                relationshipChanged()
                friendsPaging.syncHead()
            }
            .onFailure {
                LOGGER.error("Failed to accept friend request $id", it)
                val message = FriendLimits.message(it, accepting = true, other = incomingRequests.value.firstOrNull { request -> request.id == id }?.player)
                if (message != null && it.socialFailure().code == SocialFailure.FRIEND_LIMIT) {
                    _acceptErrors.update { errors -> errors + (id to message) }
                } else {
                    SocialErrors.emit(message ?: "Couldn't accept friend request")
                }
            }
    }

    fun declineRequest(id: Int) = PolyPlusClient.SCOPE.launch {
        SocialApi.declineRequest(id).onSuccess { incomingPaging.removeIf { it.id == id } }
            .onFailure {
                LOGGER.error("Failed to decline friend request $id", it)
                SocialErrors.emit("Couldn't decline friend request", it)
            }
    }

    fun cancelRequest(id: Int) = PolyPlusClient.SCOPE.launch {
        SocialApi.cancelRequest(id).onSuccess { outgoingPaging.removeIf { it.id == id } }
            .onFailure {
                LOGGER.error("Failed to cancel friend request $id", it)
                SocialErrors.emit("Couldn't cancel friend request", it)
            }
    }

    fun sendRequest(player: String, onSent: () -> Unit = {}) = PolyPlusClient.SCOPE.launch {
        SocialApi.sendRequest(player)
            .onSuccess { request ->
                if (request != null) {
                    outgoingPaging.putFirst(request)
                } else {
                    val same = samePlayer(player)
                    incomingPaging.removeIf { same(it.player) }
                    relationshipChanged()
                    friendsPaging.syncHead()
                }
                _failedRequests.update { failed -> failed - player.lowercase() }
                onSent()
            }
            .onFailure {
                LOGGER.error("Failed to send friend request to $player", it)
                if (FriendLimits.isClosed(it)) markClosedToRequests(player, true)
                _failedRequests.update { failed -> failed + player.lowercase() }
                SocialErrors.emit(FriendLimits.message(it, accepting = false, other = player) ?: "Couldn't send a friend request.")
            }
    }

    fun friendshipEnded(player: String) {
        forgetFriend(player)
        friendsPaging.removeIf { PartyRepository.samePlayer(it.player, player) }
    }

    fun removeFriend(player: String) = PolyPlusClient.SCOPE.launch {
        val same = samePlayer(player)
        SocialApi.removeFriend(player).onSuccess {
            forgetFriend(player)
            friendsPaging.removeIf { same(it.player) }
        }
            .onFailure {
                LOGGER.error("Failed to remove friend $player", it)
                SocialErrors.emit("Couldn't remove friend", it)
            }
    }

    fun block(player: String) = PolyPlusClient.SCOPE.launch {
        blockNow(player).onFailure { SocialErrors.emit("Couldn't block player", it) }
    }

    suspend fun blockNow(player: String): Result<Unit> {
        return SocialApi.block(player)
            .onSuccess { onBlocked(player, syncList = true) }
            .onFailure { LOGGER.error("Failed to block $player", it) }
    }

    private fun onBlocked(player: String, syncList: Boolean) {
        val same = samePlayer(player)
        markBlocked(player, true)
        forgetFriend(player)
        friendsPaging.removeIf { same(it.player) }
        incomingPaging.removeIf { same(it.player) }
        outgoingPaging.removeIf { same(it.player) }
        if (syncList && blocked.value.none { same(it.player) }) blockedPaging.syncHead()
    }

    private fun onUnblocked(player: String) {
        val same = samePlayer(player)
        markBlocked(player, false)
        relationshipChanged()
        blockedPaging.removeIf { same(it.player) }
    }

    fun unblock(player: String) = PolyPlusClient.SCOPE.launch {
        SocialApi.unblock(player).onSuccess { onUnblocked(player) }
            .onFailure {
                LOGGER.error("Failed to unblock $player", it)
                SocialErrors.emit("Couldn't unblock player", it)
            }
    }

    private fun notifyFriendRequest(requestId: Int, sender: String) {
        if (SocialOverlay.isShowing()) return
        if (PlayerStatusRepository.isBusy()) return
        if (!NotificationDedup.shouldNotify("friend_request:$requestId")) return
        val text = { name: String -> "$name sent you a friend request" }
        val notice = Notifications.info("PolyPlus", text(PlayerNamesRepository.nameOr(sender)))
        PlayerNamesRepository.whenResolved(sender) { notice.update(message = text(it)) }
    }
}
