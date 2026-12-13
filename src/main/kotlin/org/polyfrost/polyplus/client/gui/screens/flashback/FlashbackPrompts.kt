@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.flashback

import org.polyfrost.design.ui.ExperimentalDesignUiApi

//? if > 1.8.9 {
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?} else {
/*import net.minecraft.client.gui.GuiGraphics
*///?}
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.CommonComponents
import net.minecraft.network.chat.Component
import org.apache.logging.log4j.LogManager
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.screens.Routed
import org.polyfrost.polyplus.client.gui.screens.ScreenRouter
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen
import org.polyfrost.polyplus.client.gui.screens.connection.ConnectionAction
import org.polyfrost.polyplus.client.gui.screens.connection.ConnectionCard
import org.polyfrost.polyplus.client.gui.screens.connection.ConnectionMessage
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.compat.Reflect
import org.polyfrost.polyplus.compat.ReflectiveHook
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.nio.file.Path
import java.util.concurrent.CompletableFuture
import java.util.concurrent.atomic.AtomicReference
import java.util.function.Consumer

object FlashbackPrompts {
    private const val SAVE_SCREEN = "com.moulberry.flashback.screen.SaveReplayScreen"
    private const val RECOVER_SCREEN = "com.moulberry.flashback.screen.RecoverRecordingsScreen"
    private const val FLASHBACK = "com.moulberry.flashback.Flashback"
    private val FILE_DIALOGS = listOf(
        "com.moulberry.flashback.utils.AsyncFileDialogs",
        "com.moulberry.flashback.exporting.AsyncFileDialogs",
    )

    private val logger = LogManager.getLogger("PolyPlus/FlashbackPrompts")
    internal val failures = ReflectiveHook(logger)
    private val openFailures = ReflectiveHook(logger)
    private var openingOver: ScreenShell? = null

    private class OpenHooks(val pendingSave: Field, val openNewScreen: Method)

    private val openHooks: OpenHooks? by lazy {
        openFailures.attempt("Flashback prompt opener changed, waiting for Flashback to open it", null) {
            val type = Class.forName(FLASHBACK, false, FlashbackPrompts::class.java.classLoader)
            OpenHooks(
                pendingSave = Reflect.declared(type, "pendingReplaySave"),
                openNewScreen = type.getDeclaredMethod("openNewScreen", AtomicReference::class.java, Screen::class.java)
                    .also { it.isAccessible = true },
            )
        }
    }

    internal class SaveHooks(
        val replayName: Field,
        val savePath: Field,
        val generateFileName: Field,
        val previous: Field,
        val setReplayName: Method,
        val save: Method,
        val delete: Method,
        val saveFileDialog: Method?,
    )

    internal class RecoverHooks(
        val lastScreen: Field,
        val message: Field,
        val handler: Field,
        val options: Map<String, Any>,
    )

    private val saveHooks: SaveHooks? by lazy {
        failures.attempt("Flashback save screen changed, using its own screen", null) {
            val type = Class.forName(SAVE_SCREEN, false, FlashbackPrompts::class.java.classLoader)
            SaveHooks(
                replayName = Reflect.declared(type, "replayName"),
                savePath = Reflect.declared(type, "savePath"),
                generateFileName = Reflect.declared(type, "generateFileFromReplayName"),
                previous = Reflect.declared(type, "previousScreen"),
                setReplayName = type.getDeclaredMethod("setReplayName", String::class.java).also { it.isAccessible = true },
                save = type.getDeclaredMethod("saveReplay").also { it.isAccessible = true },
                delete = type.getDeclaredMethod("deleteReplay").also { it.isAccessible = true },
                saveFileDialog = FILE_DIALOGS.firstNotNullOfOrNull { name ->
                    Reflect.find(name)?.let {
                        Reflect.method(it, "saveFileDialog", String::class.java, String::class.java, String::class.java, Array<String>::class.java)
                    }
                },
            )
        }
    }

    private val recoverHooks: RecoverHooks? by lazy {
        failures.attempt("Flashback recovery screen changed, using its own screen", null) {
            val type = Class.forName(RECOVER_SCREEN, false, FlashbackPrompts::class.java.classLoader)
            val option = Class.forName("$RECOVER_SCREEN\$RecoveryOption", false, type.classLoader)
            RecoverHooks(
                lastScreen = Reflect.declared(type, "lastScreen"),
                message = Reflect.declared(type, "messageText"),
                handler = Reflect.declared(type, "handler"),
                options = option.enumConstants.associateBy { (it as Enum<*>).name },
            )
        }
    }

    @JvmStatic
    fun openOver(menu: Screen): Boolean {
        if (!Mods.flashback || failures.broken || openFailures.broken || openingOver != null) return false
        val hooks = openHooks ?: return false
        val shell = ScreenRouter.originOf(menu) ?: return false
        val before = ClientPlatform.currentScreen()
        openingOver = shell
        try {
            openFailures.attempt("Flashback prompt opener failed, waiting for Flashback to open it", Unit) {
                if ((hooks.pendingSave.get(null) as List<*>).isNotEmpty()) hooks.openNewScreen.invoke(null, AtomicReference<String>(), menu)
            }
        } finally {
            openingOver = null
        }
        return ClientPlatform.currentScreen() !== before
    }

    fun route(screen: Screen, current: ScreenShell?): Routed? {
        val origin = current ?: openingOver
        if (origin == null || !Mods.flashback || failures.broken) return null
        val custom: Screen? = when (screen.javaClass.name) {
            SAVE_SCREEN -> saveHooks?.let { SaveReplayPrompt(origin, screen, it) }
            RECOVER_SCREEN -> recoverHooks?.let { RecoverRecordingsPrompt(origin, screen, it) }
            else -> null
        }
        return custom?.let { Routed.show(it) }
    }
}

abstract class FlashbackPromptScreen(shell: ScreenShell, parent: Screen?, protected val vanilla: Screen) : ShellScreen(shell, parent) {
    override val closeOnEscape: Boolean get() = false

    override val chrome: Boolean get() = false

    private val awaitsLobby: Boolean get() = shell == ScreenShell.Lobby && !LobbyScene.cannotRun()

    override val panoramaBackground: Boolean get() = !awaitsLobby && super.panoramaBackground

    private fun startLobby(): Boolean {
        if (!awaitsLobby) return false
        LobbyScene.start()
        return !LobbyScene.showing() || !LobbyScene.revealStarted()
    }

    protected fun guarded(action: () -> Unit) {
        val ok = FlashbackPrompts.failures.attempt("Flashback prompt failed, using its own screen", false) {
            action()
            true
        }
        if (!ok) ClientPlatform.setScreen(vanilla)
    }

    //? if >= 26.1 {
    override fun extractRenderState(ctx: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, tickDelta: Float) {
        if (startLobby()) ctx.fill(0, 0, width, height, LOADING_FILL)
        super.extractRenderState(ctx, mouseX, mouseY, tickDelta)
    }
    //?} else {
    /*override fun render(ctx: GuiGraphics, mouseX: Int, mouseY: Int, tickDelta: Float) {
        if (startLobby()) ctx.fill(0, 0, width, height, LOADING_FILL)
        super.render(ctx, mouseX, mouseY, tickDelta)
    }
    *///?}

    private companion object {
        const val LOADING_FILL = 0xFF0B1013.toInt()
    }
}

internal class SaveReplayPrompt(
    shell: ScreenShell,
    vanilla: Screen,
    private val hooks: FlashbackPrompts.SaveHooks,
) : FlashbackPromptScreen(shell, hooks.previous.get(vanilla) as Screen?, vanilla) {
    private var name by mutableStateOf(hooks.replayName.get(vanilla) as String? ?: "")
    private var fileName by mutableStateOf(currentFileName())
    private var confirmDelete by mutableStateOf(false)

    override val title: String
        get() = Component.translatable(if (confirmDelete) "flashback.confirm_delete_replay" else "flashback.save_replay").string

    override fun tick() {
        super.tick()
        guarded { vanilla.tick() }
    }

    private fun currentFileName(): String = (hooks.savePath.get(vanilla) as Path?)?.fileName?.toString() ?: ""

    private fun rename(value: String) {
        name = value.take(MAX_NAME)
        guarded {
            hooks.setReplayName.invoke(vanilla, name)
            fileName = currentFileName()
        }
    }

    private fun pickFile() {
        val dialog = hooks.saveFileDialog ?: return
        guarded {
            val current = hooks.savePath.get(vanilla) as Path? ?: return@guarded
            @Suppress("UNCHECKED_CAST")
            val picked = dialog.invoke(null, current.parent.toString(), current.fileName.toString(), "Replay Archive", arrayOf("zip")) as CompletableFuture<String?>
            picked.thenAccept { path ->
                if (path != null) ClientPlatform.runOnMain {
                    guarded {
                        hooks.savePath.set(vanilla, Path.of(path))
                        hooks.generateFileName.setBoolean(vanilla, false)
                        fileName = currentFileName()
                    }
                }
            }
        }
    }

    private fun save() = guarded {
        hooks.save.invoke(vanilla)
        // A missing record folder makes Flashback open its error screen and keep the pending save.
        if (ClientPlatform.currentScreen() === this) ClientPlatform.setScreen(parent)
    }

    private fun delete() = guarded {
        hooks.delete.invoke(vanilla)
        ClientPlatform.setScreen(parent)
    }

    @Composable
    override fun Body() {
        val deleteLabel = Component.translatable("flashback.delete_replay").string
        if (confirmDelete) {
            ConnectionCard(shell, title, content = { ConnectionMessage(Component.translatable("flashback.confirm_delete_replay_message").string) }) {
                ConnectionAction(deleteLabel, tone = PolyTheme.current.error, onClick = ::delete)
                ConnectionAction(CommonComponents.GUI_CANCEL.string) { confirmDelete = false }
            }
            return
        }
        ConnectionCard(
            shell,
            title,
            content = {
                TextField(
                    value = name,
                    onValueChange = ::rename,
                    modifier = Modifier.fillMaxWidth(),
                    label = Component.translatable("flashback.replay_name").string,
                    maxLength = MAX_NAME,
                    onSubmit = ::save,
                )
                Spacer(Modifier.height(12.dp))
                val theme = PolyTheme.current
                Text(Component.translatable("flashback.filename").string, color = theme.mutedText, style = theme.typography.small, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(4.dp))
                TextButton(
                    text = fileName,
                    onClick = ::pickFile,
                    modifier = Modifier.fillMaxWidth(),
                    style = ControlStyle.Secondary,
                    enabled = hooks.saveFileDialog != null,
                )
            },
        ) {
            ConnectionAction(Component.translatable("flashback.save_replay").string, primary = true, onClick = ::save)
            ConnectionAction(deleteLabel) { confirmDelete = true }
        }
    }

    private companion object {
        const val MAX_NAME = 128
    }
}

internal class RecoverRecordingsPrompt(
    shell: ScreenShell,
    vanilla: Screen,
    private val hooks: FlashbackPrompts.RecoverHooks,
) : FlashbackPromptScreen(shell, hooks.lastScreen.get(vanilla) as Screen?, vanilla) {
    private val message = (hooks.message.get(vanilla) as Component?)?.string ?: ""

    override val title: String get() = vanilla.title.string

    private fun choose(option: String) = guarded {
        val value = hooks.options.getValue(option)
        @Suppress("UNCHECKED_CAST")
        val handler = hooks.handler.get(vanilla) as Consumer<Any>
        ClientPlatform.setScreen(parent)
        handler.accept(value)
    }

    @Composable
    override fun Body() {
        val theme = PolyTheme.current
        ConnectionCard(shell, title, content = { ConnectionMessage(message) }) {
            ConnectionAction(Component.translatable("flashback.recover").string, tone = theme.success) { choose("RECOVER") }
            ConnectionAction(Component.translatable("flashback.skip").string, tone = theme.warning) { choose("SKIP") }
            ConnectionAction(Component.translatable("flashback.delete").string, tone = theme.error) { choose("DELETE") }
        }
    }
}

//?}
