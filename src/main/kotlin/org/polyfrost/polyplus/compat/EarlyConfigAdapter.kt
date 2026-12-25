package org.polyfrost.polyplus.compat

import net.fabricmc.loader.api.LanguageAdapter
import net.fabricmc.loader.api.LanguageAdapterException
import net.fabricmc.loader.api.ModContainer
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.network.eos.EosFailureDiagnosis
import org.polyfrost.polyplus.client.network.eos.EosLowDescriptors
import org.polyfrost.polyplus.client.network.eos.EosNativeSupport
import org.polyfrost.polyplus.privacy.PrivacyConsent

// Fabric Loader instantiates it from fabric.mod.json
@Suppress("unused")
class EarlyConfigAdapter : LanguageAdapter {

    init {
        try {
            if (needsLowDescriptors()) EosLowDescriptors.hold()
        } catch (e: Throwable) {
            LogManager.getLogger(ID).warn("Could not hold low file descriptors for EOS", e)
        }
        try {
            ModConfigDefaults.applyEarly()
        } catch (e: Throwable) {
            val _ = runCatching {
                LogManager.getLogger(ID).warn("Could not apply the early mod defaults; they stay as they are", e)
            }
        }
    }

    private fun needsLowDescriptors(): Boolean =
        System.getProperty("os.name").startsWith("Mac") &&
            (EosFailureDiagnosis.openFileDescriptors() ?: 0L) >= MANY_FILES_AT_LAUNCH &&
            PrivacyConsent.state() != PrivacyConsent.State.DECLINED &&
            EosNativeSupport.unsupportedReason == null

    override fun <T> create(mod: ModContainer, value: String, type: Class<T>): T =
        throw LanguageAdapterException("$ID only exists to run before mixin bootstrapping; it cannot create $value")

    private companion object {
        const val ID = "polyplus-early"
        const val MANY_FILES_AT_LAUNCH = 450
    }
}
