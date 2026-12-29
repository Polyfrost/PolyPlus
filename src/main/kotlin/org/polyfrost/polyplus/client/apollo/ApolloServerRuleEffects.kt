package org.polyfrost.polyplus.client.apollo

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.jsonPrimitive
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.server.OptionValue
import org.polyfrost.polyplus.server.OverrideSource
import org.polyfrost.polyplus.server.ServerIntegration
import org.polyfrost.polyplus.server.bindings.CodeBinding

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.minecraft.client.gui.screens.ConfirmScreen
//?} else {
/*import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screen.ConfirmationListener
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
*///?}

/**
 * The `competitive-game` server rule: disconnecting and commands the server marked as leaving the game ask first, so a
 * stray `/hub` doesn't throw a match away.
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
        }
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
        ask(Component.translatable("polyplus.apollo.competitive.message", "/" + command.removePrefix("/"))) { answer(command, it) }
    }

    /** Called when the player quits to the title; returns true when [disconnect] only runs once they confirm. */
    @JvmStatic
    fun interceptDisconnect(disconnect: Runnable): Boolean {
        if (!ApolloServerRules.competitiveGame) return false
        ask(Component.translatable("polyplus.apollo.competitive.disconnect")) { accepted ->
            if (accepted) disconnect.run() else ClientPlatform.setScreen(null)
        }
        return true
    }

    private fun ask(message: Component, answer: (Boolean) -> Unit) {
        val title = Component.translatable("polyplus.apollo.competitive.title")
        //? if > 1.8.9 {
        ClientPlatform.setScreen(ConfirmScreen({ answer(it) }, title, message))
        //?} else {
        /*ClientPlatform.setScreen(ConfirmScreen(ConfirmationListener { accepted, _ -> answer(accepted) }, title.string, message.string, 0))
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
 * The `disable-shaders` server rule: turns Iris shaders off while the rule is on and back to the player's choice
 * afterwards. Iris saves the change to disk, so it goes through the override journal, which also undoes it after a
 * crash. Iris is optional, so it is reached through its public API by reflection. Iris reloads its shaders with its
 * own key, so `disable-chunk-reloading` swallows that key here.
 */
object ApolloShaders {
    const val KEY = "apollo.iris-shaders"

    val binding = CodeBinding(
        KEY, KEY, "iris", "bool", null,
        read = { JsonPrimitive(shadersEnabled()) },
        write = { value -> (value == OptionValue.Bool(false)).also { if (it) setShaders(false) } },
        reset = { setShaders(it.jsonPrimitive.boolean) },
    )

    // look methods up on the API interfaces: the implementations are not public
    private val apiType by lazy { Class.forName("net.irisshaders.iris.api.v0.IrisApi") }
    private val configType by lazy { Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig") }

    fun initialize() {
        if (!FabricLoader.getInstance().isModLoaded("iris")) return
        //? if > 1.8.9 {
        ClientTickEvents.START_CLIENT_TICK.register(ClientTickEvents.StartTick { mc ->
            if (ApolloServerRules.disableChunkReloading) {
                val reload = mc.options.keyMappings.firstOrNull { it.name == "iris.keybind.reload" }
                do {
                    val pressed = reload?.consumeClick() == true
                } while (pressed)
            }
        })
        ClientLifecycleEvents.CLIENT_STARTED.register { ServerIntegration.overrides.replay(KEY, binding::restore) }
        //?}
        val previous = ApolloServerRules.onChanged
        ApolloServerRules.onChanged = {
            previous()
            ClientPlatform.runOnMain(::update)
        }
    }

    private fun update() {
        if (ApolloServerRules.disableShaders) {
            ServerIntegration.overrides.set(OverrideSource.APOLLO, KEY, OptionValue.Bool(false))
        } else {
            ServerIntegration.overrides.reset(OverrideSource.APOLLO, KEY)
        }
    }

    private fun config(): Any = apiType.getMethod("getConfig").invoke(apiType.getMethod("getInstance").invoke(null))

    private fun shadersEnabled(): Boolean = configType.getMethod("areShadersEnabled").invoke(config()) as Boolean

    private fun setShaders(enabled: Boolean) {
        if (shadersEnabled() != enabled) {
            configType.getMethod("setShadersEnabledAndApply", Boolean::class.javaPrimitiveType).invoke(config(), enabled)
        }
    }
}
