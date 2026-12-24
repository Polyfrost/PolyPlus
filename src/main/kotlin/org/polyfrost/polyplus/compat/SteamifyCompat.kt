package org.polyfrost.polyplus.compat

import net.minecraft.network.chat.Component
import org.apache.logging.log4j.LogManager
import java.lang.reflect.Constructor
import java.lang.reflect.Method

object SteamifyCompat {
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/SteamifyCompat"))

    private class Api(
        val label: Method,
        val customized: Method,
        val resetAll: Method,
        val bindScreen: Constructor<*>,
        val optionsScreen: Constructor<*>,
    )

    private val api: Api? by lazy {
        if (!Mods.steamify) return@lazy null
        hook.attempt("Steamify controller binds unavailable", null) {
            val bindings = Class.forName("com.rousev.steamify.Bindings")
            Api(
                Reflect.methodByArity(bindings, "label", 1),
                Reflect.methodByArity(bindings, "customized", 0),
                Reflect.methodByArity(bindings, "resetAll", 0),
                Class.forName("com.rousev.steamify.BindScreen").constructors.first { it.parameterCount == 2 },
                Class.forName("com.rousev.steamify.ControllerOptionsScreen").constructors.first { it.parameterCount == 2 },
            )
        }
    }

    val available: Boolean get() = api != null && !hook.broken

    fun label(key: Any): String? = use(null) { (it.label.invoke(null, key) as Component).string }

    fun customized(): Boolean = use(false) { it.customized.invoke(null) as Boolean }

    fun resetAll() = use(Unit) { it.resetAll.invoke(null) }

    fun bindScreen(parent: Any, key: Any): Any? = use(null) { it.bindScreen.newInstance(parent, key) }

    fun optionsScreen(parent: Any, options: Any): Any? = use(null) { it.optionsScreen.newInstance(parent, options) }

    private inline fun <T> use(fallback: T, action: (Api) -> T): T {
        val api = api?.takeUnless { hook.broken } ?: return fallback
        return hook.attempt("Steamify call failed", fallback) { action(api) }
    }
}
