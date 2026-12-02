package org.polyfrost.polyplus.client.apollo

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.utils.ClientPlatform

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.gui.screens.ConfirmScreen
//?} else {
/*import net.minecraft.client.gui.screen.ConfirmScreen
import net.minecraft.client.gui.screen.ConfirmationListener
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
*///?}

/**
 * The `competitive-game` server rule: commands the server marked as leaving the game ask first, so a stray `/hub`
 * doesn't throw a match away.
 */
object ApolloCompetitiveCommands {
    @Volatile private var pending: String? = null

    /** Set while a confirmed command is sent, so the mixin lets it through. */
    @JvmStatic
    var bypass = false
        private set

    fun initialize() {
        //? if > 1.8.9 {
        // the chat screen closes right after it sends a command, so the prompt opens on the next tick
        ClientTickEvents.END_CLIENT_TICK.register(ClientTickEvents.EndTick { prompt() })
        //?} else {
        /*eventHandler { _: TickEvent.End ->
            prompt()
            stopBroadcastWhenDisabled()
        }.register()
        *///?}
    }

    /** Called for every command the player sends; returns true when it must wait for the player to confirm. */
    @JvmStatic
    fun intercept(command: String): Boolean {
        if (bypass || !ApolloServerRules.isCompetitiveCommand(command)) return false
        pending = command
        return true
    }

    private fun prompt() {
        val command = pending ?: return
        pending = null
        //? if > 1.8.9 {
        val title = Component.translatable("polyplus.apollo.competitive.title")
        val message = Component.translatable("polyplus.apollo.competitive.message", "/" + command.removePrefix("/"))
        ClientPlatform.setScreen(ConfirmScreen({ accepted -> answer(command, accepted) }, title, message))
        //?} else {
        /*val title = Component.translatable("polyplus.apollo.competitive.title")
        val message = Component.translatable("polyplus.apollo.competitive.message", "/" + command.removePrefix("/"))
        val listener = ConfirmationListener { accepted, _ -> answer(command, accepted) }
        ClientPlatform.setScreen(ConfirmScreen(listener, title.string, message.string, 0))
        *///?}
    }

    private fun answer(command: String, accepted: Boolean) {
        ClientPlatform.setScreen(null)
        if (!accepted) return
        //? if > 1.8.9 {
        val connection = Minecraft.getInstance().connection ?: return
        bypass = true
        try {
            connection.sendCommand(command.removePrefix("/"))
        } finally {
            bypass = false
        }
        //?} else {
        /*val player = Minecraft.getInstance().player ?: return
        bypass = true
        try {
            player.sendChat("/" + command.removePrefix("/"))
        } finally {
            bypass = false
        }
        *///?}
    }

    //? if = 1.8.9 {
    /*// disable-broadcasting (1.8 only): a broadcast already running when the rule turns on is stopped
    private fun stopBroadcastWhenDisabled() {
        if (!ApolloServerRules.disableBroadcasting) return
        val stream = Minecraft.getInstance().twitchStream ?: return
        if (stream.isBroadcasting) stream.stop()
    }
    *///?}
}

/**
 * The `disable-shaders` server rule: turns Iris shaders off while the rule is on and back on afterwards, if they were
 * on before. Iris is optional, so it is reached through its public API by reflection.
 */
object ApolloShaders {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    private var disabledByServer = false

    fun initialize() {
        val previous = ApolloServerRules.onChanged
        ApolloServerRules.onChanged = {
            previous()
            ClientPlatform.runOnMain(::update)
        }
    }

    private fun update() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return
        runCatching {
            // look methods up on the API interfaces: the implementations are not public
            val apiType = Class.forName("net.irisshaders.iris.api.v0.IrisApi")
            val configType = Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig")
            val config = apiType.getMethod("getConfig").invoke(apiType.getMethod("getInstance").invoke(null))
            val enabled = configType.getMethod("areShadersEnabled").invoke(config) as Boolean
            val set = configType.getMethod("setShadersEnabledAndApply", Boolean::class.javaPrimitiveType)
            if (ApolloServerRules.disableShaders && enabled) {
                set.invoke(config, false)
                disabledByServer = true
            } else if (!ApolloServerRules.disableShaders && disabledByServer) {
                disabledByServer = false
                set.invoke(config, true)
            }
        }.onFailure { LOGGER.warn("Could not change Iris shaders for the disable-shaders server rule", it) }
    }
}
