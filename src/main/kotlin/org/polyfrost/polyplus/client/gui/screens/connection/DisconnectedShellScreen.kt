package org.polyfrost.polyplus.client.gui.screens.connection

//? if > 1.8.9 {
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
//? if >= 26.3 {
import com.mojang.blaze3d.Blaze3D
//?} elif >= 1.21.11 {
/*import net.minecraft.util.Util
*///?} else {
/*import net.minecraft.Util
*///?}
import net.minecraft.client.Minecraft
//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor
//?} else {
/*import net.minecraft.client.gui.GuiGraphics
*///?}
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.ConfirmLinkScreen
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import net.minecraft.client.gui.screens.TitleScreen
import net.minecraft.client.multiplayer.resolver.ServerAddress
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen
import org.polyfrost.polyplus.client.launcher.SessionRefresh
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.utils.ClientPlatform

class DisconnectedShellScreen(shell: ScreenShell, val vanilla: DisconnectedScreen) :
    ShellScreen(shell, vanilla.parent) {
    private val details = vanilla.details
    private val prompt = SessionRefresh.createPrompt()
    private val promptButton: Button? = prompt?.let { p -> Button.builder(p.label()) { p.onPress() }.width(200).build() }
    private val hold = SceneHold(this)
    private val server = ConnectionTarget.server?.takeIf { it.ip != P2PSessionManager.P2P_PLACEHOLDER_IP }
    private val serverName = server?.let { ConnectionTarget.title() }

    private var refreshLabel by mutableStateOf<String?>(null)
    private var refreshEnabled by mutableStateOf(false)
    private var canRejoin by mutableStateOf(P2PSessionManager.canRejoin())

    init {
        if (prompt != null && promptButton != null) prompt.attach(promptButton, this)
        syncPrompt()
    }

    override val shellTitle: String get() = PauseText.of(vanilla.title)

    override val closeOnEscape: Boolean get() = false

    override val chrome: Boolean get() = false

    override fun init() {
        hold.attach(shell)
        super.init()
    }

    override fun removed() {
        hold.detach()
        super.removed()
    }

    //? if >= 26.1 {
    override fun extractRenderState(ctx: GuiGraphicsExtractor) {
        if (shell == ScreenShell.Lobby) LobbyScene.start()
        hold.frame()
        super.extractRenderState(ctx)
        hold.veil(ctx, width, height)
    }
    //?} else {
    /*override fun render(ctx: GuiGraphics, mouseX: Int, mouseY: Int, tickDelta: Float) {
        if (shell == ScreenShell.Lobby) LobbyScene.start()
        hold.frame()
        super.render(ctx, mouseX, mouseY, tickDelta)
        hold.veil(ctx, width, height)
    }
    *///?}

    override fun tick() {
        super.tick()
        hold.settle()
        hold.tick()
        syncPrompt()
        canRejoin = P2PSessionManager.canRejoin()
    }

    private fun syncPrompt() {
        val button = promptButton ?: return
        refreshLabel = PauseText.of(button.message)
        refreshEnabled = button.active
    }

    private fun leave() {
        hold.leave {
            if (Minecraft.getInstance().allowsMultiplayer()) ClientPlatform.setScreen(parent)
            else ClientPlatform.setScreen(TitleScreen())
        }
    }

    private fun reconnect() {
        val data = server ?: return
        val back = parent ?: return
        ConnectScreen.startConnecting(back, Minecraft.getInstance(), ServerAddress.parseString(data.ip), data, false, null)
    }

    private fun leaveLabel(): String =
        if (Minecraft.getInstance().allowsMultiplayer()) PauseText.of(vanilla.buttonText)
        else PauseText.translate("gui.toTitle")

    @Composable
    override fun Content() {
        if (hold.kept) HeldSceneFrame(hold) { Body() } else super.Content()
    }

    @Composable
    override fun Body() {
        ConnectionCard(
            shell,
            shellTitle,
            server,
            serverName,
            content = { ConnectionMessage(PauseText.of(details.reason())) },
        ) {
            details.bugReportLink().orElse(null)?.let { uri ->
                ConnectionAction(PauseText.translate("gui.report_to_server")) {
                    ConfirmLinkScreen.confirmLinkNow(this@DisconnectedShellScreen, uri, false)
                }
            }
            details.report().orElse(null)?.let { report ->
                ConnectionAction(PauseText.translate("gui.open_report_dir")) {
                    //? if >= 26.3 {
                    Blaze3D.openPath(report.parent)
                    //?} else {
                    /*Util.getPlatform().openPath(report.parent)
                    *///?}
                }
            }
            refreshLabel?.let { label ->
                ConnectionAction(label, enabled = refreshEnabled) { prompt?.onPress() }
            }
            if (canRejoin) ConnectionAction("Rejoin world", primary = true) { P2PSessionManager.rejoin() }
            if (server != null) ConnectionAction(PauseText.translate("polyplus.reconnect"), onClick = ::reconnect)
            ConnectionAction(leaveLabel(), primary = !canRejoin, onClick = ::leave)
        }
    }
}
//?} elif = 1.8.9 {
/*import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.DisconnectedScreen
import net.minecraft.client.gui.components.Button
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import org.polyfrost.polyplus.client.gui.screens.ScreenShell
import org.polyfrost.polyplus.client.gui.screens.ShellScreen
import org.polyfrost.polyplus.client.launcher.SessionRefresh
import org.polyfrost.polyplus.client.lobby.LobbyI18n
import org.polyfrost.polyplus.client.lobby.LobbyScene
import org.polyfrost.polyplus.client.network.p2p.P2PSessionManager
import org.polyfrost.polyplus.client.utils.ClientPlatform

class DisconnectedShellScreen(shell: ScreenShell, val vanilla: DisconnectedScreen) :
    ShellScreen(shell, vanilla.parent) {
    private val heading = PauseText.of(vanilla.title, TITLE_KEYS.firstOrNull { LobbyI18n.get(it) == vanilla.title })
    private val reason = vanilla.reason.formattedString.let { if (PauseText.hasPackGlyphs(it)) PauseText.of(vanilla.reason) else it }
    private val prompt = SessionRefresh.createPrompt()
    private val promptButton: Button? = prompt?.let { p -> Button(0, 0, 0, p.label().string) }
    private val hold = SceneHold(this)
    private val server = ConnectionTarget.server?.takeIf { it.ip != P2PSessionManager.P2P_PLACEHOLDER_IP }
    private val serverName = server?.let { ConnectionTarget.title() }

    private var refreshLabel by mutableStateOf<String?>(null)
    private var refreshEnabled by mutableStateOf(false)
    private var canRejoin by mutableStateOf(P2PSessionManager.canRejoin())

    init {
        if (prompt != null && promptButton != null) prompt.attach(promptButton, this)
        syncPrompt()
    }

    override val shellTitle: String get() = heading

    override val closeOnEscape: Boolean get() = false

    override val chrome: Boolean get() = false

    override fun init() {
        hold.attach(shell)
        super.init()
    }

    override fun removed() {
        hold.detach()
        super.removed()
    }

    override fun render(mouseX: Int, mouseY: Int, tickDelta: Float) {
        if (shell == ScreenShell.Lobby) LobbyScene.start()
        hold.frame()
        super.render(mouseX, mouseY, tickDelta)
        hold.veil(width, height)
    }

    override fun tick() {
        super.tick()
        hold.settle()
        hold.tick()
        syncPrompt()
        canRejoin = P2PSessionManager.canRejoin()
    }

    private fun syncPrompt() {
        val button = promptButton ?: return
        refreshLabel = PauseText.of(button.message, null)
        refreshEnabled = button.active
    }

    private fun leave() {
        hold.leave { ClientPlatform.setScreen(parent) }
    }

    private fun reconnect() {
        val data = server ?: return
        val back = parent ?: return
        ClientPlatform.setScreen(ConnectScreen(back, Minecraft.getInstance(), data.entry))
    }

    @Composable
    override fun Content() {
        if (hold.kept) HeldSceneFrame(hold) { Body() } else super.Content()
    }

    @Composable
    override fun Body() {
        ConnectionCard(
            shell,
            shellTitle,
            server,
            serverName,
            content = { ConnectionMessage(reason) },
        ) {
            refreshLabel?.let { label ->
                ConnectionAction(label, enabled = refreshEnabled) { prompt?.onPress() }
            }
            if (canRejoin) ConnectionAction("Rejoin world", primary = true) { P2PSessionManager.rejoin() }
            if (server != null) ConnectionAction(PauseText.translate("polyplus.reconnect"), onClick = ::reconnect)
            ConnectionAction(PauseText.translate("gui.toMenu"), primary = !canRejoin, onClick = ::leave)
        }
    }

    private companion object {
        val TITLE_KEYS = listOf("disconnect.lost", "connect.failed")
    }
}
*///?}
