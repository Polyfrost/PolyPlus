package org.polyfrost.polyplus.client.party

import gg.sona.eos.Eos
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.client.network.eos.EosNativeSupport
import org.polyfrost.polyplus.client.network.eos.EosRtcSupport
import org.polyfrost.polyplus.client.network.http.responses.VoiceProviderId
import org.polyfrost.polyplus.client.network.p2p.EosStatus
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.social.SupportNavigation
import org.polyfrost.polyplus.client.social.SupportTicketPrefill
import org.polyfrost.polyplus.client.utils.ClientPlatform

internal enum class VoiceHelpReason(val serializedName: String, val label: String) {
    ConnectFailed("connect_failed", "Couldn't connect to voice"),
    CantJoin("cant_join", "Can't join voice"),
    MicBlocked("mic_blocked", "Microphone blocked"),
    MicSilent("mic_silent", "Microphone silent"),
}

internal object VoiceHelp {
    private const val SVC_MOD_ID = "voicechat"
    private const val PROJECT_MOD_ID = "polyplus"
    private const val CATEGORY = "bug"
    private const val MILLIS_PER_SECOND = 1_000L
    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
    private const val MAC_MIC_SETTINGS = "x-apple.systempreferences:com.apple.preference.security?Privacy_Microphone"
    private const val WINDOWS_MIC_SETTINGS = "ms-settings:privacy-microphone"

    val canOpenMicSettings: Boolean
        get() = ClientPlatform.isWindows || ClientPlatform.isMac

    fun openMicSettings() {
        ClientPlatform.openUri(if (ClientPlatform.isMac) MAC_MIC_SETTINGS else WINDOWS_MIC_SETTINGS)
    }

    fun open(reason: VoiceHelpReason) {
        SupportNavigation.newTicket(SupportTicketPrefill(CATEGORY, PROJECT_MOD_ID, summary(reason)))
    }

    fun summary(reason: VoiceHelpReason): JsonObject {
        val ui = PartyVoice.ui.value
        val party = PartyRepository.party.value
        val diagnostics = PartyVoice.diagnostics()
        val partyProvider = party?.let(VoiceProviders::partyProvider)
        val provider = diagnostics.provider ?: VoiceProviders.of(partyProvider)
        val natives = nativesLoaded()
        return buildJsonObject {
            put("reason", reason.serializedName)
            provider?.let { put("provider", it.id.serializedName) }
            provider?.capabilities?.let { capabilities ->
                putJsonObject("capabilities") {
                    put("positional", capabilities.positional)
                    put("max_participants", capabilities.maxParticipants)
                    putJsonArray("platforms") { capabilities.platforms.sorted().forEach { add(JsonPrimitive(it)) } }
                    put("needs_account_link", capabilities.needsAccountLink)
                    put("e2ee", capabilities.e2ee)
                    put("mixes_locally", capabilities.mixesLocally)
                }
            }
            putJsonArray("providers") {
                VoiceProviders.all.forEach { candidate ->
                    addJsonObject {
                        put("id", candidate.id.serializedName)
                        val availability = candidate.availability()
                        put("available", availability == VoiceAvailability.Available)
                        (availability as? VoiceAvailability.Unavailable)?.let { put("reason", it.reason) }
                    }
                }
            }
            put("provider_mode", VoiceProviders.mode().name.lowercase())
            putJsonArray("preference") { VoiceProviders.preference().forEach { add(JsonPrimitive(it.serializedName)) } }
            partyProvider?.let { put("party_voice_provider", it.serializedName) }
            putJsonObject("connection") {
                put("in_voice", ui.inVoice)
                put("state", connectionState(ui))
                ui.transport?.let { put("transport", it.serializedName) }
                diagnostics.pending?.let { put("joining", it.id.serializedName) }
                put("rtc_joined", RtcVoice.joined)
                put("p2p_running", PartyMesh.running)
                put("waiting_for", ui.waiting)
                put("eos", eosState())
                (P2PSessionManager.status.value as? EosStatus.Failed)?.let { put("eos_failure", it.reason) }
            }
            diagnostics.lastErrorCode?.let { code ->
                putJsonObject("last_error") {
                    put("code", code)
                    diagnostics.lastErrorSource?.let { put("source", it) }
                    put("seconds_ago", (System.currentTimeMillis() - diagnostics.lastErrorAt) / MILLIS_PER_SECOND)
                }
            }
            put("input_device", PartyVoiceSettings.inputDevice().ifBlank { "default" })
            put("output_device", PartyVoiceSettings.outputDevice().ifBlank { "default" })
            put("mic_blocked", ui.micBlocked)
            put("mic_silent", ui.micSilent)
            put("os_mic_permission", micPermission(ui, diagnostics))
            putJsonObject("svc") {
                put("installed", runCatching { FabricLoader.getInstance().isModLoaded(SVC_MOD_ID) }.getOrDefault(false))
            }
            put("natives_loaded", natives)
            EosNativeSupport.unsupportedReason?.let { put("natives_unsupported", it) }
            if (natives) runCatching { Eos.version }.getOrNull()?.let { put("eos_sdk_version", it) }
            put("features", JsonArray(PolyConnection.FEATURES.map(::JsonPrimitive)))
        }
    }

    fun lines(summary: JsonObject): List<Pair<String, String>> {
        fun text(key: String, from: JsonObject = summary): String? = (from[key] as? JsonPrimitive)?.content
        fun flag(key: String): Boolean = text(key) == "true"
        val connection = summary["connection"] as? JsonObject
        val error = summary["last_error"] as? JsonObject
        val capabilities = summary["capabilities"] as? JsonObject
        val code = error?.let { text("code", it) }
        return listOf(
            "Voice provider" to providerLabel(text("provider")),
            "Positional audio" to if (capabilities?.let { text("positional", it) } == "true") "Yes" else "No",
            "Your pick" to (VoiceProviderMode.entries.firstOrNull { it.name.lowercase() == text("provider_mode") }?.label ?: "Automatic"),
            "Party voice" to providerLabel(text("party_voice_provider")),
            "Connection" to connectionLabel(connection?.let { text("state", it) }),
            "Last error" to (code?.let { errorLabel(it)?.let { label -> "$label ($it)" } ?: it } ?: "None"),
            "Where" to (error?.let { whereLabel(code, text("source", it)) } ?: "None"),
            "Microphone" to deviceLabel(text("input_device")),
            "Speakers" to deviceLabel(text("output_device")),
            "Mic didn't open" to if (flag("mic_blocked")) "Yes" else "No",
            "System mic access" to micAccessLabel(text("os_mic_permission")),
            "Simple Voice Chat" to if ((summary["svc"] as? JsonObject)?.let { text("installed", it) } == "true") "Installed" else "Not installed",
            "Epic voice" to if (flag("natives_loaded")) listOfNotNull(text("eos_sdk_version"), "loaded").joinToString(" · ") else "Not loaded",
            "Game features" to features(summary).size.toString(),
        )
    }

    fun draftLines(summary: JsonObject): List<Pair<String, String>> {
        fun text(key: String, from: JsonObject? = summary): String? = (from?.get(key) as? JsonPrimitive)?.content
        fun yesNo(key: String, from: JsonObject? = summary): String = if (text(key, from) == "true") "Yes" else "No"
        val capabilities = summary["capabilities"] as? JsonObject
        val connection = summary["connection"] as? JsonObject
        val error = summary["last_error"] as? JsonObject
        val code = text("code", error)
        val preference = (summary["preference"] as? JsonArray).orEmpty().map { providerLabel((it as? JsonPrimitive)?.content) }
        val standard = VoiceProviders.label(VoiceProviderId.EosRtc)
        val direct = VoiceProviders.label(VoiceProviderId.EosP2p)
        return buildList {
            add("Problem" to (VoiceHelpReason.entries.firstOrNull { it.serializedName == text("reason") }?.label ?: "Unknown"))
            add("Voice provider" to providerLabel(text("provider")))
            if (capabilities != null) {
                add("Positional audio" to yesNo("positional", capabilities))
                text("max_participants", capabilities)?.let { add("Max people" to it) }
                add("Platforms" to (capabilities["platforms"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.content }.joinToString(", ").ifEmpty { "None" })
                add("Needs a linked account" to yesNo("needs_account_link", capabilities))
                add("End-to-end encrypted" to yesNo("e2ee", capabilities))
                add("Mixed on this computer" to yesNo("mixes_locally", capabilities))
            }
            (summary["providers"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>().forEach { candidate ->
                val status = if (text("available", candidate) == "true") "Available" else text("reason", candidate) ?: "Not available"
                add("${providerLabel(text("id", candidate))} provider" to status)
            }
            add("Your pick" to (VoiceProviderMode.entries.firstOrNull { it.name.lowercase() == text("provider_mode") }?.label ?: "Automatic"))
            if (preference.isNotEmpty()) add("Your order" to preference.joinToString(", "))
            add("Party voice" to providerLabel(text("party_voice_provider")))
            add("Connection" to connectionLabel(text("state", connection)))
            add("In voice" to yesNo("in_voice", connection))
            text("transport", connection)?.let { transport ->
                add("Connected through" to (VoiceProviderId.entries.firstOrNull { it.transport?.serializedName == transport }?.let(VoiceProviders::label) ?: transport))
            }
            text("joining", connection)?.let { add("Joining" to providerLabel(it)) }
            add("$standard voice room" to if (text("rtc_joined", connection) == "true") "Joined" else "Not joined")
            add("$direct voice" to if (text("p2p_running", connection) == "true") "Running" else "Not running")
            text("waiting_for", connection)?.takeIf { it != "0" }?.let { add("Waiting on" to if (it == "1") "1 person" else "$it people") }
            add("Epic services" to eosLabel(text("eos", connection)))
            text("eos_failure", connection)?.let { add("Epic services error" to it) }
            add("Last error" to (code?.let { errorLabel(it)?.let { label -> "$label ($it)" } ?: it } ?: "None"))
            if (error != null) {
                add("Where" to whereLabel(code, text("source", error)))
                text("seconds_ago", error)?.toLongOrNull()?.let { add("When" to agoLabel(it)) }
            }
            add("Microphone" to deviceLabel(text("input_device")))
            add("Speakers" to deviceLabel(text("output_device")))
            add("Mic didn't open" to yesNo("mic_blocked"))
            add("Mic silent" to yesNo("mic_silent"))
            add("System mic access" to micAccessLabel(text("os_mic_permission")))
            add("Simple Voice Chat" to if (text("installed", summary["svc"] as? JsonObject) == "true") "Installed" else "Not installed")
            add("Epic voice" to if (text("natives_loaded") == "true") listOfNotNull(text("eos_sdk_version"), "loaded").joinToString(" · ") else "Not loaded")
            text("natives_unsupported")?.let { add("Why Epic voice can't load" to it) }
            add("Game features" to features(summary).joinToString(", ").ifEmpty { "None" })
        }
    }

    fun features(summary: JsonObject): List<String> =
        (summary["features"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()

    private fun connectionLabel(state: String?): String = when (state) {
        "not_in_voice" -> "Not in voice"
        "failed" -> "Couldn't connect"
        "connected" -> "Connected"
        "connecting" -> "Connecting"
        else -> "Unknown"
    }

    private fun errorLabel(code: String): String? = when (code) {
        "connect_timeout" -> "Timed out"
        "no_common_provider" -> "No shared voice"
        "mic_capture_failed" -> "Mic didn't open"
        "mic_silent" -> "Mic is silent"
        else -> null
    }

    private fun whereLabel(code: String?, source: String?): String = when {
        code == "connect_timeout" -> "Joining the voice room"
        source == "backend" -> "Picking a voice provider"
        source == "microphone" -> "Your microphone"
        source == "eos_rtc" -> "In the voice room"
        else -> source ?: "Unknown"
    }

    private fun eosLabel(state: String?): String = when (state) {
        "ready" -> "Ready"
        "connecting" -> "Connecting"
        "failed" -> "Failed"
        else -> "Unknown"
    }

    private fun agoLabel(seconds: Long): String = when {
        seconds < SECONDS_PER_MINUTE -> if (seconds == 1L) "1 second ago" else "$seconds seconds ago"
        seconds < SECONDS_PER_HOUR -> (seconds / SECONDS_PER_MINUTE).let { if (it == 1L) "1 minute ago" else "$it minutes ago" }
        else -> (seconds / SECONDS_PER_HOUR).let { if (it == 1L) "1 hour ago" else "$it hours ago" }
    }

    private fun deviceLabel(device: String?): String = device?.takeUnless { it == "default" } ?: "System default"

    private fun micAccessLabel(permission: String?): String = when (permission) {
        "granted" -> "Allowed"
        "not_heard" -> "Not heard yet"
        else -> "Unknown"
    }

    private fun providerLabel(id: String?): String {
        val provider = VoiceProviderId.entries.firstOrNull { it.serializedName == id } ?: return "None"
        return VoiceProviders.label(provider)
    }

    private fun connectionState(ui: PartyVoice.Ui): String = when {
        !ui.inVoice -> "not_in_voice"
        ui.connectFailed -> "failed"
        PartyMesh.running || RtcVoice.joined -> "connected"
        else -> "connecting"
    }

    private fun eosState(): String = when (P2PSessionManager.status.value) {
        EosStatus.Ready -> "ready"
        EosStatus.Connecting -> "connecting"
        is EosStatus.Failed -> "failed"
    }

    private fun nativesLoaded(): Boolean =
        EosNativeSupport.unsupportedReason == null && P2PSessionManager.activeBridge != null && runCatching { Eos.isInitialized }.getOrDefault(false)

    private fun micPermission(ui: PartyVoice.Ui, diagnostics: PartyVoice.Diagnostics): String = when {
        diagnostics.micHeard -> "granted"
        ui.micSilent && EosRtcSupport.isMac -> "not_heard"
        else -> "unknown"
    }
}
