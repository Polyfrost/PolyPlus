package org.polyfrost.polyplus.compat.capes

import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.compat.Reflect
import org.polyfrost.polyplus.compat.ReflectiveHook
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles

internal object WynntilsCapes {
    private const val FEATURE_REFRESH_NANOS = 1_000_000_000L

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/WynntilsCapes"))

    private class Access(
        val shouldRenderCape: MethodHandle,
        val capeTexture: MethodHandle,
        val featureInstance: MethodHandle,
        val feature: Class<*>,
        val featureEnabled: MethodHandle,
    )

    private val access: Access? by lazy {
        if (!Mods.loaded("wynntils")) return@lazy null
        hook.attempt("Wynntils changed, so PolyPlus may draw its 3D capes over Wynntils capes", null) {
            val services = Reflect.find("com.wynntils.core.components.Services") ?: error("Wynntils has no services")
            val managers = Reflect.find("com.wynntils.core.components.Managers") ?: error("Wynntils has no managers")
            val feature = Reflect.find("com.wynntils.features.embellishments.WynntilsCosmeticsFeature") ?: error("Wynntils has no cosmetics feature")
            val base = Reflect.find("com.wynntils.core.consumers.features.Feature") ?: error("Wynntils has no features")
            val cosmetics = services.getField("Cosmetics").get(null)
            val features = managers.getField("Feature").get(null)
            val lookup = MethodHandles.publicLookup()
            Access(
                shouldRenderCape = lookup.unreflect(Reflect.methodByArity(cosmetics.javaClass, "shouldRenderCape", 2)).bindTo(cosmetics),
                capeTexture = lookup.unreflect(Reflect.methodByArity(cosmetics.javaClass, "getCapeTexture", 1)).bindTo(cosmetics),
                featureInstance = lookup.unreflect(features.javaClass.getMethod("getFeatureInstance", Class::class.java)).bindTo(features),
                feature = feature,
                featureEnabled = lookup.unreflect(base.getMethod("isEnabled")),
            )
        }
    }

    @Volatile
    private var featureCheckedAt = 0L

    @Volatile
    private var featureChecked = false

    @Volatile
    private var featureOn = false

    fun available(): Boolean = access != null && !hook.broken

    @JvmStatic
    fun drawsCape(player: Any): Boolean {
        val access = access ?: return false
        if (hook.broken || Minecraft.getInstance().player == null || !featureOn(access)) return false
        return hook.attempt("Could not ask Wynntils about a cape", false) { access.shouldRenderCape.invoke(player, false) as Boolean }
    }

    fun localCape(): Identifier? {
        val player = Minecraft.getInstance().player ?: return null
        val access = access ?: return null
        if (!drawsCape(player)) return null
        return hook.attempt("Could not read your Wynntils cape", null) { access.capeTexture.invoke(player) as? Identifier }
    }

    private fun featureOn(access: Access): Boolean {
        val now = System.nanoTime()
        if (featureChecked && now - featureCheckedAt < FEATURE_REFRESH_NANOS) return featureOn
        featureOn = runCatching { access.featureEnabled.invoke(access.featureInstance.invoke(access.feature)) as Boolean }.getOrDefault(false)
        featureCheckedAt = now
        featureChecked = true
        return featureOn
    }
}
