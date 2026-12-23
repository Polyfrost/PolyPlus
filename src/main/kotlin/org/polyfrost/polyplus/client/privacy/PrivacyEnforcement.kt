package org.polyfrost.polyplus.client.privacy

import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.PolyPlusSentry
import org.polyfrost.polyplus.client.featured.FeaturedServers
import org.polyfrost.polyplus.client.features.BadMods
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.privacy.PrivacyConsent
import java.util.concurrent.atomic.AtomicBoolean

object PrivacyEnforcement {
    private val LOGGER = LogManager.getLogger("PolyPlus/Privacy")

    private val syncing = AtomicBoolean(false)

    private val bootstrapped = AtomicBoolean(false)

    fun initialize() {
        ConfigManager.addProfileChangeListener(ProfileSwitch)
        syncConfig()
    }

    // Consent belongs to the game directory, not to a OneConfig profile
    private object ProfileSwitch : ConfigManager.ProfileChangeListener {
        override fun onProfileChanged(newProfile: String) = Unit

        override fun onProfileOperationFinished() {
            syncConfig()
            FeaturedServers.applyConsent()
        }
    }

    fun apply() {
        val allowed = PrivacyConsent.allowsOnlineServices()
        LOGGER.info(
            "Applying privacy consent: state={}, launcherManaged={}, onlineServices={}",
            PrivacyConsent.state(),
            PrivacyConsent.managedByLauncher,
            if (allowed) "enabled" else "disabled",
        )
        applyCrashReports()
        PolyConnection.applyConsent()
        P2PSessionManager.applyConsent()
        FeaturedServers.applyConsent()

        if (allowed) {
            if (bootstrapped.compareAndSet(false, true)) {
                LOGGER.info("Consent granted; bootstrapping PolyPlus online services.")
                PolyPlusClient.refreshCosmetics()
            }
            BadMods.checkAsync()
        } else {
            bootstrapped.set(false)
        }
    }

    private fun applyCrashReports() {
        if (PrivacyConsent.allowsCrashReports()) PolyPlusSentry.initialize() else PolyPlusSentry.shutdown()
    }

    fun syncConfig() {
        syncing.set(true)
        try {
            PolyPlusConfig.acceptedLegalTerms = PrivacyConsent.allowsOnlineServices()
            PolyPlusConfig.crashReports = PrivacyConsent.crashReportsEnabled()
        } finally {
            syncing.set(false)
        }
    }

    /** Runs [load], which reads settings from files: a switch a profile saved earlier is no new answer */
    fun keepingConsent(load: () -> Unit) {
        syncing.set(true)
        try {
            load()
        } finally {
            syncConfig()
        }
    }

    fun onConfigChanged(accepted: Boolean) {
        if (syncing.get() || ConfigManager.isRebindingProfiles()) return
        if (accepted == PrivacyConsent.allowsOnlineServices()) return
        if (accepted) PrivacyConsent.accept() else PrivacyConsent.decline()
        apply()
    }

    fun onCrashReportsChanged(enabled: Boolean) {
        if (syncing.get() || ConfigManager.isRebindingProfiles()) return
        if (enabled == PrivacyConsent.crashReportsEnabled()) return
        PrivacyConsent.setCrashReportsEnabled(enabled)
        applyCrashReports()
    }

    fun acceptDocuments(terms: Int, privacy: Int) {
        PrivacyConsent.accept(terms, privacy)
        syncConfig()
        apply()
    }
}
