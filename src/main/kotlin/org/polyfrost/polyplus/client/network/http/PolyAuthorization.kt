package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.libs.ktor.client.plugins.ClientRequestException
import org.polyfrost.polyplus.libs.ktor.client.plugins.ServerResponseException
import org.polyfrost.polyplus.libs.ktor.client.plugins.expectSuccess
import org.polyfrost.polyplus.libs.ktor.client.request.HttpRequestBuilder
import org.polyfrost.polyplus.libs.ktor.client.request.bearerAuth
import org.polyfrost.polyplus.libs.ktor.client.request.parameter
import org.polyfrost.polyplus.libs.ktor.client.request.post
import org.polyfrost.polyplus.libs.ktor.client.request.put
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.HttpHeaders
import org.polyfrost.polyplus.libs.ktor.http.HttpStatusCode
import org.polyfrost.polyplus.libs.ktor.http.contentType
import com.mojang.authlib.exceptions.InvalidCredentialsException
//? if > 1.8.9 {
import com.mojang.authlib.exceptions.MinecraftClientHttpException
import com.mojang.authlib.exceptions.UserBannedException
//?}
import kotlinx.serialization.Serializable
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.metadata.ModOrigin
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.language.I18n
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.BackendUrl
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinLibrary
import org.polyfrost.polyplus.client.host.HostWorldManager
import org.polyfrost.polyplus.client.network.http.responses.AuthResponse
import org.polyfrost.polyplus.client.privacy.OnlineServicesDisabledException
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import org.polyfrost.polyplus.privacy.PrivacyConsent
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

@OptIn(ExperimentalAtomicApi::class)
object PolyAuthorization {
    private val LOGGER = LogManager.getLogger()
    private val LOCK = Mutex()

    private const val TOKEN_TTL_MS = 2 * 60 * 60 * 1000L
    private const val REFRESH_MARGIN_MS = 5 * 60 * 1000L
    private const val LOGIN_GATE_TIMEOUT_MS = 30 * 1000L
    private const val JOIN_ATTEMPTS = 3
    private const val DEFAULT_RETRY_AFTER_MS = 60 * 1000L
    private const val MAX_RETRY_AFTER_MS = 5 * 60 * 1000L
    private const val JOIN_BACKOFF_BASE_MS = 30 * 1000L
    private const val JOIN_BACKOFF_MIN_MS = 1000L
    private const val JOIN_BACKOFF_MAX_MS = 10 * 60 * 1000L
    private const val JOIN_RATE_LIMIT_ATTEMPTS = 5
    private const val TOO_MANY_REQUESTS = 429

    private var cachedResponse: AuthResponse? = null
    private var cachedExpiresAtMs = 0L
    private var cachedProfileId: UUID? = null
    private var currentJob: Deferred<Authorized>? = null
    private var currentJobProfileId: UUID? = null
    private val modsReported = AtomicBoolean(false)

    @Volatile
    private var rejectedAccessToken: String? = null

    @Volatile
    private var bannedAccessToken: String? = null

    // OneLauncher hands over its token for the account it launched; used once, through /account/refresh
    private var handoff: Pair<UUID, String>? = launcherHandoff()

    @Volatile
    private var loginPausedUntilMs = 0L

    @Volatile
    private var joinBackoff: JoinBackoff? = null

    class SessionRejectedException : Exception("Mojang rejected the current session")

    class LoginPausedException(retryInMs: Long, val stopped: Boolean = false, val mojang: Boolean = false) :
        Exception(
            if (stopped) {
                "PolyPlus sign-in stopped after repeated Mojang rate limits; waiting for a retry or a new session"
            } else {
                "PolyPlus sign-in is rate limited; retrying in ${retryInMs / 1000}s"
            },
        )

    private class JoinBackoff(val accessToken: String, val failures: Int, val retryAtMs: Long, val stopped: Boolean)

    fun isSessionRejected(): Boolean =
        PolyPlusConfig.apiUrl != BackendUrl.LOCAL && rejectedAccessToken.let { it != null && it == localAccessToken() }

    fun isAccountBanned(): Boolean = isSessionRejected() && bannedAccessToken == rejectedAccessToken

    fun isSignInPaused(): Boolean = signInPause() != null

    fun isMojangLimited(): Boolean = signInPause()?.mojang == true

    fun isSignInBlocked(): Boolean = isSessionRejected() || isPausedNow()

    private fun isPausedNow(): Boolean {
        val now = System.currentTimeMillis()
        if (loginPausedUntilMs > now) return true
        val backoff = joinBackoff?.takeIf { it.accessToken == localAccessToken() } ?: return false
        return backoff.stopped || backoff.retryAtMs > now
    }

    fun resumeSignIn() {
        val backoff = joinBackoff ?: return
        if (backoff.stopped) joinBackoff = JoinBackoff(backoff.accessToken, backoff.failures, 0L, false)
    }

    private fun signInPause(): LoginPausedException? {
        val now = System.currentTimeMillis()
        if (loginPausedUntilMs > now) return LoginPausedException(loginPausedUntilMs - now)
        val backoff = joinBackoff?.takeIf { it.accessToken == localAccessToken() } ?: return null
        if (backoff.stopped) return LoginPausedException(0L, stopped = true, mojang = true)
        return if (backoff.retryAtMs > now) LoginPausedException(backoff.retryAtMs - now, mojang = true) else null
    }

    suspend fun current(): String {
        requireOnlineServices()

        val profileId = localProfileId()
        val job = LOCK.withLock {
            val cached = cachedResponse?.token?.takeIf { cachedProfileId == profileId }
            val now = System.currentTimeMillis()
            if (cached != null && now < cachedExpiresAtMs) return cached

            val fromLauncher = handoff?.takeIf { it.first == profileId }?.second
            if (fromLauncher != null) handoff = null
            val renewable = cached?.takeIf { now < cachedExpiresAtMs + REFRESH_MARGIN_MS } ?: fromLauncher
            currentJob?.takeIf { currentJobProfileId == profileId } ?: startAuthorization(profileId, renewable)
        }
        return job.await().response.token
    }

    /** A fresh Mojang-backed login, for when the current token was refused. */
    suspend fun refresh(): String {
        requireOnlineServices()

        val profileId = localProfileId()
        val job = LOCK.withLock {
            currentJob?.takeIf { currentJobProfileId == profileId } ?: startAuthorization(profileId, null)
        }
        return job.await().response.token
    }

    suspend fun reset() {
        LOCK.withLock {
            cachedResponse = null
            cachedExpiresAtMs = 0L
            cachedProfileId = null
            currentJob = null
            currentJobProfileId = null
        }
    }

    private fun requireOnlineServices() {
        if (!PrivacyConsent.allowsOnlineServices()) {
            throw OnlineServicesDisabledException("${PolyPlusConfig.apiUrl}/account/login")
        }
    }

    private fun localProfileId(): UUID? =
        runCatching { Minecraft.getInstance().user.profileId }.getOrNull()

    private fun localAccessToken(): String? = runCatching {
        //? if > 1.8.9 {
        Minecraft.getInstance().user.accessToken
        //?} else {
        /*Minecraft.getInstance().session.accessToken
        *///?}
    }.getOrNull()

    // Must be called with LOCK held
    private fun startAuthorization(profileId: UUID?, renewable: String?): Deferred<Authorized> {
        lateinit var job: Deferred<Authorized>
        job = PolyPlusClient.SCOPE.async(start = CoroutineStart.LAZY) {
            try {
                (renewable?.let { renew(it) } ?: authorize()).also {
                    signedIn(it)
                    LOCK.withLock {
                        cachedResponse = it.response
                        cachedProfileId = it.profileId
                        cachedExpiresAtMs = System.currentTimeMillis() + TOKEN_TTL_MS - REFRESH_MARGIN_MS
                    }
                }
            } finally {
                withContext(NonCancellable) {
                    LOCK.withLock {
                        if (currentJob === job) {
                            currentJob = null
                            currentJobProfileId = null
                        }
                    }
                }
            }
        }
        currentJob = job
        currentJobProfileId = profileId
        job.start()
        return job
    }

    /** Swaps a still-valid token for a new one without asking Mojang; null when the backend wants a real login. */
    private suspend fun renew(token: String): Authorized? {
        val profileId = localProfileId() ?: return null
        val response = PolyPlusClient.HTTP.post("${PolyPlusConfig.apiUrl}/account/refresh") {
            bearerAuth(token)
            clientParameters()
        }
        // 401 once the login is too old; any 4xx (an older backend without /refresh) falls back too
        if (response.status.value in 400..499) {
            LOGGER.info("PolyPlus token could not be refreshed (HTTP {}); signing in again", response.status.value)
            return null
        }
        return Authorized(profileId, response.bodyOrThrow<AuthResponse>())
    }

    private suspend fun authorize(): Authorized {
        signInPause()?.let { throw it }
        return joinAndLogin()
    }

    private suspend fun joinAndLogin(): Authorized = withSessionJoinRetry { joined ->
        val user = Minecraft.getInstance().user
        val profileId = user.profileId
        val playerName = user.name
        val serverId = generateServerId()
        if (PolyPlusConfig.apiUrl != BackendUrl.LOCAL) {
            //? if > 1.8.9 {
            val accessToken = user.accessToken.orEmpty()
            //?} else {
            /*val accessToken = localAccessToken().orEmpty()
            *///?}
            if (accessToken == rejectedAccessToken) throw SessionRejectedException()
            if (authorizeSessionService(serverId, profileId, accessToken)) joined()
        }
        try {
            login(serverId, profileId, playerName)
        } catch (rejected: ClientRequestException) {
            if (rejected.response.status != HttpStatusCode.Unauthorized) throw rejected
            throw SessionVerificationException(rejected)
        }
    }

    internal class SessionVerificationException(override val cause: Throwable) : Exception(cause)

    internal suspend fun <T> withSessionJoinRetry(block: suspend (joined: () -> Unit) -> T): T {
        val deadline = System.currentTimeMillis() + LOGIN_GATE_TIMEOUT_MS
        var attempt = 0
        while (true) {
            attempt++
            var joined = false
            var generation = 0
            try {
                val remaining = (deadline - System.currentTimeMillis()).coerceAtLeast(0L)
                return MinecraftLoginGate.whileNotLoggingIn(remaining) {
                    generation = MinecraftLoginGate.failOpenGeneration
                    block { joined = true }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (refused: SessionVerificationException) {
                if (!joined ||
                    MinecraftLoginGate.failOpenGeneration == generation ||
                    attempt >= JOIN_ATTEMPTS ||
                    System.currentTimeMillis() >= deadline
                ) {
                    throw refused.cause
                }
                LOGGER.warn("A login replaced the pending session-service join; retrying authorization", refused.cause)
            }
        }
    }

    private suspend fun login(serverId: String, profileId: UUID, playerName: String): Authorized {
        val response = try {
            PolyPlusClient.HTTP
                .post("${PolyPlusConfig.apiUrl}/account/login") {
                    expectSuccess = true
                    if (PolyPlusConfig.apiUrl == BackendUrl.LOCAL) {
                        parameter("player", profileId.toString())
                    }
                    parameter("server_id", serverId)
                    parameter("username", playerName)
                    clientParameters()
                }
                .bodyOrThrow<AuthResponse>()
        } catch (unavailable: ServerResponseException) {
            if (unavailable.response.status == HttpStatusCode.ServiceUnavailable) {
                pauseLogins(unavailable.response.headers[HttpHeaders.RetryAfter])
            }
            throw unavailable
        }
        LOGGER.info("Successfully authorized as $playerName")
        return Authorized(profileId, response)
    }

    private fun pauseLogins(retryAfter: String?) {
        val pauseMs = retryAfter?.toLongOrNull()?.times(1000)?.coerceIn(0, MAX_RETRY_AFTER_MS)
            ?: DEFAULT_RETRY_AFTER_MS
        loginPausedUntilMs = System.currentTimeMillis() + pauseMs
        LOGGER.warn("PolyPlus sign-in is rate limited by Mojang; waiting {} ms before trying again", pauseMs)
    }

    private fun signedIn(authorized: Authorized) {
        if (modsReported.compareAndSet(false, true)) {
            PolyPlusClient.SCOPE.launch(Dispatchers.IO) { reportMods(authorized.response.token) }
        }
        SkinLibrary.onSignedIn(authorized.profileId)
    }

    private fun HttpRequestBuilder.clientParameters() {
        parameter("client_version", PolyPlusConstants.VERSION)
        parameter("minecraft_version", minecraftVersion())
        parameter("loader", LOADER)
        parameter("os", System.getProperty("os.name") ?: "unknown")
        parameter("os_version", System.getProperty("os.version") ?: "unknown")
        parameter("java_version", System.getProperty("java.version") ?: "unknown")
    }

    private fun launcherHandoff(): Pair<UUID, String>? {
        val token = System.getenv("POLYPLUS_TOKEN")?.takeIf { it.isNotBlank() } ?: return null
        val profile = System.getenv("POLYPLUS_TOKEN_PROFILE")
            ?.let { runCatching { UUID.fromString(it) }.getOrNull() } ?: return null
        return profile to token
    }

    @Serializable
    private class ModsReport(val mods: Map<String, String>)

    private suspend fun reportMods(token: String) {
        val mods = FabricLoader.getInstance().allMods
            .filter { it.containingMod.isEmpty && it.origin.kind == ModOrigin.Kind.PATH }
            .associate { it.metadata.id to it.metadata.version.friendlyString }
        runSuspendCatching {
            PolyPlusClient.HTTP.put("${PolyPlusConfig.apiUrl}/account/mods") {
                expectSuccess = true
                bearerAuth(token)
                contentType(ContentType.Application.Json)
                setBody(ModsReport(mods))
            }
        }.onFailure { LOGGER.warn("Failed to report installed mods", it) }
    }

    private const val LOADER =
        //? if fabric || ornithe {
        "fabric"
    //?} else {
    /*"neoforge"
    *///?}

    private fun minecraftVersion(): String =
        runCatching { HostWorldManager.clientVersionName }.getOrDefault("unknown")

    private fun generateServerId(): String {
        val chars = ('a'..'z') + ('A'..'Z')
        return (0..<32).joinToString("") { "${chars.random()}" }
    }

    private fun authorizeSessionService(serverId: String, profileId: UUID, accessToken: String): Boolean {
        try {
            //? if > 1.8.9 {
            Minecraft.getInstance().
                //?if >= 1.21.10 {
             services().sessionService
            //?} else {
                /*minecraftSessionService
            *///?}
                .joinServer(profileId, accessToken, serverId)
            //?} else {
            /*val mc = Minecraft.getInstance()
            mc.sessionService.joinServer(mc.session.profile, accessToken, serverId)
            *///?}
        } catch (_: InvalidCredentialsException) {
            LOGGER.warn("Mojang rejected this session (offline account or expired token); PolyPlus sign-in waits for a new one")
            rejectedAccessToken = accessToken
            throw SessionRejectedException()
        //? if > 1.8.9 {
        } catch (_: UserBannedException) {
            LOGGER.warn("Mojang has banned this account from multiplayer; PolyPlus can't sign in")
            bannedAccessToken = accessToken
            rejectedAccessToken = accessToken
            throw SessionRejectedException()
        //?}
        } catch (e: Exception) {
            if (isRateLimited(e)) throw joinRateLimited(accessToken, e)
            LOGGER.error("Failed to authenticate with Mojang", e)
            return false
        }
        joinBackoff = null
        return true
    }

    private fun isRateLimited(error: Throwable): Boolean = generateSequence(error) { it.cause }.any { cause ->
        //? if > 1.8.9 {
        if ((cause as? MinecraftClientHttpException)?.status == TOO_MANY_REQUESTS) return@any true
        //?}
        val message = cause.message.orEmpty()
        message.contains("too many requests", ignoreCase = true) || message.contains("Status: $TOO_MANY_REQUESTS")
    }

    //? if >= 26.2 {
    private fun retryAfterMs(error: Throwable): Long? =
        generateSequence(error) { it.cause }
            .filterIsInstance<MinecraftClientHttpException>()
            .firstNotNullOfOrNull { it.retryAfter.orElse(null)?.toMillis() }
    //?}

    private fun joinRateLimited(accessToken: String, error: Throwable): LoginPausedException {
        val failures = (joinBackoff?.takeIf { it.accessToken == accessToken }?.failures ?: 0) + 1
        val stopped = failures >= JOIN_RATE_LIMIT_ATTEMPTS
        val backoffMs = JOIN_BACKOFF_BASE_MS shl (failures - 1).coerceAtMost(JOIN_RATE_LIMIT_ATTEMPTS)
        //? if >= 26.2 {
        val waitMs = (retryAfterMs(error) ?: backoffMs).coerceIn(JOIN_BACKOFF_MIN_MS, JOIN_BACKOFF_MAX_MS)
        //?} else {
        /*val waitMs = backoffMs.coerceIn(JOIN_BACKOFF_MIN_MS, JOIN_BACKOFF_MAX_MS)
        *///?}
        joinBackoff = JoinBackoff(accessToken, failures, System.currentTimeMillis() + waitMs, stopped)
        if (stopped) {
            LOGGER.warn("Mojang rate limited PolyPlus sign-in {} times in a row ({}); waiting for a retry or a new session", failures, error.message)
            return LoginPausedException(0L, stopped = true, mojang = true)
        }
        LOGGER.warn("Mojang rate limited PolyPlus sign-in ({}); trying again in {} ms", error.message, waitMs)
        return LoginPausedException(waitMs, mojang = true)
    }

    private class Authorized(val profileId: UUID, val response: AuthResponse)
}

fun Throwable.isSignInBlocked(): Boolean = generateSequence(this) { it.cause }.any {
    it is PolyAuthorization.SessionRejectedException || it is PolyAuthorization.LoginPausedException
}

/** Why the sign-in behind this error was held back, ready to show; null when the error is about something else. */
fun Throwable.signInBlockedText(): String? = when {
    !isSignInBlocked() -> null
    PolyAuthorization.isAccountBanned() -> I18n.get("polyplus.signIn.banned")
    PolyAuthorization.isMojangLimited() -> I18n.get("polyplus.signIn.limited")
    else -> "Couldn't sign in to PolyPlus. Try again in a moment."
}
