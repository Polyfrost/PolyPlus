package org.polyfrost.polyplus.compat

import kotlinx.serialization.json.JsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.apollo.ApolloBeams
import org.polyfrost.polyplus.server.OptionRegistry
import org.polyfrost.polyplus.server.OptionValue
import org.polyfrost.polyplus.server.bindings.CodeBinding
import java.lang.invoke.MethodHandle
import java.lang.invoke.MethodHandles
import java.lang.invoke.MethodType

/**
 * Binds Lunar Client's waypoint mod settings (Apollo's `waypoints.*` options) to what PolyPlus and wWaypoints have for
 * them, so an Apollo server can set them as it can on Lunar:
 * - `enabled` switches wWaypoints off, `death-waypoint` decides whether a death creates a waypoint;
 * - `add-waypoints-from-chat` (and the older `add-from-chat`) switches chat coordinate links off;
 * - `limit-death-waypoints` with `max-death-waypoints` lowers how many death waypoints a death keeps;
 * - `waypoint-beams` hides the beams of the server's waypoints, which PolyPlus draws.
 * The label look (`box-border`, `label-scale`, `text-shadow` and the like) stays the player's: wWaypoints' label
 * presets have no matching per-server switch.
 *
 * The wWaypoints ones go through `com.wwaypoints.api.ServerRestrictions`, which keeps them per server and never saves
 * them, so resetting one hands it back to the player instead of writing back a remembered value. Each is looked up by
 * name, like [WWaypointsServerWaypoints]: what an installed wWaypoints lacks stays unbound.
 */
object WWaypointsServerRestrictions {
    private val LOGGER = LogManager.getLogger("PolyPlus/wWaypoints")
    private const val API = "com.wwaypoints.api.ServerRestrictions"
    const val ENABLED = "waypoints.enabled"
    const val DEATH_WAYPOINT = "waypoints.death-waypoint"
    const val ADD_FROM_CHAT = "waypoints.add-waypoints-from-chat"
    const val ADD_FROM_CHAT_OLD = "waypoints.add-from-chat"
    const val LIMIT_DEATH_WAYPOINTS = "waypoints.limit-death-waypoints"
    const val MAX_DEATH_WAYPOINTS = "waypoints.max-death-waypoints"
    const val WAYPOINT_BEAMS = "waypoints.waypoint-beams"

    /** Lunar's own defaults and range for the death waypoint limit. */
    private const val DEFAULT_MAX_DEATHS = 3
    private val MAX_DEATHS_BOUNDS = listOf(1.0, 20.0)

    private val lookup = MethodHandles.publicLookup()
    private val bool = Boolean::class.javaPrimitiveType
    private val void = Void.TYPE

    private val api: Class<*>? by lazy {
        if (!FabricLoader.getInstance().isModLoaded("wwaypoints")) return@lazy null
        try {
            Class.forName(API)
        } catch (e: ClassNotFoundException) {
            LOGGER.info("This wWaypoints version can't take server restrictions; Lunar's waypoint settings stay unbound ({})", e.toString())
            null
        }
    }

    private val isModEnabled: MethodHandle? by lazy { find("isModEnabled", MethodType.methodType(bool)) }

    // what the server sent for the two death limit settings; Lunar reads them together. Each has its own binding target,
    // since PolyPlus restores a target only once every key on it is reset
    @Volatile
    private var limitDeaths: Boolean? = null

    @Volatile
    private var maxDeaths: Int? = null

    /** Whether wWaypoints shows waypoints: false while it's switched off for this server; true without wWaypoints. */
    fun waypointsEnabled(): Boolean = isModEnabled?.let { runCatching { it.invokeWithArguments() as Boolean }.getOrDefault(true) } ?: true

    fun register() {
        bindBool(WAYPOINT_BEAMS, "polyplus:apollo.waypointBeams", "polyplus", read = { ApolloBeams.waypointBeams }, write = { ApolloBeams.waypointBeams = it }, clear = { ApolloBeams.waypointBeams = true })
        val api = api ?: return
        val setModEnabled = find("setModEnabled", MethodType.methodType(void, bool))
        val modEnabled = isModEnabled
        if (setModEnabled != null && modEnabled != null) {
            bindBool(
                ENABLED, "wwaypoints:server.modEnabled", "wwaypoints",
                read = { modEnabled.invokeWithArguments() as Boolean },
                write = { setModEnabled.invokeWithArguments(it) },
                clear = { setModEnabled.invokeWithArguments(true) },
            )
        }
        val setDeaths = find("setDeathWaypoints", MethodType.methodType(void, Boolean::class.javaObjectType))
        val deaths = find("deathWaypointsEnabled", MethodType.methodType(bool))
        if (setDeaths != null && deaths != null) {
            bindBool(
                DEATH_WAYPOINT, "wwaypoints:server.deathWaypoints", "wwaypoints",
                read = { deaths.invokeWithArguments() as Boolean },
                write = { setDeaths.invokeWithArguments(it) },
                clear = { setDeaths.invokeWithArguments(null as Boolean?) },
            )
        }
        val setChat = find("setChatCoordinates", MethodType.methodType(void, Boolean::class.javaObjectType))
        val chat = find("chatCoordinatesEnabled", MethodType.methodType(bool))
        if (setChat != null && chat != null) {
            for (key in listOf(ADD_FROM_CHAT, ADD_FROM_CHAT_OLD)) {
                bindBool(
                    key, "wwaypoints:server.chatCoordinates", "wwaypoints",
                    read = { chat.invokeWithArguments() as Boolean },
                    write = { setChat.invokeWithArguments(it) },
                    clear = { setChat.invokeWithArguments(null as Boolean?) },
                )
            }
        }
        val setLimit = find("setDeathWaypointLimit", MethodType.methodType(void, Int::class.javaObjectType)) ?: return
        val applyLimit = {
            setLimit.invokeWithArguments(deathLimit(limitDeaths, maxDeaths))
        }
        bindBool(
            LIMIT_DEATH_WAYPOINTS, "wwaypoints:server.limitDeathWaypoints", "wwaypoints",
            read = { limitDeaths ?: true },
            write = { limitDeaths = it; applyLimit() },
            clear = { limitDeaths = null; applyLimit() },
        )
        if (OptionRegistry.bindings(MAX_DEATH_WAYPOINTS).isEmpty()) {
            OptionRegistry.register(
                CodeBinding(
                    MAX_DEATH_WAYPOINTS, "wwaypoints:server.maxDeathWaypoints", "wwaypoints", "number", MAX_DEATHS_BOUNDS,
                    read = { JsonPrimitive(maxDeaths ?: DEFAULT_MAX_DEATHS) },
                    write = { value ->
                        val max = value.asDouble()
                        if (max != null) {
                            maxDeaths = Math.clamp(max, MAX_DEATHS_BOUNDS[0], MAX_DEATHS_BOUNDS[1]).toInt()
                            applyLimit()
                        }
                        max != null
                    },
                    reset = { maxDeaths = null; applyLimit() },
                ),
            )
        }
        LOGGER.debug("Bound Lunar's waypoint settings to {}", api.name)
    }

    /**
     * The death waypoint limit for wWaypoints from Lunar's two settings: null (the player's own) until the server sets
     * one, or when it switched limiting off; else its maximum, Lunar's default 3 when it sent none.
     */
    fun deathLimit(limit: Boolean?, max: Int?): Int? = when {
        limit == null && max == null -> null
        limit == false -> null
        else -> max ?: DEFAULT_MAX_DEATHS
    }

    private fun find(name: String, type: MethodType): MethodHandle? {
        val api = api ?: return null
        return try {
            lookup.findStatic(api, name, type)
        } catch (e: ReflectiveOperationException) {
            LOGGER.info("This wWaypoints version has no ServerRestrictions.{}; the Lunar setting for it stays unbound ({})", name, e.toString())
            null
        }
    }

    private fun bindBool(key: String, target: String, mod: String, read: () -> Boolean, write: (Boolean) -> Unit, clear: () -> Unit) {
        if (OptionRegistry.bindings(key).isNotEmpty()) return
        OptionRegistry.register(
            CodeBinding(
                key, target, mod, "bool", null,
                read = { JsonPrimitive(read()) },
                write = { value -> (value as? OptionValue.Bool)?.let { write(it.value) } != null },
                reset = { clear() },
            ),
        )
    }
}
