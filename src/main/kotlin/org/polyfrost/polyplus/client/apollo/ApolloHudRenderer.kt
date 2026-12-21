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

/** Shared drawing helpers for Apollo icons and text; the cooldown, timer and height limit HUDs live in [ApolloHudElements]. */
object ApolloHudRenderer {
    private val items = ConcurrentHashMap<ApolloIcon.Item, ItemStack>()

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
    internal fun item(icon: ApolloIcon.Item): ItemStack? = items.getOrPut(icon) {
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
import net.minecraft.client.render.platform.GlStateManager
import net.minecraft.client.render.platform.Lighting
import net.minecraft.item.Item
import net.minecraft.item.ItemStack
import net.minecraft.resource.Identifier
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

// 1.8.9: shared drawing helpers for Apollo icons and text, like the newer versions.
object ApolloHudRenderer {
    private val items = ConcurrentHashMap<ApolloIcon.Item, Any>()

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
    internal fun item(icon: ApolloIcon.Item): ItemStack? = (items.getOrPut(icon) {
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
