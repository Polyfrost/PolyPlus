package org.polyfrost.polyplus.client.gui.lobbyshell

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.gui.MainMenuReplacement
import org.polyfrost.polyplus.client.gui.pausescreen.PauseModSource
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.Collections
import java.util.IdentityHashMap
import java.lang.reflect.Modifier

//? if > 1.8.9 {
import net.minecraft.client.gui.components.AbstractButton
import net.minecraft.client.gui.components.Button
import net.minecraft.client.resources.language.I18n
import net.minecraft.network.chat.contents.TranslatableContents
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.polyplus.client.gui.WidgetPress
import org.polyfrost.polyplus.mixin.client.access.ButtonAccessor
//?} else {
/*import org.lwjgl.input.Keyboard
import org.polyfrost.polyplus.mixin.client.access.ScreenAccessor
*///?}

internal class ServerListModButton(val label: String, val mod: String?, val press: () -> Unit)

internal object ServerListModButtons {
    private val logger = LogManager.getLogger("PolyPlus/ServerListModButtons")
    private const val UNNAMED = "Mod button"

    private class Found(
        val type: Class<*>,
        val key: String,
        val label: String,
        val mod: String?,
        val press: () -> Unit,
    )

    fun capture(parent: Screen): List<ServerListModButton> = keepingInputState {
        val hidden = JoinMultiplayerScreen(parent)
        try {
            //? if >= 1.21.11 {
            hidden.init(parent.width, parent.height)
            //?} else {
            /*hidden.init(Minecraft.getInstance(), parent.width, parent.height)
            *///?}
            read(hidden).mapIndexed { index, found ->
                val type = found.type
                val key = found.key
                val label = found.label
                ServerListModButton(label, found.mod?.takeIf { it != label }) {
                    pressInVanilla(parent, type, key, label, index)
                }
            }
        } catch (error: Throwable) {
            logger.warn("Couldn't read other mods' server list buttons", error)
            emptyList()
        } finally {
            runCatching { hidden.removed() }
        }
    }

    private fun pressInVanilla(parent: Screen, type: Class<*>, key: String, label: String, index: Int) {
        ClientPlatform.runNextTick {
            MainMenuReplacement.openVanillaServerList(JoinMultiplayerScreen(parent))
            val screen = ClientPlatform.currentScreen() as? JoinMultiplayerScreen
            if (screen == null) {
                logger.warn("Couldn't open the vanilla server list for {}", label)
                return@runNextTick
            }
            val candidates = read(screen)
            val match = candidates.firstOrNull { it.type == type && it.key == key }
                ?: candidates.getOrNull(index)?.takeIf { it.type == type }
            if (match == null) {
                logger.warn("Couldn't find {} on the vanilla server list", label)
                return@runNextTick
            }
            match.press()
        }
    }

    private fun named(text: String, mod: String?): String =
        text.removeSuffix("...").removeSuffix("…").trim().ifBlank { mod ?: UNNAMED }

    private const val OWN_PREFIX = "polyplus$"

    private val self: String? by lazy { PauseModSource.of(ServerListModButtons::class.java, null) }

    private fun ownWidgets(screen: Any): Set<Any> {
        val found = Collections.newSetFromMap(IdentityHashMap<Any, Boolean>())
        var type: Class<*>? = screen.javaClass
        while (type != null && type != Any::class.java) {
            for (field in type.declaredFields) {
                if (!field.name.startsWith(OWN_PREFIX) || Modifier.isStatic(field.modifiers) || field.type.isPrimitive) continue
                runCatching {
                    field.isAccessible = true
                    field.get(screen)
                }.getOrNull()?.let(found::add)
            }
            type = type.superclass
        }
        return found
    }

    private fun isOwn(widget: Any, own: Set<Any>, mod: String?): Boolean = widget in own || (mod != null && mod == self)

    //? if > 1.8.9 {
    private val VANILLA_ACTIONS = listOf(
        mapOf("selectServer.select" to "join server", "selectServer.join" to "join server"),
        mapOf("selectServer.direct" to "direct connection"),
        mapOf("selectServer.add" to "add server"),
        mapOf("selectServer.edit" to "edit"),
        mapOf("selectServer.delete" to "delete"),
        mapOf("selectServer.refresh" to "refresh"),
        mapOf("gui.back" to "back", "gui.done" to "done", "gui.cancel" to "cancel"),
    )

    private val VANILLA_KEYS = VANILLA_ACTIONS.flatMapTo(HashSet()) { it.keys }

    private fun translationKey(button: AbstractButton): String? = (button.message.contents as? TranslatableContents)?.key

    private fun replacedVanillaLabels(buttons: List<AbstractButton>): Set<String> {
        val present = buttons.filter { it.visible }.mapNotNullTo(HashSet(), ::translationKey)
        val replaced = HashSet<String>()
        for (group in VANILLA_ACTIONS) {
            if (group.keys.any { it in present }) continue
            for ((key, english) in group) {
                replaced += english
                replaced += I18n.get(key).lowercase()
            }
        }
        return replaced
    }

    private fun isVanillaAction(button: AbstractButton, replaced: Set<String>): Boolean {
        val key = translationKey(button)
        return if (key != null) key in VANILLA_KEYS else button.message.string.trim().lowercase() in replaced
    }

    private fun <T> keepingInputState(block: () -> T): T = block()

    private fun read(screen: JoinMultiplayerScreen): List<Found> {
        val own = ownWidgets(screen)
        val buttons = screen.children().filterIsInstance<AbstractButton>()
        val replaced = replacedVanillaLabels(buttons)
        return buttons
            .filter { it.visible && !isVanillaAction(it, replaced) }
            .mapNotNull { button ->
                val handler = (button as? Button)?.let { (it as ButtonAccessor).`polyplus$onPress`() }
                val mod = PauseModSource.of(button.javaClass, handler?.javaClass)
                if (isOwn(button, own, mod)) return@mapNotNull null
                val text = Platform.i18n().getUnformattedText(button.message).ifBlank { WidgetPress.tooltip(button).orEmpty() }
                val key = translationKey(button) ?: text
                Found(button.javaClass, key, named(text, mod), mod) { WidgetPress.press(button) }
            }
    }
    //?} else {
    /*private val VANILLA_IDS = setOf(0, 1, 2, 3, 4, 7, 8)

    private fun <T> keepingInputState(block: () -> T): T {
        val repeat = Keyboard.areRepeatEventsEnabled()
        return try {
            block()
        } finally {
            Keyboard.enableRepeatEvents(repeat)
        }
    }

    private fun read(screen: JoinMultiplayerScreen): List<Found> {
        val access = screen as ScreenAccessor
        val own = ownWidgets(screen)
        return access.`polyplus$buttons`().filter { it.visible && it.id !in VANILLA_IDS }.mapNotNull { button ->
            val mod = PauseModSource.of(button.javaClass, null)
            if (isOwn(button, own, mod)) return@mapNotNull null
            Found(button.javaClass, "${button.id}:${button.message}", named(button.message, mod), mod) {
                if (button.active) access.`polyplus$buttonClicked`(button)
            }
        }
    }
    *///?}
}
