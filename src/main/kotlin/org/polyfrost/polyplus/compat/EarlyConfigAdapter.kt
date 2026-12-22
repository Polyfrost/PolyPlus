package org.polyfrost.polyplus.compat

import net.fabricmc.loader.api.LanguageAdapter
import net.fabricmc.loader.api.LanguageAdapterException
import net.fabricmc.loader.api.ModContainer
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.network.eos.EosLowDescriptors
import org.polyfrost.polyplus.client.network.eos.EosNativeSupport
import org.polyfrost.polyplus.privacy.PrivacyConsent

@Suppress("unused")
class EarlyConfigAdapter : LanguageAdapter {

    init {
        try {
            if (mayStartEosOnMac()) EosLowDescriptors.hold()
        } catch (e: Throwable) {
            LogManager.getLogger(ID).warn("Could not hold low file descriptors for EOS", e)
        }
        try {
            ModConfigDefaults.applyEarly()
        } catch (e: Throwable) {
            runCatching {
                LogManager.getLogger(ID).warn("Could not apply the early mod defaults; they stay as they are", e)
            }
        }
    }

    private fun mayStartEosOnMac(): Boolean =
        System.getProperty("os.name").startsWith("Mac") &&
            PrivacyConsent.state() != PrivacyConsent.State.DECLINED &&
            EosNativeSupport.unsupportedReason == null

    override fun <T> create(mod: ModContainer, value: String, type: Class<T>): T =
        throw LanguageAdapterException("$ID only exists to run before mixin bootstrapping; it cannot create $value")

    private companion object {
        const val ID = "polyplus-early"
    }
}
