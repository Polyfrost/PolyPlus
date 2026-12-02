package org.polyfrost.polyplus.compat

import kotlinx.serialization.json.JsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.server.OptionRegistry
import org.polyfrost.polyplus.server.OptionValue
import org.polyfrost.polyplus.server.bindings.CodeBinding
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/**
 * Binds Lunar Client's waypoint mod settings to wWaypoints' `com.wwaypoints.api.ServerRestrictions`, so an Apollo
 * server can switch waypoints off (`waypoints.enabled`) or stop death waypoints (`waypoints.death-waypoint`), as it
 * can on Lunar.
 *
 * wWaypoints keeps these per server and never saves them, so resetting one hands it back to the player (and to the
 * server's own `wwaypoints:policy`) instead of writing back a remembered value. Looked up by name, like
 * [WWaypointsServerWaypoints]: without the API, nothing is bound.
 */
object WWaypointsServerRestrictions {
    private val LOGGER = LogManager.getLogger("PolyPlus/wWaypoints")
    private const val API = "com.wwaypoints.api.ServerRestrictions"
    const val ENABLED = "waypoints.enabled"
    const val DEATH_WAYPOINT = "waypoints.death-waypoint"

    private class Api(val setModEnabled: MethodHandle, val isModEnabled: MethodHandle, val setDeathWaypoints: MethodHandle, val deathWaypointsEnabled: MethodHandle)

    private val api: Api? by lazy { if (FabricLoader.getInstance().isModLoaded("wwaypoints")) resolve() else null }

    /** Whether wWaypoints shows waypoints: false while it's switched off for this server; true without wWaypoints. */
    fun waypointsEnabled(): Boolean = api?.let { runCatching { it.isModEnabled.invokeWithArguments() as Boolean }.getOrDefault(true) } ?: true

    fun register() {
        val api = api ?: return
        if (OptionRegistry.bindings(ENABLED).isEmpty()) {
            OptionRegistry.register(
                binding(
                    ENABLED, "wwaypoints:server.modEnabled",
                    read = { api.isModEnabled.invokeWithArguments() as Boolean },
                    write = { api.setModEnabled.invokeWithArguments(it) },
                    clear = { api.setModEnabled.invokeWithArguments(true) },
                ),
            )
        }
        if (OptionRegistry.bindings(DEATH_WAYPOINT).isEmpty()) {
            OptionRegistry.register(
                binding(
                    DEATH_WAYPOINT, "wwaypoints:server.deathWaypoints",
                    read = { api.deathWaypointsEnabled.invokeWithArguments() as Boolean },
                    write = { api.setDeathWaypoints.invokeWithArguments(it) },
                    clear = { api.setDeathWaypoints.invokeWithArguments(null as Boolean?) },
                ),
            )
        }
    }

    private fun binding(key: String, target: String, read: () -> Boolean, write: (Boolean) -> Unit, clear: () -> Unit) =
        CodeBinding(
            key, target, "wwaypoints", "bool", null,
            read = { JsonPrimitive(read()) },
            write = { value -> (value as? OptionValue.Bool)?.let { write(it.value) } != null },
            reset = { clear() },
        )

    private fun resolve(): Api? = try {
        val lookup = MethodHandles.publicLookup()
        val api = Class.forName(API)
        val bool = Boolean::class.javaPrimitiveType
        val void = Void.TYPE
        Api(
            setModEnabled = lookup.findStatic(api, "setModEnabled", MethodType.methodType(void, bool)),
            isModEnabled = lookup.findStatic(api, "isModEnabled", MethodType.methodType(bool)),
            setDeathWaypoints = lookup.findStatic(api, "setDeathWaypoints", MethodType.methodType(void, Boolean::class.javaObjectType)),
            deathWaypointsEnabled = lookup.findStatic(api, "deathWaypointsEnabled", MethodType.methodType(bool)),
        )
    } catch (e: ReflectiveOperationException) {
        LOGGER.info("This wWaypoints version can't take server restrictions; Lunar's waypoint settings stay unbound ({})", e.toString())
        null
    }
}
