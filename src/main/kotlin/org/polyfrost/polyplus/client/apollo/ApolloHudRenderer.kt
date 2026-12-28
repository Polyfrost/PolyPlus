package org.polyfrost.polyplus.client.apollo

//? if > 1.8.9 {
import net.minecraft.client.Minecraft
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.Component
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.CustomModelData
import org.polyfrost.polyplus.client.PolyPlusConfig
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

/**
 * Shared drawing helpers for Apollo icons and text, and the clocks a server placed itself; the cooldown, timer and
 * height limit HUDs live in [ApolloHudElements].
 */
object ApolloHudRenderer {
    private const val MAX_CACHED_ITEMS = 256
    private val items = ConcurrentHashMap<ApolloIcon.Item, ItemStack>()

    /** Stopwatches and timers with a server position, each where the server put it; the rest are in the timers HUD. */
    @JvmStatic
    fun renderClocks(graphics: Graphics) {
        val mc = Minecraft.getInstance()
        if (!PolyPlusConfig.apolloTimers || ApolloOverlayRenderer.hudHidden(mc) || mc.level == null) return
        val width = mc.window.guiScaledWidth
        val height = mc.window.guiScaledHeight
        val now = ApolloHud.clock()
        for (clock in ApolloHud.clocks()) {
            val position = clock.position ?: continue
            if (clock.hideWhenStopped && !clock.running) continue
            val label = ApolloHud.format(clock.shown(now), clock.format)
            val textWidth = mc.font.width(label)
            // negative coordinates count from the right and bottom edges
            val x = position.x.toInt().let { if (it < 0) width + it - textWidth else it }
            val y = position.y.toInt().let { if (it < 0) height + it else it }
            graphics.fill(x - 2, y - 2, x + textWidth + 2, y + 9, 0x60000000)
            text(graphics, mc, Component.literal(label), x, y, clock.textArgb ?: -1)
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
    internal fun item(icon: ApolloIcon.Item): ItemStack? = items.also { if (it.size >= MAX_CACHED_ITEMS) it.clear() }.getOrPut(icon) {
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

    internal fun displayName(icon: ApolloIcon.Item): String? = item(icon)?.hoverName?.string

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
import com.mojang.blaze3d.platform.GlStateManager
import com.mojang.blaze3d.platform.Lighting
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.resources.Identifier
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

// 1.8.9: shared drawing helpers for Apollo icons and text, and server-placed clocks, like the newer versions.
object ApolloHudRenderer {
    private const val MAX_CACHED_ITEMS = 256
    private val items = ConcurrentHashMap<ApolloIcon.Item, Any>()

    @JvmStatic
    fun renderClocks() {
        val mc = Minecraft.getInstance()
        if (!PolyPlusConfig.apolloTimers || ApolloOverlayRenderer.hudHidden(mc) || mc.level == null) return
        val window = Window(mc)
        val width = window.scaledWidth.toInt()
        val height = window.scaledHeight.toInt()
        val now = ApolloHud.clock()
        for (clock in ApolloHud.clocks()) {
            val position = clock.position ?: continue
            if (clock.hideWhenStopped && !clock.running) continue
            val label = ApolloHud.format(clock.shown(now), clock.format)
            val textWidth = mc.font.width(label)
            val x = position.x.toInt().let { if (it < 0) width + it - textWidth else it }
            val y = position.y.toInt().let { if (it < 0) height + it else it }
            GuiElement.fill(x - 2, y - 2, x + textWidth + 2, y + 9, 0x60000000)
            text(mc, label, x, y, clock.textArgb ?: -1)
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
            text(mc, initial, x + 8 - mc.font.width(initial) / 2, y + 4, -1)
        }
    }

    // Apollo sends Bukkit material names ("ENDER_PEARL") or namespaced ids ("minecraft:ender_pearl"). Newer servers name
    // flattened items 1.8.9 doesn't have ("minecraft:red_bed"); shorter endings of the name ("bed") find the base item.
    // Servers may send a numeric id instead, and the custom model data is the item's damage here.
    internal fun item(icon: ApolloIcon.Item): ItemStack? = (items.also { if (it.size >= MAX_CACHED_ITEMS) it.clear() }.getOrPut(icon) {
        val name = icon.name.orEmpty()
        val id = if (':' in name) name.lowercase(Locale.ROOT) else "minecraft:" + name.lowercase(Locale.ROOT)
        val namespace = id.substringBefore(':')
        val parts = id.substringAfter(':').split('_')
        parts.indices.asSequence()
            .mapNotNull { Item.REGISTRY.get(Identifier.fromNamespaceAndPath(namespace + ":" + parts.drop(it).joinToString("_"))) }
            .firstOrNull().let { it ?: Item.byId(icon.id) }?.let { ItemStack(it, 1, icon.customModelData) } ?: Unit
    } as? ItemStack)

    /** Null when the item is only a stand-in for a name 1.8.9 doesn't have, like the golden apple for an enchanted one. */
    internal fun displayName(icon: ApolloIcon.Item): String? {
        val stack = item(icon) ?: return null
        val name = icon.name?.lowercase(Locale.ROOT)?.substringAfter(':')
        val exact = name.isNullOrEmpty() || Item.getId(stack.item) == icon.id ||
            Item.REGISTRY.getKey(stack.item)?.toString()?.substringAfter(':') == name
        return if (exact) stack.legacyHoverName else null
    }

    internal fun text(mc: Minecraft, text: String, x: Int, y: Int, color: Int) {
        mc.font.drawWithShadow(text, x.toFloat(), y.toFloat(), color or 0xFF000000.toInt())
    }
}
*///?}
