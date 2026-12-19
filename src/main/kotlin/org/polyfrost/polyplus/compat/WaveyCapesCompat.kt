package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.cosmetics.access.PlayerCapeAccess
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import java.lang.reflect.InvocationHandler
import java.lang.reflect.Method
import java.lang.reflect.Proxy

internal object WaveyCapesCompat {
    private const val SUPPORT_MANAGER = "dev.tr7zw.waveycapes.support.SupportManager"
    private const val MOD_SUPPORT = "dev.tr7zw.waveycapes.support.ModSupport"
    private const val VANILLA_RENDERER = "dev.tr7zw.waveycapes.render.VanillaCapeRenderer"
    private const val PLAYER_WRAPPER = "dev.tr7zw.transition.mc.entitywrapper.PlayerWrapper"
    private const val PRIORITY = 1000

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/WaveyCapesCompat"))
    private var registered = false

    fun register() {
        if (registered || !Mods.loaded("waveycapes")) return
        hook.attempt("Could not hand PolyPlus capes to WaveyCapes", Unit) {
            val support = Class.forName(MOD_SUPPORT)
            val wrapper = Class.forName(PLAYER_WRAPPER)
            val handler = CapeSupport(
                wrapper = wrapper,
                entity = Reflect.method(wrapper, "getAvatar") ?: wrapper.getMethod("getEntity"),
                renderer = Class.forName(VANILLA_RENDERER).getConstructor().newInstance(),
            )
            val proxy = Proxy.newProxyInstance(support.classLoader, arrayOf(support), handler)

            // WaveyCapes declares mods as a set of its support interface, which the proxy implements
            @Suppress("UNCHECKED_CAST")
            val mods = Class.forName(SUPPORT_MANAGER).getField("mods").get(null) as MutableSet<Any>
            mods.add(proxy)
            registered = true
        }
    }

    private class CapeSupport(
        private val wrapper: Class<*>,
        private val entity: Method,
        private val renderer: Any,
    ) : InvocationHandler {
        override fun invoke(proxy: Any, method: Method, args: Array<out Any?>?): Any? = when (method.name) {
            "shouldBeUsed" -> args?.firstOrNull()?.takeIf(wrapper::isInstance)?.let(::decidedByPolyPlus) ?: false
            "getRenderer" -> renderer
            "priority" -> PRIORITY
            "blockFeatureRenderer" -> false
            "hashCode" -> System.identityHashCode(proxy)
            "equals" -> proxy === args?.firstOrNull()
            "toString" -> PolyPlusConstants.NAME
            else -> if (method.isDefault) InvocationHandler.invokeDefault(proxy, method, *args.orEmpty()) else null
        }

        private fun decidedByPolyPlus(player: Any): Boolean {
            if (hook.broken) return false
            return hook.attempt("WaveyCapes cape support failed; leaving capes to WaveyCapes", false) {
                val cache = (entity.invoke(player) as? PlayerCapeAccess)?.`polyplus$capeCache`()
                cache != null && cache.resolved && cache.look !== CapeLook.Below
            }
        }
    }
}
//?}
