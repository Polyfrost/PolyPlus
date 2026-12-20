package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomModelData
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

//? if >= 26.1 {
import net.minecraft.client.gui.GuiGraphicsExtractor as Graphics
//?} else {
/*import net.minecraft.client.gui.GuiGraphics as Graphics
*///?}

//? if >= 1.21.11 {
import net.minecraft.resources.Identifier
//?} else {
/*import net.minecraft.resources.ResourceLocation as Identifier
*///?}

/** Draws Apollo cooldowns (above the hotbar) and stopwatches/timers (stacked on the right, or where the server says). */
object ApolloHudRenderer {
    private const val COOLDOWN_SPACING = 22
    private const val CLOCK_TOP = 30
    private val items = ConcurrentHashMap<ApolloIcon.Item, ItemStack>()

    @JvmStatic
    fun render(graphics: Graphics) {
        val mc = Minecraft.getInstance()
        if (ApolloOverlayRenderer.hudHidden(mc) || mc.level == null) return
        val width = mc.window.guiScaledWidth
        val height = mc.window.guiScaledHeight
        val now = ApolloHud.clock()

        val cooldowns = ApolloHud.cooldowns().sortedBy { it.name }
        var x = width / 2 - cooldowns.size * COOLDOWN_SPACING / 2
        val y = height - 70
        for (cooldown in cooldowns) {
            val left = (cooldown.durationMs - (now - cooldown.startMs)).coerceAtLeast(0)
            val fraction = if (cooldown.durationMs <= 0) 0f else left.toFloat() / cooldown.durationMs
            val style = cooldown.style
            graphics.fill(x - 1, y - 1, x + 17, y + 17, 0x80000000.toInt())
            drawIcon(graphics, mc, cooldown.icon, cooldown.name, x, y)
            val edge = style?.circleEdge
            if (edge != null) graphics.fill(x - 2, y + 17, x + 18, y + 21, edge or 0xFF000000.toInt())
            graphics.fill(x - 1, y + 18, x + 17, y + 20, if (edge != null) 0xFF000000.toInt() else 0x80000000.toInt())
            graphics.fill(x - 1, y + 18, x - 1 + (18 * fraction).toInt(), y + 20, ApolloHud.barColor(style, fraction))
            val seconds = if (left >= 10_000) "${left / 1000}" else "%.1f".format(Locale.ROOT, left / 1000.0)
            text(graphics, mc, Component.literal(seconds), x + 8 - mc.font.width(seconds) / 2, y + 22, style?.text ?: -1)
            x += COOLDOWN_SPACING
        }

        var stackY = CLOCK_TOP
        for (clock in ApolloHud.clocks().sortedBy { it.id }) {
            if (clock.hideWhenStopped && !clock.running) continue
            val value = ApolloHud.format(clock.shown(now), clock.format)
            val label = if (clock.name.isBlank()) value else "${clock.name}: $value"
            val textWidth = mc.font.width(label)
            val position = clock.position
            val (cx, cy) = if (position != null) {
                val px = position.x.toInt()
                val py = position.y.toInt()
                (if (px < 0) width + px - textWidth else px) to (if (py < 0) height + py else py)
            } else {
                (width - textWidth - 4) to stackY.also { stackY += 11 }
            }
            graphics.fill(cx - 2, cy - 2, cx + textWidth + 2, cy + 9, 0x60000000)
            text(graphics, mc, Component.literal(label), cx, cy, clock.textArgb ?: -1)
        }

        // height limit: how many blocks are left, under the crosshair, once the player is close
        val player = mc.player
        val limit = player?.let { ApolloHeightLimits.shown(it.y) }
        if (limit != null) {
            val (override, blocks) = limit
            val name = override.displayNameJson.ifBlank { null }?.let(ApolloOverlayRenderer::parse) ?: Component.literal("Height limit")
            // siblings under an unstyled parent: the name keeps the server's colours, the status takes the warning colour
            val line = Component.empty().append(name).append(Component.literal(": " + ApolloHeightLimits.status(blocks)))
            val lineWidth = mc.font.width(line)
            val lx = width / 2 - lineWidth / 2
            val ly = height / 2 + 14
            graphics.fill(lx - 2, ly - 2, lx + lineWidth + 2, ly + 9, 0x60000000)
            text(graphics, mc, line, lx, ly, ApolloHeightLimits.argb(blocks))
        }
    }

    internal fun drawIcon(graphics: Graphics, mc: Minecraft, icon: ApolloIcon?, name: String, x: Int, y: Int) {
        val stack = (icon as? ApolloIcon.Item)?.let(::item)
        if (stack != null) {
            //? if >= 26.1 {
            graphics.item(stack, x, y)
            //?} else {
            /*graphics.renderItem(stack, x, y)
            *///?}
        } else {
            val initial = name.substringAfter(':').take(1).uppercase()
            text(graphics, mc, Component.literal(initial), x + 8 - mc.font.width(initial) / 2, y + 4, -1)
        }
    }

    /** Apollo sends Bukkit material names ("ENDER_PEARL") or namespaced ids ("minecraft:ender_pearl"). */
    private fun item(icon: ApolloIcon.Item): ItemStack? = items.getOrPut(icon) {
        val name = icon.name.orEmpty()
        val id = Identifier.tryParse(if (':' in name) name.lowercase(Locale.ROOT) else "minecraft:" + name.lowercase(Locale.ROOT))
        val item = id?.let { BuiltInRegistries.ITEM.getOptional(it).orElse(null) }
        if (item == null || item == Items.AIR) return@getOrPut ItemStack.EMPTY
        ItemStack(item).apply {
            if (icon.customModelData == 0) return@apply
            //? if >= 1.21.4 {
            set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(listOf(icon.customModelData.toFloat()), emptyList(), emptyList(), emptyList()))
            //?} else {
            /*set(DataComponents.CUSTOM_MODEL_DATA, CustomModelData(icon.customModelData))
            *///?}
        }
    }.takeIf { !it.isEmpty }

    internal fun text(graphics: Graphics, mc: Minecraft, text: Component, x: Int, y: Int, color: Int) {
        //? if >= 26.1 {
        graphics.text(mc.font, text, x, y, color or 0xFF000000.toInt(), true)
        //?} else {
        /*graphics.drawString(mc.font, text, x, y, color or 0xFF000000.toInt(), true)
        *///?}
    }
}
//?} else {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiElement
import net.minecraft.client.render.Window
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.client.render.platform.Lighting
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.resource.Identifier
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

// 1.8.9: draws Apollo cooldowns (above the hotbar) and stopwatches/timers, like the newer versions.
object ApolloHudRenderer {
    private const val COOLDOWN_SPACING = 22
    private const val CLOCK_TOP = 30
    private val items = ConcurrentHashMap<ApolloIcon.Item, Any>()

    @JvmStatic
    fun render() {
        val mc = Minecraft.getInstance()
        if (ApolloOverlayRenderer.hudHidden(mc) || mc.world == null) return
        val window = Window(mc)
        val width = window.scaledWidth.toInt()
        val height = window.scaledHeight.toInt()
        val now = ApolloHud.clock()
        val font = mc.textRenderer

        val cooldowns = ApolloHud.cooldowns().sortedBy { it.name }
        var x = width / 2 - cooldowns.size * COOLDOWN_SPACING / 2
        val y = height - 70
        for (cooldown in cooldowns) {
            val left = (cooldown.durationMs - (now - cooldown.startMs)).coerceAtLeast(0)
            val fraction = if (cooldown.durationMs <= 0) 0f else left.toFloat() / cooldown.durationMs
            val style = cooldown.style
            GuiElement.fill(x - 1, y - 1, x + 17, y + 17, 0x80000000.toInt())
            drawIcon(mc, cooldown.icon, cooldown.name, x, y)
            val edge = style?.circleEdge
            if (edge != null) GuiElement.fill(x - 2, y + 17, x + 18, y + 21, edge or 0xFF000000.toInt())
            GuiElement.fill(x - 1, y + 18, x + 17, y + 20, if (edge != null) 0xFF000000.toInt() else 0x80000000.toInt())
            GuiElement.fill(x - 1, y + 18, x - 1 + (18 * fraction).toInt(), y + 20, ApolloHud.barColor(style, fraction))
            val seconds = if (left >= 10_000) "${left / 1000}" else "%.1f".format(Locale.ROOT, left / 1000.0)
            text(mc, seconds, x + 8 - font.getWidth(seconds) / 2, y + 22, style?.text ?: -1)
            x += COOLDOWN_SPACING
        }

        var stackY = CLOCK_TOP
        for (clock in ApolloHud.clocks().sortedBy { it.id }) {
            if (clock.hideWhenStopped && !clock.running) continue
            val value = ApolloHud.format(clock.shown(now), clock.format)
            val label = if (clock.name.isBlank()) value else "${clock.name}: $value"
            val textWidth = font.getWidth(label)
            val position = clock.position
            val (cx, cy) = if (position != null) {
                val px = position.x.toInt()
                val py = position.y.toInt()
                (if (px < 0) width + px - textWidth else px) to (if (py < 0) height + py else py)
            } else {
                (width - textWidth - 4) to stackY.also { stackY += 11 }
            }
            GuiElement.fill(cx - 2, cy - 2, cx + textWidth + 2, cy + 9, 0x60000000)
            text(mc, label, cx, cy, clock.textArgb ?: -1)
        }

        // height limit: how many blocks are left, under the crosshair, once the player is close
        val limit = mc.player?.let { ApolloHeightLimits.shown(it.y) }
        if (limit != null) {
            val (override, blocks) = limit
            val name = override.displayNameJson.ifBlank { null }?.let(ApolloOverlayRenderer::parse) ?: "Height limit"
            val line = name + "§r: " + ApolloHeightLimits.status(blocks)
            val lineWidth = font.getWidth(line)
            val lx = width / 2 - lineWidth / 2
            val ly = height / 2 + 14
            GuiElement.fill(lx - 2, ly - 2, lx + lineWidth + 2, ly + 9, 0x60000000)
            text(mc, line, lx, ly, ApolloHeightLimits.argb(blocks))
        }
    }

    internal fun drawIcon(mc: Minecraft, icon: ApolloIcon?, name: String, x: Int, y: Int) {
        val stack = (icon as? ApolloIcon.Item)?.let(::item)
        if (stack != null) {
            Lighting.turnOnGui()
            GlStateManager.enableRescaleNormal()
            mc.itemRenderer.renderGuiItem(stack, x, y)
            GlStateManager.disableRescaleNormal()
            Lighting.turnOff()
        } else {
            val initial = name.substringAfter(':').take(1).uppercase()
            text(mc, initial, x + 8 - mc.textRenderer.getWidth(initial) / 2, y + 4, -1)
        }
    }

    // Apollo sends Bukkit material names ("ENDER_PEARL") or namespaced ids ("minecraft:ender_pearl"). Newer servers name
    // flattened items 1.8.9 doesn't have ("minecraft:red_bed"); shorter endings of the name ("bed") find the base item.
    // Servers may send a numeric id instead, and the custom model data is the item's damage here.
    private fun item(icon: ApolloIcon.Item): ItemStack? = (items.getOrPut(icon) {
        val name = icon.name.orEmpty()
        val id = if (':' in name) name.lowercase(Locale.ROOT) else "minecraft:" + name.lowercase(Locale.ROOT)
        val namespace = id.substringBefore(':')
        val parts = id.substringAfter(':').split('_')
        parts.indices.asSequence()
            .mapNotNull { Item.REGISTRY.get(Identifier(namespace + ":" + parts.drop(it).joinToString("_"))) }
            .firstOrNull().let { it ?: Item.byId(icon.id) }?.let { ItemStack(it, 1, icon.customModelData) } ?: Unit
    } as? ItemStack)

    internal fun text(mc: Minecraft, text: String, x: Int, y: Int, color: Int) {
        mc.textRenderer.drawWithShadow(text, x.toFloat(), y.toFloat(), color or 0xFF000000.toInt())
    }
}
*///?}
