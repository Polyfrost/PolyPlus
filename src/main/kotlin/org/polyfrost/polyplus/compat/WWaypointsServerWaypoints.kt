package org.polyfrost.polyplus.compat

import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.server.ServerWaypoint
import org.polyfrost.polyplus.server.ServerWaypointState
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/**
 * Hands server waypoints to wWaypoints' `com.wwaypoints.api.ServerWaypoints`.
 *
 * Looked up by name so PolyPlus neither needs a wWaypoints release with the API at compile time nor breaks on an
 * older one: without the API every call does nothing.
 */
object WWaypointsServerWaypoints : ServerWaypointState.Sink {
    private val LOGGER = LogManager.getLogger("PolyPlus/wWaypoints")
    private const val API = "com.wwaypoints.api.ServerWaypoints"
    private const val SPEC = "com.wwaypoints.api.ServerWaypoint"

    private class Api(val create: MethodHandle, val display: MethodHandle, val remove: MethodHandle, val setHidden: MethodHandle, val clear: MethodHandle, val isShown: MethodHandle?)

    private val api: Api? by lazy(::resolve)
    private var failureLogged = false

    /** The sink to use, or null when wWaypoints or its server waypoint API is missing. */
    val sink: ServerWaypointState.Sink?
        get() = if (api != null) this else null

    /**
     * Whether wWaypoints shows the server waypoint [name] now, so what PolyPlus draws for it follows the player hiding or
     * deleting it. True when wWaypoints can't tell: the server asked for the waypoint, and nothing says it's hidden.
     */
    fun isShown(name: String): Boolean {
        val isShown = api?.isShown ?: return true
        return runCatching { isShown.invokeWithArguments(name) as Boolean }.getOrDefault(true)
    }

    override fun display(waypoint: ServerWaypoint) = call {
        val spec = it.create.invokeWithArguments(
            waypoint.name, waypoint.name, waypoint.x, waypoint.y, waypoint.z, waypoint.argb and 0xFFFFFF,
            waypoint.preventRemoval, waypoint.hidden, waypoint.highlightBlock, waypoint.showText,
            waypoint.lineWidth, waypoint.showDistance, waypoint.iconScale,
        )
        it.display.invokeWithArguments(spec)
    }

    override fun remove(name: String) = call { it.remove.invokeWithArguments(name) }

    override fun setHidden(name: String, hidden: Boolean) = call { it.setHidden.invokeWithArguments(name, hidden) }

    override fun clear() = call { it.clear.invokeWithArguments() }

    private inline fun call(block: (Api) -> Any?) {
        val api = api ?: return
        try {
            block(api)
        } catch (e: Throwable) {
            if (e is VirtualMachineError) throw e
            if (!failureLogged) {
                failureLogged = true
                LOGGER.warn("wWaypoints rejected a server waypoint call", e)
            }
        }
    }

    private fun resolve(): Api? {
        if (!FabricLoader.getInstance().isModLoaded("wwaypoints")) return null
        return try {
            val lookup = MethodHandles.publicLookup()
            val api = Class.forName(API)
            val spec = Class.forName(SPEC)
            val int = Int::class.javaPrimitiveType
            val bool = Boolean::class.javaPrimitiveType
            val void = Void.TYPE
            Api(
                create = lookup.findConstructor(
                    spec,
                    MethodType.methodType(
                        void, String::class.java, String::class.java, int, int, int, int, bool, bool, bool, bool,
                        Float::class.javaObjectType, Boolean::class.javaObjectType, Float::class.javaObjectType,
                    ),
                ),
                display = lookup.findStatic(api, "display", MethodType.methodType(bool, spec)),
                remove = lookup.findStatic(api, "remove", MethodType.methodType(void, String::class.java)),
                setHidden = lookup.findStatic(api, "setHidden", MethodType.methodType(void, String::class.java, bool)),
                clear = lookup.findStatic(api, "clear", MethodType.methodType(void)),
                isShown = try {
                    lookup.findStatic(api, "isShown", MethodType.methodType(bool, String::class.java))
                } catch (_: NoSuchMethodException) {
                    null
                },
            )
        } catch (e: ReflectiveOperationException) {
            LOGGER.info("This wWaypoints version has no server waypoint API; server waypoints stay hidden ({})", e.toString())
            null
        }
    }
}
