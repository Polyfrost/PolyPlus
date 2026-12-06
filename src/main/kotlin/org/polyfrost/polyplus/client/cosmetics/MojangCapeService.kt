package org.polyfrost.polyplus.client.cosmetics

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.polyfrost.polyplus.libs.ktor.client.call.body
import org.polyfrost.polyplus.libs.ktor.client.request.delete
import org.polyfrost.polyplus.libs.ktor.client.request.get
import org.polyfrost.polyplus.libs.ktor.client.request.put
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.client.statement.HttpResponse
import org.polyfrost.polyplus.libs.ktor.client.statement.bodyAsBytes
import org.polyfrost.polyplus.libs.ktor.client.statement.bodyAsText
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.HttpHeaders
import org.polyfrost.polyplus.libs.ktor.http.HttpMethod
import org.polyfrost.polyplus.libs.ktor.http.HttpStatusCode
import org.polyfrost.polyplus.libs.ktor.http.contentType
import org.polyfrost.polyplus.libs.ktor.http.isSuccess
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import net.minecraft.resources.Identifier
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.cosmetics.MojangAuth.PROFILE_URL
import org.polyfrost.polyplus.client.cosmetics.MojangAuth.accessToken
import org.polyfrost.polyplus.client.cosmetics.MojangAuth.authorize
import org.polyfrost.polyplus.client.cosmetics.assets.RemoteTextures
import org.polyfrost.polyplus.client.cosmetics.colors.writeAtomically
import org.polyfrost.polyplus.client.cosmetics.outfits.OutfitLibrary
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import java.io.ByteArrayInputStream
import java.nio.file.Files
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO

data class MojangCape(val id: String, val name: String, val url: String, val active: Boolean) {
    val textureHash: String get() = url.substringAfterLast('/')
}

sealed interface MojangCapeState {
    data object Idle : MojangCapeState
    data object Loading : MojangCapeState
    data class Loaded(val capes: List<MojangCape>) : MojangCapeState
    data class Unavailable(val reason: String) : MojangCapeState
}

class MojangCapeException(message: String) : Exception(message)

object MojangCapeService {
    private val LOGGER = LogManager.getLogger("polyplus/mojang-capes")

    private const val ACTIVE_CAPE_URL = "$PROFILE_URL/capes/active"
    private const val SIGNED_OUT_MESSAGE = "Sign in with a Microsoft account to choose a Minecraft cape."
    private const val EXPIRED_MESSAGE = "Your Minecraft login has expired. Restart your launcher or sign in again."
    private const val NO_JAVA_MESSAGE = "This account doesn't own Minecraft: Java Edition."
    private const val UNREACHABLE_MESSAGE = "Couldn't reach Minecraft's servers."
    private const val SERVER_ERROR_MESSAGE = "Minecraft's servers are having trouble. Try again later."
    private const val LOAD_FAILED_MESSAGE = "Couldn't load your Minecraft capes."
    private const val CHANGE_FAILED_MESSAGE = "Minecraft couldn't use that cape."
    private const val NOT_OWNED_MESSAGE = "This account doesn't own that cape."
    private const val NOT_OWNED_API_ERROR = "profile does not own cape"
    private const val TEXTURE_RETRY_MS = 60_000L
    private const val FRESH_MS = 5_000L
    private const val BACKOFF_BASE_MS = 15_000L
    private const val BACKOFF_MIN_MS = 1_000L
    private const val BACKOFF_MAX_MS = 600_000L
    private const val BACKOFF_MAX_STEP = 6
    private const val MS_PER_SECOND = 1_000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val MAX_ERROR_LENGTH = 160
    private const val CAPE_LIST_FILE = "capes.json"

    private val requestLock = Mutex()
    private val textures = ConcurrentHashMap<String, Identifier>()
    private val downloading = ConcurrentHashMap.newKeySet<String>()
    private val retryAt = ConcurrentHashMap<String, Long>()
    private val cacheDir = CosmeticAssetCache.baseDir.toPath().resolve("mojang")

    var state by mutableStateOf<MojangCapeState>(MojangCapeState.Idle)
        private set

    var busy by mutableStateOf(false)
        private set

    var textureVersion by mutableIntStateOf(0)
        private set

    internal fun onTexturesReleased() {
        textureVersion++
    }

    @Volatile
    private var changedThisSession = false

    @Volatile
    private var loadedFor: UUID? = null

    @Volatile
    private var refreshJob: Deferred<Result<List<MojangCape>>>? = null

    @Volatile
    private var fetchedAt = 0L

    @Volatile
    private var backoffUntil = 0L

    @Volatile
    private var backoffStep = 0

    private var capeListCache: MutableMap<String, List<CachedCape>>? = null

    suspend fun refreshIfNeeded() {
        val stale = loadedFor != null && loadedFor != ClientPlatform.localPlayerUuid()
        if (stale || fetchedAt == 0L || state is MojangCapeState.Idle || state is MojangCapeState.Unavailable) refresh()
    }

    suspend fun refresh(): Result<List<MojangCape>> {
        val job = synchronized(this) {
            rateLimited()?.let { return it }
            freshCapes()?.let { return Result.success(it) }
            refreshJob?.takeIf { it.isActive } ?: PolyPlusClient.SCOPE.async {
                requestLock.withLock {
                    rateLimited() ?: run {
                        val owner = ClientPlatform.localPlayerUuid()
                        restoreSavedCapes(owner)
                        if (state !is MojangCapeState.Loaded || loadedFor != owner) state = MojangCapeState.Loading
                        try {
                            request { token -> PolyPlusClient.HTTP.get(PROFILE_URL) { authorize(token) } }
                        } finally {
                            if (state is MojangCapeState.Loading) state = MojangCapeState.Idle
                        }
                    }
                }
            }.also { refreshJob = it }
        }
        return job.await()
    }

    suspend fun select(capeId: String): Result<List<MojangCape>> = mutate { token ->
        PolyPlusClient.HTTP.put(ACTIVE_CAPE_URL) {
            authorize(token)
            contentType(ContentType.Application.Json)
            setBody(SelectCapeRequest(capeId))
        }
    }

    suspend fun clear(): Result<List<MojangCape>> = mutate { token ->
        PolyPlusClient.HTTP.delete(ACTIVE_CAPE_URL) { authorize(token) }
    }

    fun isLoaded(): Boolean = localCapes() != null

    fun activeCape(): MojangCape? = localCapes()?.firstOrNull { it.active }

    private fun localCapes(): List<MojangCape>? {
        if (fetchedAt == 0L) return null
        val capes = (state as? MojangCapeState.Loaded)?.capes ?: return null
        val owner = loadedFor ?: return null
        return capes.takeIf { owner == runCatching { ClientPlatform.localPlayerUuid() }.getOrNull() }
    }

    fun texture(cape: MojangCape): Identifier? {
        val hash = cape.textureHash
        val location = textures[hash]
        if (location != null && RemoteTextures.isRegistered(texturePath(hash))) return location
        load(cape)
        return null
    }

    @JvmStatic
    fun localCapeTexture(): Identifier? = activeCape()?.let(::texture)

    @JvmStatic
    fun localCapeHidden(): Boolean = localCapes()?.none { it.active } == true

    @JvmStatic
    fun overridesLocalCape(uuid: UUID): Boolean =
        changedThisSession && state is MojangCapeState.Loaded && uuid == loadedFor && uuid == ClientPlatform.localPlayerUuid()

    fun failureMessage(error: Throwable): String = when (error) {
        is MojangCapeException -> error.message ?: SIGNED_OUT_MESSAGE
        else -> UNREACHABLE_MESSAGE
    }

    private suspend fun mutate(call: suspend (String) -> HttpResponse): Result<List<MojangCape>> =
        requestLock.withLock {
            rateLimited()?.let { return@withLock it }
            busy = true
            try {
                request(call).onSuccess { capes ->
                    changedThisSession = true
                    OutfitLibrary.onMojangCapeChanged(capes.firstOrNull { it.active }?.id)
                }
            } finally {
                busy = false
            }
        }

    private suspend fun request(call: suspend (String) -> HttpResponse): Result<List<MojangCape>> {
        val owner = ClientPlatform.localPlayerUuid()
        val result = runSuspendCatching {
            val token = accessToken() ?: throw MojangCapeException(SIGNED_OUT_MESSAGE)
            val response = call(token)
            ensureSuccess(response)
            response.body<ProfileResponse>().capes.map { it.toCape() }
        }
        val capes = result.getOrElse { error ->
            LOGGER.warn("Minecraft cape request failed", error)
            if (state !is MojangCapeState.Loaded) state = MojangCapeState.Unavailable(failureMessage(error))
            return result
        }
        if (loadedFor != owner) changedThisSession = false
        loadedFor = owner
        fetchedAt = System.currentTimeMillis()
        backoffStep = 0
        state = MojangCapeState.Loaded(capes)
        capes.forEach(::texture)
        saveCapes(owner, capes)
        return result
    }

    private suspend fun ensureSuccess(response: HttpResponse) {
        val status = response.status
        if (status.isSuccess()) return
        val read = response.call.request.method == HttpMethod.Get
        throw MojangCapeException(
            when {
                status == HttpStatusCode.Unauthorized || status == HttpStatusCode.Forbidden -> EXPIRED_MESSAGE
                status == HttpStatusCode.NotFound && read -> NO_JAVA_MESSAGE
                status == HttpStatusCode.TooManyRequests -> rateLimitMessage(startBackoff(response.headers[HttpHeaders.RetryAfter]))
                status.value >= HttpStatusCode.InternalServerError.value -> SERVER_ERROR_MESSAGE
                else -> apiErrorMessage(response) ?: if (read) LOAD_FAILED_MESSAGE else CHANGE_FAILED_MESSAGE
            },
        )
    }

    private suspend fun apiErrorMessage(response: HttpResponse): String? {
        val text = runSuspendCatching { response.bodyAsText() }.getOrNull() ?: return null
        val message = runCatching { PolyPlusClient.JSON.decodeFromString(ErrorResponse.serializer(), text).errorMessage }
            .getOrNull()
            ?.lineSequence()
            ?.firstOrNull()
            ?.trim()
            ?.take(MAX_ERROR_LENGTH)
            ?.takeIf { it.isNotEmpty() }
            ?: return null
        LOGGER.warn("Minecraft rejected a cape request with {}: {}", response.status.value, message)
        if (message.equals(NOT_OWNED_API_ERROR, ignoreCase = true)) return NOT_OWNED_MESSAGE
        val sentence = message.replaceFirstChar { it.uppercaseChar() }
        return if (sentence.last() in ".!?") sentence else "$sentence."
    }

    private fun freshCapes(): List<MojangCape>? =
        localCapes()?.takeIf { System.currentTimeMillis() - fetchedAt < FRESH_MS }

    private fun rateLimited(): Result<List<MojangCape>>? {
        val wait = backoffUntil - System.currentTimeMillis()
        return if (wait > 0) Result.failure(MojangCapeException(rateLimitMessage(wait))) else null
    }

    private fun startBackoff(retryAfter: String?): Long {
        val step = backoffStep
        backoffStep = (step + 1).coerceAtMost(BACKOFF_MAX_STEP)
        val wait = (retryAfterMs(retryAfter) ?: (BACKOFF_BASE_MS shl step)).coerceIn(BACKOFF_MIN_MS, BACKOFF_MAX_MS)
        backoffUntil = System.currentTimeMillis() + wait
        LOGGER.warn("Minecraft is rate limiting cape requests, pausing them for {} ms", wait)
        return wait
    }

    private fun retryAfterMs(value: String?): Long? {
        val text = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        text.toLongOrNull()?.let { return it * MS_PER_SECOND }
        return runCatching {
            ZonedDateTime.parse(text, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - System.currentTimeMillis()
        }.getOrNull()
    }

    private fun rateLimitMessage(waitMs: Long): String {
        val seconds = ((waitMs + MS_PER_SECOND - 1) / MS_PER_SECOND).coerceAtLeast(1L)
        val minutes = (seconds + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE
        val wait = when {
            seconds == 1L -> "1 second"
            seconds < SECONDS_PER_MINUTE -> "$seconds seconds"
            minutes == 1L -> "a minute"
            else -> "$minutes minutes"
        }
        return "Minecraft is limiting cape requests. Try again in $wait."
    }

    private suspend fun restoreSavedCapes(owner: UUID) {
        if (loadedFor == owner && state is MojangCapeState.Loaded) return
        val capes = savedCapeLists()[owner.toString()]?.map { it.toCape() } ?: return
        if (loadedFor != owner) changedThisSession = false
        loadedFor = owner
        fetchedAt = 0L
        state = MojangCapeState.Loaded(capes)
        capes.forEach(::texture)
    }

    private suspend fun saveCapes(owner: UUID, capes: List<MojangCape>) {
        val lists = savedCapeLists()
        val entry = capes.map { CachedCape(it.id, it.name, it.url, it.active) }
        if (lists[owner.toString()] == entry) return
        lists[owner.toString()] = entry
        val text = PolyPlusClient.JSON.encodeToString(SavedCapes.serializer(), SavedCapes(lists.toMap()))
        withContext(Dispatchers.IO) {
            runCatching { writeAtomically(cacheDir.resolve(CAPE_LIST_FILE).toFile(), text) }
                .onFailure { LOGGER.warn("Failed to save the Minecraft cape list", it) }
        }
    }

    private suspend fun savedCapeLists(): MutableMap<String, List<CachedCape>> =
        capeListCache ?: withContext(Dispatchers.IO) {
            val file = cacheDir.resolve(CAPE_LIST_FILE)
            runCatching {
                if (!Files.isRegularFile(file)) return@runCatching emptyMap()
                PolyPlusClient.JSON.decodeFromString(SavedCapes.serializer(), file.toFile().readText()).profiles
            }.onFailure { LOGGER.warn("Failed to read the saved Minecraft cape list", it) }
                .getOrNull()
                .orEmpty()
                .toMutableMap()
        }.also { capeListCache = it }

    private fun load(cape: MojangCape) {
        val hash = cape.textureHash
        if (hash.isBlank() || System.currentTimeMillis() < (retryAt[hash] ?: 0L) || !downloading.add(hash)) return
        PolyPlusClient.SCOPE.launch {
            val file = cacheDir.resolve("$hash.png")
            runSuspendCatching {
                if (!Files.isRegularFile(file)) {
                    val response = PolyPlusClient.HTTP.get(cape.url)
                    if (!response.status.isSuccess()) throw MojangCapeException("Cape texture request returned ${response.status}")
                    val bytes = response.bodyAsBytes()
                    withContext(Dispatchers.IO) {
                        if (ImageIO.read(ByteArrayInputStream(bytes)) == null) throw MojangCapeException("Cape texture isn't an image")
                        Files.createDirectories(cacheDir)
                        Files.write(file, bytes)
                    }
                }
                RemoteTextures.register(texturePath(hash), file, keepOnReset = true)
                textures[hash] = location(hash)
                retryAt.remove(hash)
                downloading.remove(hash)
                textureVersion++
            }.onFailure {
                LOGGER.warn("Failed to load the texture for Minecraft cape {}", cape.name, it)
                retryAt[hash] = System.currentTimeMillis() + TEXTURE_RETRY_MS
                downloading.remove(hash)
                withContext(Dispatchers.IO) { runCatching { Files.deleteIfExists(file) } }
                PolyPlusClient.SCOPE.launch {
                    delay(TEXTURE_RETRY_MS)
                    textureVersion++
                }
            }
        }
    }

    private fun location(hash: String): Identifier =
        Identifier.fromNamespaceAndPath(PolyPlusConstants.ID, "mojang_cape/$hash")

    private fun texturePath(hash: String): Identifier {
        //? if >= 1.21.10 {
        return Identifier.fromNamespaceAndPath(PolyPlusConstants.ID, "textures/mojang_cape/$hash.png")
        //?} else {
        /*return location(hash)
        *///?}
    }

    @Serializable
    private data class ProfileResponse(val capes: List<CapeResponse> = emptyList())

    @Serializable
    private data class CapeResponse(
        val id: String,
        val state: String = "",
        val url: String = "",
        val alias: String = "",
    ) {
        fun toCape(): MojangCape = MojangCape(
            id = id,
            name = alias.ifBlank { "Minecraft cape" },
            url = url,
            active = state.equals("ACTIVE", ignoreCase = true),
        )
    }

    @Serializable
    private data class SelectCapeRequest(val capeId: String)

    @Serializable
    private data class ErrorResponse(val errorMessage: String = "")

    @Serializable
    private data class SavedCapes(val profiles: Map<String, List<CachedCape>> = emptyMap())

    @Serializable
    private data class CachedCape(val id: String, val name: String, val url: String, val active: Boolean) {
        fun toCape(): MojangCape = MojangCape(id, name, url, active)
    }
}
