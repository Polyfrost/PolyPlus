package org.polyfrost.polyplus.privacy

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

object PrivacyConsent {
    private val LOGGER = LogManager.getLogger("PolyPlus/Privacy")

    enum class State { UNSET, ACCEPTED, DECLINED }

    // we cannot use PolyPlusClient's Json instance here because this is read during pre-launch
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Serializable
    private data class Stored(
        val state: String = "unset",
        @SerialName("terms_version") val termsVersion: Int = 0,
        @SerialName("privacy_version") val privacyVersion: Int = 0,
        @SerialName("recorded_at") val recordedAt: Long = 0,
        @SerialName("crash_reports") val crashReports: Boolean = true,
        @SerialName("crash_reports_since") val crashReportsSince: Long = 0,
    )

    private val lock = Any()

    @Volatile
    private var loaded = false

    @Volatile
    private var state: State = State.UNSET

    @Volatile
    private var termsVersion: Int = 0

    @Volatile
    private var privacyVersion: Int = 0

    @Volatile
    private var recordedAt: Long = 0

    @Volatile
    private var crashReports: Boolean = true

    /** Crashes from before this time happened while reports were off and must never be sent. */
    @Volatile
    var crashReportsSince: Long = 0
        private set

    @Volatile
    private var latestTermsVersion: Int = 0

    @Volatile
    private var latestPrivacyVersion: Int = 0

    private val file: File
        get() = File(FabricLoader.getInstance().gameDir.toFile(), "polyplus/privacy.json")

    val managedByLauncher: Boolean
        get() = LauncherEnvironment.isOneClient && LauncherEnvironment.launcherAcceptedTerms() != false

    fun state(): State {
        if (!loaded) load()
        return state
    }

    fun needsPrompt(): Boolean = !managedByLauncher && when (state()) {
        State.UNSET -> true
        State.ACCEPTED -> termsVersion < latestTermsVersion || privacyVersion < latestPrivacyVersion
        State.DECLINED -> false
    }

    // records the newest published document versions so an older acceptance triggers a new prompt
    fun publishedVersions(terms: Int, privacy: Int) {
        latestTermsVersion = terms
        latestPrivacyVersion = privacy
    }

    @JvmStatic
    fun allowsOnlineServices(): Boolean = when (state()) {
        State.ACCEPTED -> true
        State.DECLINED -> false
        State.UNSET -> managedByLauncher
    }

    // stored here because Sentry starts during pre-launch, before OneConfig is loaded
    fun crashReportsEnabled(): Boolean {
        if (!loaded) load()
        return crashReports
    }

    fun allowsCrashReports(): Boolean = crashReportsEnabled() && allowsOnlineServices()

    fun setCrashReportsEnabled(enabled: Boolean) {
        if (!loaded) load()
        synchronized(lock) {
            if (enabled && !crashReports) crashReportsSince = System.currentTimeMillis()
            crashReports = enabled
            save()
        }
    }

    fun accept(terms: Int = latestTermsVersion, privacy: Int = latestPrivacyVersion) {
        if (!loaded) load()
        synchronized(lock) {
            state = State.ACCEPTED
            if (terms > 0) termsVersion = terms
            if (privacy > 0) privacyVersion = privacy
            recordedAt = System.currentTimeMillis()
            save()
        }
    }

    fun decline() {
        if (!loaded) load()
        synchronized(lock) {
            state = State.DECLINED
            recordedAt = System.currentTimeMillis()
            save()
        }
    }

    private fun load() {
        synchronized(lock) {
            if (loaded) return
            loaded = true
            val stored = runCatching {
                file.takeIf { it.isFile }?.readText()?.let { json.decodeFromString<Stored>(it) }
            }.getOrNull() ?: return
            state = when (stored.state.lowercase()) {
                "accepted" -> State.ACCEPTED
                "declined" -> State.DECLINED
                else -> State.UNSET
            }
            termsVersion = stored.termsVersion
            privacyVersion = stored.privacyVersion
            recordedAt = stored.recordedAt
            crashReports = stored.crashReports
            crashReportsSince = stored.crashReportsSince
        }
    }

    private fun save() {
        val _ = runCatching {
            val target = file
            target.parentFile?.mkdirs()
            val temp = File(target.path + ".tmp")
            temp.writeText(
                json.encodeToString(
                    Stored(state.name.lowercase(), termsVersion, privacyVersion, recordedAt, crashReports, crashReportsSince),
                ),
            )
            Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }.onFailure { LOGGER.error("Could not save privacy choices; they will be lost on restart", it) }
    }
}
