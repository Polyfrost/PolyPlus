package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.MutableComponent
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.ping.PingCanvas
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.mixin.client.access.ChatComponentAccessor
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Chat
import java.util.Collections
import kotlin.math.hypot

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor as Graphics
import net.minecraft.client.multiplayer.chat.GuiMessage
//?} else {
/*import net.minecraft.client.gui.GuiGraphics as Graphics
import net.minecraft.client.GuiMessage
*///?}

/**
 * Apollo live chat messages: chat lines the server can rewrite or take back by id. Each one is a component PolyPlus
 * keeps; updating swaps its contents in place, so the line keeps its spot in the chat.
 */
object ApolloLiveChat {
    // as many lines as the chat keeps; the oldest is let go first
    private const val MAX_MESSAGES = 100

    private val messages = Collections.synchronizedMap(LinkedHashMap<Int, MutableComponent>())

    fun initialize() {
        ApolloFeatures.on<Chat.DisplayLive> { message -> ClientPlatform.runOnMain { display(message.messageId, message.json) } }
        ApolloFeatures.on<Chat.RemoveLive> { message -> ClientPlatform.runOnMain { remove(message.messageId) } }
        ApolloFeatures.onReset { messages.clear() }
    }

    private fun display(id: Int, json: String) {
        val content = ApolloOverlayRenderer.parse(json)
        val existing = messages[id]
        val index = if (existing == null) -1 else allMessages().indexOfFirst { it.content() === existing }
        if (existing != null && index >= 0) {
            existing.siblings.clear()
            existing.siblings.add(content)
            allMessages()[index] = renewed(allMessages()[index])
            rebuild()
            return
        }
        messages.remove(id)
        if (messages.size >= MAX_MESSAGES) messages.remove(messages.keys.first())
        val line = Component.empty().append(content)
        messages[id] = line
        val chat = chat()
        //? if >= 26.1 {
        chat.addServerSystemMessage(line)
        //?} else {
        /*chat.addMessage(line)
        *///?}
    }

    private fun remove(id: Int) {
        val line = messages.remove(id) ?: return
        if (allMessages().removeIf { it.content() === line }) rebuild()
    }

    /** The same chat line as if it was just sent, so a line that keeps updating doesn't fade out. */
    private fun renewed(message: GuiMessage): GuiMessage {
        //? if >= 26.2 {
        val now = Minecraft.getInstance().gui.hud.guiTicks
        //?} else {
        /*val now = Minecraft.getInstance().gui.guiTicks
        *///?}
        //? if >= 26.1 {
        return GuiMessage(now, message.content(), message.signature(), message.source(), message.tag())
        //?} else {
        /*return GuiMessage(now, message.content(), message.signature(), message.tag())
        *///?}
    }

    /** Wraps the chat's lines again without moving a player who is reading older messages. */
    private fun rebuild() {
        val chat = chat()
        val scroll = (chat as ChatComponentAccessor).`polyplus$scroll`()
        chat.rescaleChat()
        chat.scrollChat(scroll)
    }

    @Suppress("UNCHECKED_CAST")
    private fun allMessages() = (chat() as ChatComponentAccessor).`polyplus$allMessages`() as MutableList<GuiMessage>

    private fun chat(): ChatComponent =
        //? if >= 26.2 {
        Minecraft.getInstance().gui.hud.chat
        //?} else {
        /*Minecraft.getInstance().gui.chat
        *///?}

    /** The current text of a live message, for tests and the rig. */
    fun text(id: Int): String? = messages[id]?.string
}

/**
 * Apollo chat buttons: a row of server buttons in the 320x20 strip between the chat input and the chat log, shown
 * while the chat is open. Clicking one runs its command, opens its link (after asking) or does its client action.
 */
object ApolloChatButtons {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    const val BOX_WIDTH = 320
    const val BOX_HEIGHT = 20
    private const val DEFAULT_BACKGROUND = 0x80000000.toInt()

    private val buttons = LinkedHashMap<String, Chat.Button>()

    fun initialize() {
        ApolloFeatures.on<Chat.DisplayButtons> { message ->
            synchronized(buttons) { message.buttons.forEach { if (buttons.size < Chat.MAX_BUTTONS || it.id in buttons) buttons[it.id] = it } }
        }
        ApolloFeatures.on<Chat.UpdateButton> { update ->
            synchronized(buttons) {
                val button = buttons[update.id] ?: return@on
                buttons[update.id] = button.copy(content = update.content ?: button.content, tooltipJson = update.tooltipJson ?: button.tooltipJson)
            }
        }
        ApolloFeatures.on<Chat.RemoveButton> { synchronized(buttons) { buttons.remove(it.id) } }
        ApolloFeatures.on<Chat.ResetButtons> { synchronized(buttons) { buttons.clear() } }
        ApolloFeatures.onReset { synchronized(buttons) { buttons.clear() } }
    }

    fun buttons(): List<Chat.Button> = synchronized(buttons) { buttons.values.toList() }

    /** Top-left corner of the button box: just above the chat input, at the chat's left edge. */
    private fun boxX() = 2

    private fun boxY() = Minecraft.getInstance().window.guiScaledHeight - 14 - BOX_HEIGHT - 2

    /** The button's rectangle on screen (left, top, right, bottom), clamped into the box. */
    fun bounds(button: Chat.Button): IntArray {
        val width = (button.size?.first ?: 56f).toInt().coerceIn(1, BOX_WIDTH)
        val height = (button.size?.second ?: 16f).toInt().coerceIn(1, BOX_HEIGHT)
        val x = (button.position?.x ?: 0f).toInt().coerceIn(0, BOX_WIDTH - width)
        val y = (button.position?.y ?: 0f).toInt().coerceIn(0, BOX_HEIGHT - height)
        if (button.shape == Chat.Shape.CIRCLE) {
            val diameter = minOf(width, height)
            val circleLeft = boxX() + x + (width - diameter) / 2
            val circleTop = boxY() + y + (height - diameter) / 2
            return intArrayOf(circleLeft, circleTop, circleLeft + diameter, circleTop + diameter)
        }
        val left = boxX() + x
        val top = boxY() + y
        return intArrayOf(left, top, left + width, top + height)
    }

    private fun contains(button: Chat.Button, x: Double, y: Double): Boolean {
        val (left, top, right, bottom) = bounds(button)
        if (button.shape == Chat.Shape.CIRCLE) return hypot(x - (left + right) / 2.0, y - (top + bottom) / 2.0) <= (right - left) / 2.0
        return x >= left && x < right && y >= top && y < bottom
    }

    @JvmStatic
    fun render(graphics: Graphics, mouseX: Int, mouseY: Int) {
        val all = buttons()
        if (all.isEmpty()) return
        val mc = Minecraft.getInstance()
        var hovered: Chat.Button? = null
        for (button in all) {
            val (left, top, right, bottom) = bounds(button)
            val hover = contains(button, mouseX.toDouble(), mouseY.toDouble())
            if (hover) hovered = button
            val background = (if (hover) button.hoveredBackground else null) ?: button.background ?: DEFAULT_BACKGROUND
            val border = (if (hover) button.hoveredBorder else null) ?: button.border ?: background
            if (button.shape == Chat.Shape.CIRCLE) {
                val canvas = PingCanvas(graphics)
                canvas.disc(left, top, right - left, border)
                canvas.disc(left + 1, top + 1, right - left - 2, background)
            } else {
                graphics.fill(left, top, right, bottom, border)
                graphics.fill(left + 1, top + 1, right - 1, bottom - 1, background)
            }
            drawContent(graphics, mc, button, left, top, right, bottom)
        }
        val tooltip = hovered?.tooltipJson?.takeIf { it.isNotEmpty() } ?: return
        val lines = tooltip.map(ApolloOverlayRenderer::parse)
        val width = lines.maxOf { mc.font.width(it) }
        val x = (mouseX + 8).coerceAtMost(mc.window.guiScaledWidth - width - 4)
        val y = (mouseY - 12 - lines.size * 10).coerceAtLeast(2)
        graphics.fill(x - 3, y - 3, x + width + 3, y + lines.size * 10 + 1, 0xF0100010.toInt())
        lines.forEachIndexed { i, line -> ApolloHudRenderer.text(graphics, mc, line, x, y + i * 10, -1) }
    }

    /** Text and icon parts laid out left to right, centred in the button. */
    private fun drawContent(graphics: Graphics, mc: Minecraft, button: Chat.Button, left: Int, top: Int, right: Int, bottom: Int) {
        val content = button.content ?: return
        val parts = content.parts
        val widths = parts.map { if (it is Chat.Part.Text) mc.font.width(ApolloOverlayRenderer.parse(it.json)) else 16 }
        val width = widths.sum() + 2 * (parts.size - 1)
        if (width <= 0) return
        val height = if (parts.any { it is Chat.Part.Icon }) 16 else 8
        // an unset scale arrives as 0; a larger one than fits would spill over the chat and other buttons
        val scale = minOf(content.scale.takeIf { it > 0f } ?: 1f, (right - left) / width.toFloat(), (bottom - top) / height.toFloat())
        val canvas = PingCanvas(graphics)
        canvas.push((left + right) / 2f, (top + bottom) / 2f, scale)
        var x = -width / 2
        parts.forEachIndexed { i, part ->
            when (part) {
                is Chat.Part.Text -> ApolloHudRenderer.text(graphics, mc, ApolloOverlayRenderer.parse(part.json), x, -4, -1)
                is Chat.Part.Icon -> ApolloHudRenderer.drawIcon(graphics, mc, part.icon, "?", x, -8)
            }
            x += widths[i] + 2
        }
        canvas.pop()
    }

    /** Runs the button under the mouse; true when one was clicked. */
    @JvmStatic
    fun click(mouseX: Double, mouseY: Double): Boolean {
        val button = buttons().lastOrNull { contains(it, mouseX, mouseY) } ?: return false
        when (val action = button.action) {
            is Chat.Action.RunCommand -> {
                val command = action.command
                val connection = Minecraft.getInstance().connection ?: return true
                if (command.startsWith("/")) connection.sendCommand(command.substring(1)) else connection.sendChat(command)
            }
            is Chat.Action.OpenUrl -> openUrl(action.url)
            is Chat.Action.Client -> LOGGER.debug("Apollo chat button client action {} is not supported", action.action)
            null -> {}
        }
        return true
    }

    private fun openUrl(url: String) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return
        val previous = ClientPlatform.currentScreen()
        val title = Component.translatable("polyplus.apollo.link.title")
        ClientPlatform.setScreen(
            ConfirmScreen({ accepted ->
                if (accepted) ClientPlatform.openUri(url)
                ClientPlatform.setScreen(previous)
            }, title, Component.literal(url)),
        )
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.ChatMessage
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.gui.chat.ChatGui
import net.minecraft.client.gui.screen.ConfirmScreen
import net.minecraft.client.gui.screen.ConfirmationListener
import net.minecraft.client.gui.screen.game.ChatScreen
import net.minecraft.client.render.Window
import net.minecraft.client.resource.language.I18n
import net.minecraft.text.LiteralText
import net.minecraft.text.Text
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.ping.PingCanvas
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.mixin.client.apollo.ApolloChatGuiAccessor
import org.polyfrost.polyplus.server.TextComponents
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Chat
import java.util.Collections
import kotlin.math.hypot

// 1.8.9: Apollo live chat messages, chat lines the server can rewrite or take back by id, like the newer versions. Each
// one is a text PolyPlus keeps; updating swaps its contents in place and rebuilds the chat, so the line keeps its spot.
object ApolloLiveChat {
    // as many lines as the chat keeps; the oldest is let go first
    private const val MAX_MESSAGES = 100

    private val messages = Collections.synchronizedMap(LinkedHashMap<Int, LiteralText>())

    fun initialize() {
        ApolloFeatures.on<Chat.DisplayLive> { message -> ClientPlatform.runOnMain { display(message.messageId, message.json) } }
        ApolloFeatures.on<Chat.RemoveLive> { message -> ClientPlatform.runOnMain { remove(message.messageId) } }
        ApolloFeatures.onReset { messages.clear() }
    }

    private fun display(id: Int, json: String) {
        val content = parse(json)
        val existing = messages[id]
        val index = if (existing == null) -1 else allMessages().indexOfFirst { it.text === existing }
        if (existing != null && index >= 0) {
            existing.siblings.clear()
            existing.append(content)
            // as if it was just sent, so a line that keeps updating doesn't fade out
            allMessages()[index] = ChatMessage(Minecraft.getInstance().gui.ticks, existing, allMessages()[index].id)
            rebuild()
            return
        }
        messages.remove(id)
        if (messages.size >= MAX_MESSAGES) messages.remove(messages.keys.first())
        val line = LiteralText("")
        line.append(content)
        messages[id] = line
        chat().addMessage(line)
    }

    private fun remove(id: Int) {
        val line = messages.remove(id) ?: return
        if (allMessages().removeIf { it.text === line }) rebuild()
    }

    // Wraps the chat's lines again without moving a player who is reading older messages.
    private fun rebuild() {
        val chat = chat()
        val scroll = (chat as ApolloChatGuiAccessor).`polyplus$scroll`()
        chat.reset()
        chat.scroll(scroll)
    }

    private fun parse(json: String): Text =
        (if (TextComponents.nestsDeeperThan(json, TextComponents.MAX_COMPONENT_DEPTH)) null else runCatching { Text.Serializer.fromJson(json) }.getOrNull())
            ?: LiteralText(ApolloOverlayRenderer.parse(json))

    private fun allMessages(): MutableList<ChatMessage> = (chat() as ApolloChatGuiAccessor).`polyplus$messages`()

    private fun chat(): ChatGui = Minecraft.getInstance().gui.chat

    // The current text of a live message, for tests and the rig.
    fun text(id: Int): String? = messages[id]?.string
}

// 1.8.9: Apollo chat buttons, a row of server buttons in the 320x20 strip between the chat input and the chat log,
// shown while the chat is open. Clicking one runs its command, opens its link (after asking) or does its client action.
object ApolloChatButtons {
    private val LOGGER = LogManager.getLogger("PolyPlus/Apollo")
    const val BOX_WIDTH = 320
    const val BOX_HEIGHT = 20
    private const val DEFAULT_BACKGROUND = 0x80000000.toInt()

    private val buttons = LinkedHashMap<String, Chat.Button>()

    fun initialize() {
        ApolloFeatures.on<Chat.DisplayButtons> { message ->
            synchronized(buttons) { message.buttons.forEach { if (buttons.size < Chat.MAX_BUTTONS || it.id in buttons) buttons[it.id] = it } }
        }
        ApolloFeatures.on<Chat.UpdateButton> { update ->
            synchronized(buttons) {
                val button = buttons[update.id] ?: return@on
                buttons[update.id] = button.copy(content = update.content ?: button.content, tooltipJson = update.tooltipJson ?: button.tooltipJson)
            }
        }
        ApolloFeatures.on<Chat.RemoveButton> { synchronized(buttons) { buttons.remove(it.id) } }
        ApolloFeatures.on<Chat.ResetButtons> { synchronized(buttons) { buttons.clear() } }
        ApolloFeatures.onReset { synchronized(buttons) { buttons.clear() } }
    }

    fun buttons(): List<Chat.Button> = synchronized(buttons) { buttons.values.toList() }

    // Top-left corner of the button box: just above the chat input, at the chat's left edge.
    private fun boxX() = 2

    private fun boxY() = Window(Minecraft.getInstance()).scaledHeight.toInt() - 14 - BOX_HEIGHT - 2

    // How far the chat log moves up so its newest line clears the button box: vanilla's log ends 28 above the screen's bottom.
    @JvmStatic
    fun chatShift(): Int = if (Minecraft.getInstance().screen is ChatScreen && buttons().isNotEmpty()) 14 + BOX_HEIGHT + 2 - 28 else 0

    // The button's rectangle on screen (left, top, right, bottom), clamped into the box.
    fun bounds(button: Chat.Button): IntArray {
        val width = (button.size?.first ?: 56f).toInt().coerceIn(1, BOX_WIDTH)
        val height = (button.size?.second ?: 16f).toInt().coerceIn(1, BOX_HEIGHT)
        val x = (button.position?.x ?: 0f).toInt().coerceIn(0, BOX_WIDTH - width)
        val y = (button.position?.y ?: 0f).toInt().coerceIn(0, BOX_HEIGHT - height)
        if (button.shape == Chat.Shape.CIRCLE) {
            val diameter = minOf(width, height)
            val circleLeft = boxX() + x + (width - diameter) / 2
            val circleTop = boxY() + y + (height - diameter) / 2
            return intArrayOf(circleLeft, circleTop, circleLeft + diameter, circleTop + diameter)
        }
        val left = boxX() + x
        val top = boxY() + y
        return intArrayOf(left, top, left + width, top + height)
    }

    private fun contains(button: Chat.Button, x: Double, y: Double): Boolean {
        val (left, top, right, bottom) = bounds(button)
        if (button.shape == Chat.Shape.CIRCLE) return hypot(x - (left + right) / 2.0, y - (top + bottom) / 2.0) <= (right - left) / 2.0
        return x >= left && x < right && y >= top && y < bottom
    }

    @JvmStatic
    fun render(mouseX: Int, mouseY: Int) {
        val all = buttons()
        if (all.isEmpty()) return
        val mc = Minecraft.getInstance()
        var hovered: Chat.Button? = null
        for (button in all) {
            val (left, top, right, bottom) = bounds(button)
            val hover = contains(button, mouseX.toDouble(), mouseY.toDouble())
            if (hover) hovered = button
            val background = (if (hover) button.hoveredBackground else null) ?: button.background ?: DEFAULT_BACKGROUND
            val border = (if (hover) button.hoveredBorder else null) ?: button.border ?: background
            if (button.shape == Chat.Shape.CIRCLE) {
                val canvas = PingCanvas(null)
                canvas.disc(left, top, right - left, border)
                canvas.disc(left + 1, top + 1, right - left - 2, background)
            } else {
                GuiElement.fill(left, top, right, bottom, border)
                GuiElement.fill(left + 1, top + 1, right - 1, bottom - 1, background)
            }
            drawContent(mc, button, left, top, right, bottom)
        }
        val tooltip = hovered?.tooltipJson?.takeIf { it.isNotEmpty() } ?: return
        val lines = tooltip.map(ApolloOverlayRenderer::parse)
        val width = lines.maxOf { mc.textRenderer.getWidth(it) }
        val x = (mouseX + 8).coerceAtMost(Window(mc).scaledWidth.toInt() - width - 4)
        val y = (mouseY - 12 - lines.size * 10).coerceAtLeast(2)
        GuiElement.fill(x - 3, y - 3, x + width + 3, y + lines.size * 10 + 1, 0xF0100010.toInt())
        lines.forEachIndexed { i, line -> ApolloHudRenderer.text(mc, line, x, y + i * 10, -1) }
    }

    // Text and icon parts laid out left to right, centred in the button.
    private fun drawContent(mc: Minecraft, button: Chat.Button, left: Int, top: Int, right: Int, bottom: Int) {
        val content = button.content ?: return
        val parts = content.parts
        val widths = parts.map { if (it is Chat.Part.Text) mc.textRenderer.getWidth(ApolloOverlayRenderer.parse(it.json)) else 16 }
        val width = widths.sum() + 2 * (parts.size - 1)
        if (width <= 0) return
        val height = if (parts.any { it is Chat.Part.Icon }) 16 else 8
        // an unset scale arrives as 0; a larger one than fits would spill over the chat and other buttons
        val scale = minOf(content.scale.takeIf { it > 0f } ?: 1f, (right - left) / width.toFloat(), (bottom - top) / height.toFloat())
        val canvas = PingCanvas(null)
        canvas.push((left + right) / 2f, (top + bottom) / 2f, scale)
        var x = -width / 2
        parts.forEachIndexed { i, part ->
            when (part) {
                is Chat.Part.Text -> ApolloHudRenderer.text(mc, ApolloOverlayRenderer.parse(part.json), x, -4, -1)
                is Chat.Part.Icon -> ApolloHudRenderer.drawIcon(mc, part.icon, "?", x, -8)
            }
            x += widths[i] + 2
        }
        canvas.pop()
    }

    // Runs the button under the mouse; true when one was clicked.
    @JvmStatic
    fun click(mouseX: Double, mouseY: Double): Boolean {
        val button = buttons().lastOrNull { contains(it, mouseX, mouseY) } ?: return false
        when (val action = button.action) {
            is Chat.Action.RunCommand -> Minecraft.getInstance().player?.sendChat(action.command)
            is Chat.Action.OpenUrl -> openUrl(action.url)
            is Chat.Action.Client -> LOGGER.debug("Apollo chat button client action {} is not supported", action.action)
            null -> {}
        }
        return true
    }

    private fun openUrl(url: String) {
        if (!url.startsWith("https://") && !url.startsWith("http://")) return
        val previous = ClientPlatform.currentScreen()
        val title = I18n.translate("polyplus.apollo.link.title")
        val listener = ConfirmationListener { accepted, _ ->
            if (accepted) ClientPlatform.openUri(url)
            ClientPlatform.setScreen(previous)
        }
        ClientPlatform.setScreen(ConfirmScreen(listener, title, url, 0))
    }
}
*///?}
