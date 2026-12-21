package org.polyfrost.polyplus.server

import net.fabricmc.loader.api.FabricLoader
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.notifications.v1.Notification
import org.polyfrost.oneconfig.api.notifications.v1.Notifications
import org.polyfrost.oneconfig.api.notifications.v1.NotificationsManager
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.apollo.ApolloBorders
import org.polyfrost.polyplus.client.apollo.ApolloChatButtons
import org.polyfrost.polyplus.client.apollo.ApolloLiveChat
import org.polyfrost.polyplus.client.apollo.ApolloCrystals
import org.polyfrost.polyplus.client.apollo.ApolloStaffModEffects
import org.polyfrost.polyplus.client.apollo.ApolloCompetitiveCommands
import org.polyfrost.polyplus.client.apollo.ApolloEntityEffects
import org.polyfrost.polyplus.client.apollo.ApolloHud
import org.polyfrost.polyplus.client.apollo.ApolloHudElements
import org.polyfrost.polyplus.client.apollo.ApolloNametags
import org.polyfrost.polyplus.client.apollo.ApolloServerRules
import org.polyfrost.polyplus.client.apollo.ApolloShaders
import org.polyfrost.polyplus.client.apollo.ApolloStaffMods
import org.polyfrost.polyplus.client.apollo.ApolloOverlay
import org.polyfrost.polyplus.client.apollo.ApolloMarkers
import org.polyfrost.polyplus.client.apollo.ApolloMarkerRenderer
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimits
import org.polyfrost.polyplus.client.apollo.ApolloBeams
import org.polyfrost.polyplus.client.apollo.ApolloBeamRenderer
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimitRenderer
import org.polyfrost.polyplus.client.apollo.ApolloPings
import org.polyfrost.polyplus.compat.WWaypointsServerRestrictions
import org.polyfrost.polyplus.client.apollo.ApolloPacketEnrichment
import org.polyfrost.polyplus.client.apollo.ApolloTransfer
import org.polyfrost.polyplus.client.apollo.ApolloWorld
import org.polyfrost.polyplus.compat.WWaypointsServerWaypoints
import org.polyfrost.polyplus.server.apollo.ApolloBridge
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.bindings.CodeBindings
import org.polyfrost.polyplus.server.bindings.SwitchBindings
import java.lang.ref.WeakReference
import java.util.concurrent.CopyOnWriteArrayList

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.language.I18n
//?} else {
/*import net.minecraft.client.resource.language.I18n
*///?}

object ServerIntegration {
    private val LOGGER = LogManager.getLogger("PolyPlus/ServerIntegration")
    const val NOTIFICATION = "notification"
    private const val MAX_NOTIFICATIONS = 16
    private const val MAX_TITLE = 256
    private const val MAX_DESCRIPTION = 2048
    private const val MAX_DEBUG_LINES = 8
    private const val ENFORCE_INTERVAL_TICKS = 20

    @JvmField
    val overrides = OverrideManager(
        FabricLoader.getInstance().configDir.resolve("polyplus").resolve("server-overrides.json"),
        // the shaders binding belongs to an Apollo rule, so it isn't in the registry that OneClient servers are told about
        { key -> if (key == ApolloShaders.KEY) listOf(ApolloShaders.binding) else OptionRegistry.bindings(key) },
    ).also { it.loadJournal() }

    @JvmField
    val waypoints = ServerWaypointState { WWaypointsServerWaypoints.sink }

    private val sessionStartListeners = CopyOnWriteArrayList<Runnable>()
    private val notifications = ArrayDeque<Notification>()

    /** True from the first login of a connection until it closes; a later login on it is a proxy server switch. */
    @Volatile
    private var connected = false
    //? if > 1.8.9
    private var connection = WeakReference<Any>(null)

    fun initialize() {
        CodeBindings.initialize()
        OneConfigBindings.initialize()
        OneClientApi.initialize()
        ApolloBridge.initialize()
        ApolloEntityEffects.initialize()
        ApolloTransfer.initialize()
        ApolloOverlay.initialize()
        ApolloMarkers.initialize()
        ApolloMarkers.popup = { title, description -> notify(ServerCommand.Notify(title, description, 0, null)) }
        ApolloMarkerRenderer.initialize()
        ApolloPings.initialize()
        ApolloHeightLimits.initialize()
        ApolloHeightLimitRenderer.initialize()
        ApolloBeams.initialize()
        ApolloBeams.waypoints = { waypoints.inCurrentWorld() }
        ApolloBeams.waypointsShown = WWaypointsServerRestrictions::waypointsEnabled
        ApolloBeamRenderer.initialize()
        ApolloPacketEnrichment.initialize()
        ApolloHud.initialize()
        ApolloHudElements.register()
        ApolloNametags.initialize()
        ApolloStaffMods.initialize()
        ApolloServerRules.initialize()
        ApolloCompetitiveCommands.initialize()
        ApolloShaders.initialize()
        ApolloBorders.initialize()
        ApolloLiveChat.initialize()
        ApolloChatButtons.initialize()
        ApolloStaffModEffects.initialize()
        ApolloCrystals.initialize()
        ApolloHud.onTimerEnd = { timer ->
            notify(ServerCommand.Notify(timer.titleJson?.let(TextComponents::toPlainText) ?: timer.name.ifBlank { "Timer" }, "", 0, null))
        }
        //? if > 1.8.9 {
        TextComponents.language = { key, args -> I18n.get(key, *args) }
        //?} else {
        /*TextComponents.language = { key, args -> I18n.translate(key, *args) }
        *///?}
        //? if > 1.8.9 {
        ClientPlayConnectionEvents.DISCONNECT.register { _, client ->
            if (client.isSameThread) onDisconnect() else client.execute { onDisconnect() }
        }
        //?}
        var ticks = 0
        eventHandler { _: TickEvent.End ->
            ApolloHud.tick()
            overrides.onGameStarted()
            if (++ticks % ENFORCE_INTERVAL_TICKS == 0 && overrides.isActive()) {
                runCatching(SwitchBindings::huds)
                overrides.enforce()
            }
        }
        SelfTest.initialize()
    }

    fun capabilities(): Set<String> {
        SwitchBindings.scan()
        return OptionRegistry.keys() + NOTIFICATION
    }

    fun dispatch(source: OverrideSource, command: ServerCommand) {
        runCatching {
            when (command) {
                is ServerCommand.SetOptions -> {
                    for ((key, value) in command.values) {
                        if (value == null) overrides.reset(source, key) else overrides.set(source, key, value)
                    }
                    debugNotify(command.values.map { (key, value) -> if (value == null) "$key reset" else "$key = ${value.asLookupKey()}" })
                }
                ServerCommand.ResetOptions -> {
                    overrides.resetAll(source)
                    debugNotify(listOf("All settings reset"))
                }
                is ServerCommand.Notify -> notify(command)
                ServerCommand.ResetNotifications -> clearNotifications()
                is ServerCommand.UpdateWorld -> {
                    ApolloWorld.current = command.world
                    waypoints.setWorld(command.world)
                }
                is ServerCommand.DisplayWaypoint -> if (!waypoints.display(command.waypoint)) LOGGER.debug("Server waypoint limit reached")
                is ServerCommand.RemoveWaypoint -> waypoints.remove(command.name)
                is ServerCommand.SetWaypointHidden -> waypoints.setHidden(command.name, command.hidden)
                ServerCommand.ResetWaypoints -> waypoints.clear()
                is ServerCommand.Apollo -> ApolloFeatures.handle(command.message)
            }
        }.onFailure { LOGGER.error("Server command {} failed", command::class.simpleName, it) }
    }

    private fun debugNotify(lines: List<String>) {
        if (!PolyPlusConfig.notifyServerSettingChanges || lines.isEmpty()) return
        val shown = lines.take(MAX_DEBUG_LINES).joinToString("\n")
        val more = if (lines.size > MAX_DEBUG_LINES) "\n+${lines.size - MAX_DEBUG_LINES} more" else ""
        Notifications.send("Server changed settings", (shown + more).take(MAX_DESCRIPTION))
    }

    fun addSessionStartListener(listener: Runnable) {
        sessionStartListeners += listener
    }

    /**
     * A new login. On a new connection everything from the last server is cleared. On the same connection it is a
     * proxy switching backends: OneClient state belongs to the backend and is cleared, while Apollo state is kept
     * because a proxy-hosted Apollo sends it once per connection and doesn't expect a second handshake.
     */
    @JvmStatic
    fun onJoinGame() {
        //? if > 1.8.9 {
        val current = Minecraft.getInstance().connection?.connection
        val switched = connected && current != null && current === connection.get()
        connection = WeakReference(current)
        //?} else {
        /*val switched = connected
        *///?}
        connected = true
        if (switched) onServerSwitch() else onSessionEnd()
        //? if = 1.8.9
        /*ServerChannels.onLegacyJoin(!switched)*/
        // picks up HUDs added since the last scan before the server's first rules arrive
        runCatching(SwitchBindings::scan).onFailure { LOGGER.error("Could not look for new HUDs", it) }
        OneClientApi.onSessionStart()
        for (listener in sessionStartListeners) {
            runCatching { listener.run() }.onFailure { LOGGER.error("Session start listener failed", it) }
        }
    }

    @JvmStatic
    fun onDisconnect() {
        connected = false
        //? if = 1.8.9
        /*ServerChannels.onLegacyDisconnect()*/
        onSessionEnd()
    }

    private fun onServerSwitch() {
        runCatching { overrides.resetAll(OverrideSource.ONECLIENT) }.onFailure { LOGGER.error("Could not reset server overrides", it) }
        OneClientApi.onSessionEnd()
    }

    fun onSessionEnd() {
        runCatching { overrides.resetAll() }.onFailure { LOGGER.error("Could not reset server overrides", it) }
        clearNotifications()
        runCatching { waypoints.reset() }.onFailure { LOGGER.error("Could not clear server waypoints", it) }
        ApolloWorld.current = ""
        ApolloFeatures.reset()
        OneClientApi.onSessionEnd()
    }

    private fun notify(command: ServerCommand.Notify) {
        val duration = if (command.durationMs <= 0) Notification.DEFAULT_DURATION else Math.clamp(command.durationMs, 1_000L, 60_000L).toFloat()
        val sent = Notifications.send(command.title.take(MAX_TITLE), command.description.take(MAX_DESCRIPTION), duration = duration)
        synchronized(notifications) {
            notifications.retainAll(NotificationsManager.active)
            notifications.addLast(sent)
            if (notifications.size > MAX_NOTIFICATIONS) Notifications.dismiss(notifications.removeFirst())
        }
    }

    private fun clearNotifications() {
        val sent = synchronized(notifications) { notifications.toList().also { notifications.clear() } }
        sent.forEach { runCatching { Notifications.dismiss(it) } }
    }
}
