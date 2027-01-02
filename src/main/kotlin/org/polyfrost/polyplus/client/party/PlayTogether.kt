package org.polyfrost.polyplus.client.party

import org.polyfrost.polyplus.client.PolyPlusRecentServers
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.multiplayer.ServerData
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.PolyPlusPartyConfig
import org.polyfrost.polyplus.client.host.HostWorldManager
import org.polyfrost.polyplus.client.launcher.SessionRefresh
import org.polyfrost.polyplus.client.network.http.PartyApi
import org.polyfrost.polyplus.client.network.http.SessionsApi
import org.polyfrost.polyplus.client.network.http.responses.LocationKind
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PartyMember
import org.polyfrost.polyplus.client.network.http.responses.PlayDestination
import org.polyfrost.polyplus.client.network.http.responses.PlayDestinationKind
import org.polyfrost.polyplus.client.network.http.responses.PlayEndReason
import org.polyfrost.polyplus.client.network.http.responses.PlayReason
import org.polyfrost.polyplus.client.network.http.responses.PlayResponse
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.network.websocket.ServerboundPacket
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.social.SessionsRepository
import org.polyfrost.polyplus.client.social.SocialErrors
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.events.WebSocketMessage
import java.time.Instant
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

object PlayTogether {
    private val LOGGER = LogManager.getLogger()

    const val COUNTDOWN_MS = 5_000L
    private const val LIFETIME_MS = 2 * 60_000L
    private const val JOIN_TIMEOUT_MS = 45_000L
    private const val JOIN_RETRY_DELAY_MS = 2_000L
    private const val MAX_JOIN_RETRIES = 2
    private const val PLAN_TIMEOUT_MS = 10_000L
    private const val CHECK_TIMEOUT_MS = 10_000L
    private const val MAX_MODS = 300
    private const val MAX_MOD_CHARS = 96
    private const val MAX_NAME = 64
    private const val SHOWN_MODS = 5
    private const val LEGACY_VERSION = "1.8.9"

    enum class Stage { COUNTDOWN, CHECKING, WAITING, CONNECTING, DONE }

    class Active(val id: String, val leader: String, val destination: PlayDestination, val startsAt: Long, val leading: Boolean) {
        var sessionId by mutableStateOf<String?>(null)
        var stage by mutableStateOf(Stage.COUNTDOWN)
        var response by mutableStateOf<PlayResponse?>(null)
        var message by mutableStateOf<String?>(null)
        var warning by mutableStateOf<String?>(null)
        val responses = mutableStateMapOf<String, Pair<PlayResponse, PlayReason?>>()
        internal var check: ServerCheck? = null
        internal var checkAt = 0L
        internal var session: Job? = null
        internal var hosting: Job? = null
        internal var retry: SessionRefresh.ConnectionAttempt? = null
        internal var retryAt = 0L
        internal var retries = 0
        internal var partyId: String? = null
        internal var connectAt = 0L
        internal var offered = false
        internal val pendingInvites = HashMap<String, Int>()
        internal val warned = HashSet<String>()
        val leaderName: String get() = PlayerNamesRepository.nameOr(leader)
    }

    private class Plan(val destination: PlayDestination, val worldId: String?, val at: Long, val warning: String?, val warned: Set<String>)

    var active by mutableStateOf<Active?>(null)
        private set

    @Volatile private var plan: Plan? = null
    private var worldId: String? = null

    var joinServer: ((address: String, name: String) -> Unit)? = null

    fun earlyInitialize() {
        eventHandler<WebSocketMessage> { event ->
            when (val packet = event.packet) {
                is ClientboundPacket.PlayTogetherStarted -> ClientPlatform.runOnMain { onStarted(packet) }
                is ClientboundPacket.PlayTogetherUpdated -> ClientPlatform.runOnMain { onUpdated(packet) }
                is ClientboundPacket.PlayTogetherEnded -> ClientPlatform.runOnMain { onEnded(packet.id, packet.reason) }
                is ClientboundPacket.SessionInviteReceived -> ClientPlatform.runOnMain { onSessionInvite(packet.inviteId, packet.sessionId) }
                else -> Unit
            }
        }
    }

    fun canStart(): Boolean {
        val party = PartyRepository.party.value ?: return false
        return PartyRepository.isLeader(party) && party.members.size > 1 && active?.let { it.stage == Stage.DONE } != false
    }

    fun label(destination: PlayDestination): String {
        val address = destination.address?.trim() ?: return destination.name
        val name = destination.name.trim()
        val isAddress = name.equals(address, ignoreCase = true) || name.equals(address.take(MAX_NAME), ignoreCase = true)
        return if (isAddress) PolyPlusRecentServers.shownAddress(destination.name) else destination.name
    }

    fun serverDestination(address: String, name: String) =
        PlayDestination(PlayDestinationKind.Server, address.trim(), name.ifBlank { address }.take(MAX_NAME))

    fun worldDestination(name: String) =
        PlayDestination(PlayDestinationKind.World, null, name.take(MAX_NAME), PartyScene.mcVersion, loader(), localMods())

    private fun loader(): String = if (PartyScene.mcVersion == LEGACY_VERSION) "ornithe" else "fabric"

    private fun localMods(): List<String> = FabricLoader.getInstance().allMods
        .map { "${it.metadata.id}@${it.metadata.version.friendlyString}" }
        .filter { it.length <= MAX_MOD_CHARS && !it.startsWith("java@") }
        .sorted()
        .take(MAX_MODS)

    fun start(destination: PlayDestination, worldId: String? = null) {
        if (!canStart()) return
        val sent = PolyConnection.sendPacket(ServerboundPacket.StartPlayTogether(destination))
        if (sent.isFailure) {
            SocialErrors.emit("Couldn't start Play together. You're offline")
            return
        }
        val party = PartyRepository.party.value
        val version = destination.mcVersion?.takeIf { destination.kind == PlayDestinationKind.World }
        val behind = if (party != null && version != null) versionMismatches(party, version) else emptyList()
        val warning = version?.let { mismatchText(behind, it) }
        if (warning != null) SocialErrors.emit(warning)
        plan = Plan(destination, worldId, System.currentTimeMillis(), warning, behind.mapTo(HashSet()) { it.player })
    }

    fun versionMismatches(party: Party, version: String): List<PartyMember> =
        PartyRepository.others(party).filter { member -> PartyScene.versionOf(member)?.let { it != version } == true }

    private fun mismatchText(members: List<PartyMember>, version: String): String? {
        if (members.isEmpty()) return null
        val versions = members.mapNotNull(PartyScene::versionOf).distinct()
        if (members.size == 1 || versions.size == 1) {
            val who = joinNames(members.map { PlayerNamesRepository.nameOr(it.player) })
            val verb = if (members.size == 1) "is" else "are"
            return "$who $verb on Minecraft ${versions.first()} and can't join your $version world"
        }
        val who = joinNames(members.map { "${PlayerNamesRepository.nameOr(it.player)} (${PartyScene.versionOf(it)})" })
        return "$who can't join your Minecraft $version world"
    }

    private fun joinNames(names: List<String>): String =
        if (names.size <= 1) names.joinToString() else names.dropLast(1).joinToString(", ") + " and " + names.last()

    fun bringHere() {
        val address = PartyJoin.serverAddress() ?: return
        start(serverDestination(address, address))
    }

    fun canJoinLate(current: Active): Boolean =
        (current.response == PlayResponse.Busy || (current.offered && current.response == PlayResponse.Cancelled)) &&
            current.stage == Stage.DONE &&
            current.destination.kind == PlayDestinationKind.Server &&
            current.destination.address != null

    fun joinLate() {
        val current = active?.takeIf(::canJoinLate) ?: return
        val address = current.destination.address ?: return
        PartyJoin.server(ServerData(current.destination.name, address, ServerData.Type.OTHER)) {
            respond(current, PlayResponse.Joining)
            current.stage = Stage.CONNECTING
            current.connectAt = System.currentTimeMillis()
        }
    }

    private fun joinFromNotice(current: Active) {
        if (active !== current) return
        joinLate()
        if (PartyJoin.pending != null) PartyNotices.showDialogs()
    }

    fun cancel() {
        val current = active ?: return
        if (current.leading) {
            current.hosting?.cancel()
            current.hosting = null
            PolyConnection.sendPacket(ServerboundPacket.CancelPlayTogether(current.id))
            finish(current, "Play together cancelled")
        } else {
            respond(current, PlayResponse.Cancelled)
            current.message = null
            finish(current, null)
        }
    }

    fun dismiss() {
        val current = active ?: return
        if (current.stage == Stage.DONE) active = null
    }

    private fun respond(current: Active, response: PlayResponse, reason: PlayReason? = null) {
        if (current.leading) return
        current.response = response
        PolyConnection.sendPacket(ServerboundPacket.PlayTogetherResponse(current.id, response, reason))
    }

    private fun onStarted(packet: ClientboundPacket.PlayTogetherStarted) {
        val party = PartyRepository.party.value ?: return
        if (party.id != packet.partyId) return
        if (PartyRepository.isSelf(packet.leader)) {
            if (active?.id != packet.id) adopt(packet.id, party)
            active?.takeIf { it.id == packet.id && packet.sessionId != null }?.sessionId = packet.sessionId
            return
        }
        if (!PartyRepository.samePlayer(packet.leader, party.leader)) {
            LOGGER.warn("Ignoring Play together {} from {}, who isn't the party leader", packet.id, packet.leader)
            return
        }
        val destination = safeDestination(packet.destination) ?: run {
            LOGGER.warn("Ignoring Play together {} with an invalid destination", packet.id)
            return
        }
        val startsAt = runCatching { Instant.parse(packet.startsAt).toEpochMilli() }.getOrDefault(System.currentTimeMillis() + COUNTDOWN_MS)
        val current = Active(packet.id, packet.leader, destination, startsAt, leading = false)
        current.sessionId = packet.sessionId
        current.partyId = party.id
        active?.check?.close()
        active = current
        val where = label(destination)
        if (alreadyThere(current)) {
            respond(current, PlayResponse.Joined)
            current.stage = Stage.DONE
            current.message = "You're already on $where"
            return
        }
        if (PartyPresence.local.location.kind != LocationKind.Menu) {
            respond(current, PlayResponse.Busy)
            current.stage = Stage.DONE
            offerJoin(current)
            return
        }
        if (!PolyPlusPartyConfig.partyPlayTogetherJoin) {
            current.offered = true
            respond(current, PlayResponse.Cancelled)
            current.stage = Stage.DONE
            current.message = "${current.leaderName} started Play together on $where"
            offerJoin(current)
            return
        }
        respond(current, PlayResponse.Joining)
        when (destination.kind) {
            PlayDestinationKind.Server -> destination.address?.let {
                current.check = ServerCheck(it)
                current.checkAt = System.currentTimeMillis()
                current.session = SessionRefresh.prepareForJoin()
            }

            else -> checkWorld(current)
        }
    }

    private fun offerJoin(current: Active) {
        val where = label(current.destination)
        if (canJoinLate(current)) {
            PartyNotices.send("${current.leaderName} started Play together on $where", PartyNotices.MOVE_MS, "Join", { joinFromNotice(current) })
        } else {
            Notifications.info("PolyPlus", "${current.leaderName} started Play together on $where. Open Social to join.")
        }
    }

    private val HOST_PORT = Regex("^(\\[[0-9A-Fa-f:.]{2,45}]|[A-Za-z0-9_](?:[A-Za-z0-9_.-]{0,252}[A-Za-z0-9_])?)(?::(\\d{1,5}))?$")

    fun isSafeServerAddress(address: String?): Boolean {
        if (address.isNullOrEmpty() || address.length > 260) return false
        val match = HOST_PORT.matchEntire(address) ?: return false
        val port = match.groupValues[2]
        return port.isEmpty() || port.toInt() in 1..65535
    }

    private fun safeDestination(destination: PlayDestination): PlayDestination? {
        val name = destination.name.filterNot { it.isISOControl() }.trim().take(MAX_NAME)
        return when (destination.kind) {
            PlayDestinationKind.Server -> {
                val address = destination.address?.trim()
                if (!isSafeServerAddress(address)) return null
                destination.copy(address = address, name = name.ifEmpty { address!! })
            }

            else -> destination.copy(name = name)
        }
    }

    private fun alreadyThere(current: Active): Boolean {
        val here = PartyPresence.local.location
        return when (current.destination.kind) {
            PlayDestinationKind.Server -> {
                val address = current.destination.address ?: return false
                here.kind == LocationKind.Server && here.key == PartyPresence.serverKey(address)
            }

            else -> current.sessionId != null && here.key == "session:${current.sessionId}"
        }
    }

    private fun checkWorld(current: Active) {
        val destination = current.destination
        if (destination.mcVersion != null && destination.mcVersion != PartyScene.mcVersion) {
            current.warning = "${current.leaderName} is on Minecraft ${destination.mcVersion} and you're on ${PartyScene.mcVersion}. Switch to ${destination.mcVersion} to join."
            incompatible(current, PlayReason.Version, "Can't join ${current.leaderName}'s world")
            return
        }
        if (destination.loader != null && destination.loader != loader()) {
            current.warning = "${current.leaderName}'s world runs on the ${destination.loader} loader. Switch to it to join."
            incompatible(current, PlayReason.Version, "Can't join ${current.leaderName}'s world")
            return
        }
        val mine = localMods().associate { it.substringBefore('@') to it.substringAfter('@') }
        val theirs = destination.mods.associate { it.substringBefore('@') to it.substringAfter('@') }
        val differing = theirs.filter { (id, version) -> mine[id] != version }.keys
        if (differing.isEmpty()) return
        val names = differing.take(SHOWN_MODS).map { id -> FabricLoader.getInstance().getModContainer(id).map { it.metadata.name }.orElse(id) }
        val more = if (differing.size > SHOWN_MODS) " and ${differing.size - SHOWN_MODS} more" else ""
        current.warning = "Your mods differ: ${names.joinToString(", ")}$more"
    }

    private fun incompatible(current: Active, reason: PlayReason, message: String) {
        respond(current, PlayResponse.Incompatible, reason)
        current.check?.close()
        current.check = null
        current.stage = Stage.DONE
        current.message = message
    }

    private fun onUpdated(packet: ClientboundPacket.PlayTogetherUpdated) {
        if (active?.id != packet.id && plan != null && PartyRepository.isSelf(packet.player)) {
            adopt(packet.id, PartyRepository.party.value ?: return)
        }
        val current = active?.takeIf { it.id == packet.id } ?: return
        if (packet.sessionId != null) current.sessionId = packet.sessionId
        if (!PartyRepository.samePlayer(packet.player, current.leader)) current.responses[packet.player] = packet.response to packet.reason
        if (current.leading && packet.response == PlayResponse.Incompatible && current.warned.add(packet.player)) {
            SocialErrors.emit(incompatibleText(current, packet.player, packet.reason))
        }
    }

    private fun adopt(id: String, party: Party) {
        val pending = plan ?: return
        plan = null
        worldId = pending.worldId
        active?.check?.close()
        active = Active(id, party.leader, pending.destination, pending.at + COUNTDOWN_MS, leading = true).also {
            it.partyId = party.id
            it.warning = pending.warning
            it.warned += pending.warned
            if (pending.destination.kind == PlayDestinationKind.Server) it.session = SessionRefresh.prepareForJoin()
        }
    }

    private fun incompatibleText(current: Active, player: String, reason: PlayReason?): String {
        val name = PlayerNamesRepository.nameOr(player)
        if (reason != PlayReason.Version) return "$name can't join: ${reasonText(reason)}"
        val theirs = PartyRepository.party.value?.member(player)?.let(PartyScene::versionOf)
        val ours = current.destination.mcVersion
        return when {
            current.destination.kind != PlayDestinationKind.World -> "$name can't join: their Minecraft version doesn't match the server"
            theirs != null && ours != null && theirs != ours -> "$name can't join: they're on Minecraft $theirs and your world is on $ours"
            ours != null -> "$name can't join: they're on a different Minecraft version than your $ours world"
            else -> "$name can't join: they're on a different Minecraft version"
        }
    }

    fun versionStatus(player: String, reason: PlayReason?): String? {
        if (reason != PlayReason.Version) return null
        return PartyRepository.party.value?.member(player)?.let(PartyScene::versionOf)?.let { "Can't join: on $it" }
    }

    fun reasonText(reason: PlayReason?): String = when (reason) {
        PlayReason.Version -> "different version"
        PlayReason.Unreachable -> "server unreachable"
        PlayReason.Mods -> "different mods"
        PlayReason.Full -> "server full"
        PlayReason.Kicked -> "kicked"
        else -> "something went wrong"
    }

    private fun onEnded(id: String, reason: PlayEndReason) {
        val current = active?.takeIf { it.id == id } ?: return
        if (canJoinLate(current)) {
            active = null
            return
        }
        if (current.stage == Stage.DONE || current.stage == Stage.CONNECTING) return
        current.check?.close()
        current.check = null
        finish(current, when (reason) {
            PlayEndReason.Cancelled -> "${current.leaderName} cancelled Play together"
            PlayEndReason.LeaderLeft -> "${current.leaderName} left the party"
            PlayEndReason.Replaced -> null
            else -> "Play together ended"
        })
    }

    private fun finish(current: Active, message: String?) {
        current.stage = Stage.DONE
        current.message = message
        if (message == null && active === current) active = null
    }

    private fun onSessionInvite(inviteId: Int, sessionId: String) {
        val current = active ?: return
        if (current.leading || current.response != PlayResponse.Joining) return
        val linked = current.sessionId
        if (linked == null || current.stage != Stage.WAITING) {
            current.pendingInvites[sessionId] = inviteId
            return
        }
        if (linked != sessionId) return
        current.pendingInvites.clear()
        current.stage = Stage.CONNECTING
        current.connectAt = System.currentTimeMillis()
        PolyPlusClient.SCOPE.launch {
            val invite = SessionsApi.incomingInvites().getOrNull()?.firstOrNull { it.id == inviteId }
            if (invite == null) {
                ClientPlatform.runOnMain { failed(current, "The world invite is gone") }
                return@launch
            }
            if (active !== current || current.stage != Stage.CONNECTING) return@launch
            SessionsRepository.accept(invite)
        }
    }

    fun tick() {
        val pending = plan
        if (pending != null && System.currentTimeMillis() - pending.at > PLAN_TIMEOUT_MS) {
            plan = null
            SocialErrors.emit("Couldn't start Play together")
        }
        val current = active ?: return
        val now = System.currentTimeMillis()
        val party = PartyRepository.party.value
        if (party == null || (current.partyId != null && current.partyId != party.id)) {
            current.check?.close()
            current.hosting?.cancel()
            current.hosting = null
            active = null
            return
        }
        if (now - current.startsAt > LIFETIME_MS && current.stage != Stage.CONNECTING) {
            if (current.stage == Stage.DONE) active = null else finish(current, "Play together ended")
            return
        }
        current.check?.let { check ->
            when (check.poll()) {
                ServerCheck.Result.INCOMPATIBLE -> {
                    val needs = check.serverVersion.ifBlank { null }
                    current.warning = needs?.let { "${label(current.destination)} needs Minecraft $it and you're on ${PartyScene.mcVersion}" }
                        ?: "${label(current.destination)} needs a different Minecraft version than your ${PartyScene.mcVersion}"
                    incompatible(current, PlayReason.Version, "Can't join ${label(current.destination)}")
                }

                ServerCheck.Result.UNREACHABLE, ServerCheck.Result.OK -> current.check = null

                ServerCheck.Result.PENDING -> if (now - current.checkAt > CHECK_TIMEOUT_MS) {
                    check.close()
                    current.check = null
                }
            }
        }
        when (current.stage) {
            Stage.COUNTDOWN, Stage.CHECKING -> if (now >= current.startsAt) go(current)
            Stage.WAITING -> current.sessionId?.let { session -> current.pendingInvites[session]?.let { onSessionInvite(it, session) } }
            Stage.CONNECTING -> watch(current, now)
            Stage.DONE -> Unit
        }
    }

    private fun go(current: Active) {
        if (current.check != null || current.session?.isActive == true) {
            current.stage = Stage.CHECKING
            return
        }
        val destination = current.destination
        if (alreadyThere(current)) {
            respond(current, PlayResponse.Joined)
            finish(current, if (current.leading) "Your party is on its way to ${label(destination)}" else "You're already on ${label(destination)}")
            return
        }
        if (destination.kind == PlayDestinationKind.Server) {
            val address = destination.address ?: return failed(current, "No server address")
            if (PartyJoin.inWorld()) {
                respond(current, PlayResponse.Busy)
                current.stage = Stage.DONE
                return
            }
            val join = joinServer ?: { target: String, name: String -> PartyJoin.server(ServerData(name, target, ServerData.Type.OTHER)) }
            current.stage = Stage.CONNECTING
            current.connectAt = System.currentTimeMillis()
            join(address, destination.name)
            return
        }
        if (!current.leading) {
            current.stage = Stage.WAITING
            current.connectAt = System.currentTimeMillis()
            return
        }
        val id = worldId ?: return failed(current, "No world picked")
        current.stage = Stage.CONNECTING
        current.connectAt = System.currentTimeMillis()
        val screen = ClientPlatform.currentScreen()
        val hosting = { current.hosting != null && active === current && current.stage == Stage.CONNECTING }
        current.hosting = PolyPlusClient.SCOPE.launch {
            val entry = HostWorldManager.loadWorlds().firstOrNull { it.id == id }
            if (entry == null || screen == null) {
                ClientPlatform.runOnMain { if (hosting()) failed(current, "That world is gone") }
                return@launch
            }
            HostWorldManager.hostViaP2P(screen, entry, entry.gameMode, false, PolyPlusConfig.voiceHideIp, proceed = hosting, onHosted = hosted@{ sessionId ->
                if (current.hosting == null) return@hosted
                current.sessionId = sessionId
                PolyPlusClient.SCOPE.launch {
                    PartyApi.inviteSession(sessionId)
                        .onSuccess { LOGGER.info("Invited the party to session {} ({} invites)", sessionId, it.size) }
                        .onFailure { error ->
                            LOGGER.error("Could not invite the party to session {}", sessionId, error)
                            SocialErrors.emit(PartyErrors.message(error, "Couldn't invite your party"))
                        }
                }
            }).onFailure { error ->
                ClientPlatform.runOnMain { if (hosting()) failed(current, PartyErrors.message(error, "Couldn't host the world")) }
            }
        }
    }

    private fun watch(current: Active, now: Long) {
        val here = PartyPresence.local.location
        val arrived = when (current.destination.kind) {
            PlayDestinationKind.Server -> current.destination.address?.let { here.key == PartyPresence.serverKey(it) } == true
            else -> here.kind == LocationKind.HostedWorld || (current.leading && here.kind == LocationKind.Singleplayer)
        }
        if (arrived) {
            respond(current, PlayResponse.Joined)
            finish(current, null)
            return
        }
        if (current.destination.kind == PlayDestinationKind.Server) followJoin(current, now)
        if (current.stage == Stage.CONNECTING && now - current.connectAt > JOIN_TIMEOUT_MS) failed(current, "Couldn't join ${label(current.destination)}")
    }

    private fun followJoin(current: Active, now: Long) {
        val where = label(current.destination)
        val ended = SessionRefresh.takeEndedAttempt()
        if (ended != null) {
            val failure = ended.failure
            when {
                failure == null -> failed(current, "Couldn't join $where")

                current.retries >= MAX_JOIN_RETRIES -> failed(current, loginFailureText(failure, where))

                else -> {
                    LOGGER.warn("Joining {} failed with {}; retrying", where, failure)
                    current.retries++
                    current.retry = ended.attempt
                    current.retryAt = now + JOIN_RETRY_DELAY_MS
                }
            }
            return
        }
        val attempt = current.retry ?: return
        if (now < current.retryAt || !SessionRefresh.refreshSettled()) return
        current.retry = null
        current.connectAt = now
        if (!SessionRefresh.reconnect(attempt)) failed(current, "Couldn't join $where")
    }

    private fun loginFailureText(failure: SessionRefresh.LoginFailure, where: String): String = when (failure) {
        SessionRefresh.LoginFailure.INVALID_SESSION -> "Your Minecraft session expired. Restart the game to join $where"
        SessionRefresh.LoginFailure.SERVERS_UNAVAILABLE -> "Minecraft's login servers aren't responding. Try $where again in a moment"
    }

    private fun failed(current: Active, message: String) {
        respond(current, PlayResponse.Failed, PlayReason.Other)
        current.check?.close()
        current.check = null
        current.stage = Stage.DONE
        current.message = message
    }
}
