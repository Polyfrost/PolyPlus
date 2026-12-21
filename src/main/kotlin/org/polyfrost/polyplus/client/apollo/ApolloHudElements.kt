@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.apollo

import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import net.minecraft.client.Minecraft
import net.minecraft.resources.Identifier
import org.polyfrost.compose.composables.NodeBox
import org.polyfrost.compose.composables.NodeCanvas
import org.polyfrost.compose.composables.NodeColumn
import org.polyfrost.compose.composables.NodeMcText
import org.polyfrost.compose.composables.NodeRow
import org.polyfrost.compose.composables.PolyModifier
import org.polyfrost.compose.composables.align
import org.polyfrost.compose.composables.padding
import org.polyfrost.compose.composables.size
import org.polyfrost.compose.layout.PolyAlign
import org.polyfrost.compose.minecraft.mc.NodeMcItemIcon
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.compose.render.PolyColor
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.TextHud
import org.polyfrost.oneconfig.api.hud.v1.TextRun
import org.polyfrost.oneconfig.api.notifications.v1.SvgMask
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloHudPosition
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.Cooldown
import java.util.Locale
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KMutableProperty0

//? if > 1.8.9 {
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.Style
import net.minecraft.util.Unit as McUnit
//?}

private const val UPDATE_NANOS = 50_000_000L
private const val OPAQUE = 0xFF000000.toInt()
private const val SLOT = 18f
private const val ICON = 16f
private const val BAR = 2f
private const val GAP = 4f
private const val SVG_PIXELS = 64
private const val HOTBAR_HALF_WIDTH = 91f
private const val ATTACK_INDICATOR_WIDTH = 24f
private const val EFFECT_ICONS_BOTTOM = 56f
private const val EDGE = 4f
private val TRACK = PolyColor(0x80000000.toInt())
private val SAMPLE_PEARL = ApolloIcon.Item("minecraft:ender_pearl", 368, 0)

/** The Apollo cooldown, timer and height limit displays as OneConfig HUDs the player can move, scale and hide. */
object ApolloHudElements {
    fun register() {
        val icon = "assets/polyplus/brand/oneclient.svg"
        HudManager.register(ApolloCooldownHud(), PolyPlusConstants.ID, icon)
        HudManager.register(ApolloTimersHud(), PolyPlusConstants.ID, icon)
        HudManager.register(ApolloHeightLimitHud(), PolyPlusConstants.ID, icon)
    }

    // shortcut: a failed or changed resource stays cached until restart; clear on resource reload if servers swap packs live
    private val resources = ConcurrentHashMap<String, Optional<PolyBitmap>>()

    /** A resource pack texture (PNG) or SVG an Apollo icon points at. */
    fun resource(location: String): PolyBitmap? = resources.getOrPut(location) { Optional.ofNullable(loadResource(location)) }.orElse(null)

    private fun loadResource(location: String): PolyBitmap? {
        val namespace = if (':' in location) location.substringBefore(':').lowercase(Locale.ROOT) else "minecraft"
        val path = location.substringAfter(':')
        val bytes = runCatching {
            val id = Identifier.fromNamespaceAndPath(namespace, path)
            //? if > 1.8.9 {
            Minecraft.getInstance().resourceManager.getResource(id).orElse(null)?.open()?.use { it.readAllBytes() }
            //?} else {
            /*Minecraft.getInstance().resourceManager.getResource(id).asStream().use { it.readAllBytes() }
            *///?}
        }.getOrNull() ?: return null
        return if (path.endsWith(".svg", ignoreCase = true)) SvgMask.rasterize(bytes.decodeToString(), SVG_PIXELS) else PolyBitmap.decode(bytes)
    }

    /** Server text as coloured runs, keeping the server's colours and bold/italic/underline. */
    //? if > 1.8.9 {
    fun runs(json: String): List<TextRun> {
        val out = ArrayList<TextRun>()
        val consumer = FormattedText.StyledContentConsumer<McUnit> { style, text ->
            if (text.isNotEmpty()) out += TextRun(text, style.color?.let { PolyColor(it.value or OPAQUE) }, style.isBold, style.isItalic, style.isUnderlined)
            Optional.empty()
        }
        //? if >= 26.4 {
        ApolloOverlayRenderer.parse(json).visitWithoutResult(consumer, Style.EMPTY)
        //?} else {
        /*ApolloOverlayRenderer.parse(json).visit(consumer, Style.EMPTY)
        *///?}
        return out
    }
    //?} else {
    /*fun runs(json: String): List<TextRun> = legacyRuns(ApolloOverlayRenderer.parse(json))
    *///?}

    private const val LEGACY_CODES = "0123456789abcdef"
    private val LEGACY_COLORS = intArrayOf(
        0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
        0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF,
    )

    /** Splits text with § formatting codes into runs. */
    fun legacyRuns(text: String): List<TextRun> {
        val out = ArrayList<TextRun>()
        var color: PolyColor? = null
        var bold = false
        var italic = false
        var underline = false
        val parts = text.split('§')
        parts.forEachIndexed { i, part ->
            var body = part
            if (i > 0 && part.isNotEmpty()) {
                val code = part[0].lowercaseChar()
                body = part.substring(1)
                val index = LEGACY_CODES.indexOf(code)
                when {
                    index >= 0 -> {
                        color = PolyColor(LEGACY_COLORS[index] or OPAQUE)
                        bold = false
                        italic = false
                        underline = false
                    }
                    code == 'l' -> bold = true
                    code == 'o' -> italic = true
                    code == 'n' -> underline = true
                    code == 'r' -> {
                        color = null
                        bold = false
                        italic = false
                        underline = false
                    }
                }
            }
            if (body.isNotEmpty()) out += TextRun(body, color, bold, italic, underline)
        }
        return out
    }
}

/**
 * Each HUD's show/hide switch reads and writes its PolyPlus option, so the two never disagree. The HUD file's own
 * stored value, applied while it loads (before setup), is ignored: the option wins.
 */
private fun hideOption(option: KMutableProperty0<Boolean>, hidden: Boolean) {
    if (option.get() != hidden) return
    option.set(!hidden)
    PolyPlusConfig.save()
}

/** Moves a HUD to where the server asked, unless the player has placed it themselves. */
private class ServerPlacement {
    private var placed: ApolloHudPosition? = null
    var playerMoved = false

    fun apply(hud: Hud, position: ApolloHudPosition?) {
        if (position == null || position == placed || playerMoved || !hud.isReal) return
        if (placed == null && !hud.isAtDefaultPosition) return
        placed = position
        // negative coordinates count from the right and bottom edges
        val x = if (position.x < 0) HudManager.guiScreenWidth + position.x - hud.scaledWidth else position.x
        val y = if (position.y < 0) HudManager.guiScreenHeight + position.y - hud.scaledHeight else position.y
        hud.withSystemPosition { hud.setAbsolutePosition(x, y) }
    }
}

private data class CooldownRow(val name: String, val icon: ApolloIcon?, val left: Float, val seconds: String, val style: Cooldown.Style?)

class ApolloCooldownHud : Hud(id = "apollo_cooldowns.json", title = "Server Cooldowns", category = Category.COMBAT) {
    override val description: String
        get() = "Cooldowns a server sends through Lunar Client support, such as ender pearl or shield cooldowns."

    override val searchTags: List<String>
        get() = listOf("apollo", "lunar", "cooldown", "pearl")

    // read from the Hud constructor, before this class's fields are set
    private var ready = false

    override var hidden: Boolean
        get() = !PolyPlusConfig.apolloCooldowns
        set(value) {
            if (ready) hideOption(PolyPlusConfig::apolloCooldowns, value)
        }

    private var rows = mutableStateOf<List<CooldownRow>>(emptyList())

    override fun setup() {
        super.setup()
        ready = isReal
        update()
    }

    override val drawsUnderChat: Boolean get() = true

    override fun updateFrequency(): Long = UPDATE_NANOS

    override fun update(): Boolean {
        val now = ApolloHud.clock()
        val live = ApolloHud.cooldowns().sortedBy { it.name }.map { cooldown ->
            val left = (cooldown.durationMs - (now - cooldown.startMs)).coerceAtLeast(0)
            val fraction = if (cooldown.durationMs <= 0) 0f else left.toFloat() / cooldown.durationMs
            val seconds = if (left >= 10_000) "${left / 1000}" else "%.1f".format(Locale.ROOT, left / 1000.0)
            CooldownRow(cooldown.name, cooldown.icon, fraction, seconds, cooldown.style)
        }
        val next = if (live.isEmpty() && (!isReal || HudManager.isEditing)) listOf(CooldownRow("sample", SAMPLE_PEARL, 0.6f, "9.0", null)) else live
        if (next == rows.value) return false
        rows.value = next
        return true
    }

    override fun shouldShow(): Boolean = PolyPlusConfig.apolloCooldowns && rows.value.isNotEmpty()

    override fun showByDefault(): Boolean = true

    override fun multipleInstancesAllowed(): Boolean = false

    override fun deletable(): Boolean = false

    /** Just right of the hotbar, past the off-hand slot and attack indicator, clear of the health, armour and food rows. */
    override fun defaultPosition(): Pair<Float, Float> =
        (HudManager.guiScreenWidth / 2f + HOTBAR_HALF_WIDTH + ATTACK_INDICATOR_WIDTH) to (HudManager.guiScreenHeight - 40f)

    override fun minimumSize(): Pair<Float, Float> = (padLeft + padRight + 2f) to (padTop + padBottom + 2f)

    override fun clone(): Hud = (super.clone() as ApolloCooldownHud).also { it.rows = mutableStateOf(emptyList()) }

    @Composable
    override fun Content() {
        val list = rows.value
        if (list.isEmpty()) return
        val scale = textScale.coerceAtLeast(0.01f)
        NodeBox(modifier = hudBackground().padding(padLeft, padTop, padRight, padBottom)) {
            NodeRow(GAP * scale) {
                for (row in list) key(row.name) { Entry(row, scale) }
            }
        }
    }

    @Composable
    private fun Entry(row: CooldownRow, scale: Float) {
        val centered = PolyModifier.align(PolyAlign.Center)
        NodeColumn(2f * scale) {
            NodeBox(modifier = centered.size(SLOT * scale, SLOT * scale)) {
                ApolloIconNode(row.icon, row.name, ICON * scale, centered)
            }
            NodeCanvas(centered.size(SLOT * scale, BAR * scale)) { x, y, w, h ->
                val edge = row.style?.circleEdge
                rect(x, y, w, h, if (edge != null) PolyColor(edge or OPAQUE) else TRACK)
                rect(x, y, w * row.left, h, PolyColor(ApolloHud.barColor(row.style, row.left)))
            }
            NodeMcText(
                row.seconds,
                color = row.style?.text?.let { PolyColor(it or OPAQUE) } ?: PolyColor(textColor, textChroma, textChromaSpeed),
                shadow = showShadow,
                scale = scale,
                modifier = centered,
                literal = true,
            )
        }
    }
}

/** An Apollo icon: an item, or a resource pack texture or SVG, with the name's first letter when neither loads. */
@Composable
private fun ApolloIconNode(icon: ApolloIcon?, name: String, size: Float, modifier: PolyModifier) {
    if (icon is ApolloIcon.Item) {
        val stack = ApolloHudRenderer.item(icon)
        if (stack != null) {
            NodeMcItemIcon(stack, size, modifier, decorations = false)
            return
        }
    }
    if (icon is ApolloIcon.Resource) {
        val bitmap = ApolloHudElements.resource(icon.location)
        if (bitmap != null) {
            NodeCanvas(modifier.size(size, size)) { x, y, w, h ->
                // advanced icons cut a region out of a sheet; UVs above 1 are in the sheet's pixels
                val ranged = icon.maxU > icon.minU && icon.maxV > icon.minV
                val uScale = if (ranged && icon.maxU > 1f) bitmap.width.toFloat() else 1f
                val vScale = if (ranged && icon.maxV > 1f) bitmap.height.toFloat() else 1f
                if (ranged) image(bitmap, x, y, w, h, icon.minU / uScale, icon.minV / vScale, icon.maxU / uScale, icon.maxV / vScale, PolyColor.WHITE)
                else image(bitmap, x, y, w, h)
            }
            return
        }
    }
    NodeMcText(name.substringAfter(':').take(1).uppercase(), modifier = modifier, literal = true)
}

class ApolloTimersHud : TextHud("apollo_timers.json", "Server Timers", Category.INFO, "") {
    override val description: String
        get() = "Stopwatches and timers a server sends through Lunar Client support."

    override val searchTags: List<String>
        get() = listOf("apollo", "lunar", "stopwatch", "timer")

    // read from the Hud constructor, before this class's fields are set
    private var ready = false
    private val placement = ServerPlacement()
    private var hasContent = false

    override var hidden: Boolean
        get() = !PolyPlusConfig.apolloTimers
        set(value) {
            if (ready) hideOption(PolyPlusConfig::apolloTimers, value)
        }

    override fun setup() {
        super.setup()
        ready = isReal
    }

    override val drawsUnderChat: Boolean get() = true

    override fun updateFrequency(): Long = UPDATE_NANOS

    override fun getText(): String? = null

    override fun getTextRuns(): List<TextRun> {
        val now = ApolloHud.clock()
        val shown = ApolloHud.clocks().filter { !it.hideWhenStopped || it.running }.sortedBy { it.id }
        placement.apply(this, shown.firstNotNullOfOrNull { it.position })
        hasContent = shown.isNotEmpty() || !isReal || HudManager.isEditing
        if (shown.isEmpty()) return if (hasContent) listOf(TextRun("Timer: 1:30")) else emptyList()
        return shown.mapIndexed { i, clock ->
            val value = ApolloHud.format(clock.shown(now), clock.format)
            val label = if (clock.name.isBlank()) value else "${clock.name}: $value"
            TextRun(if (i > 0) "\n$label" else label, clock.textArgb?.let { PolyColor(it or OPAQUE) })
        }
    }

    override fun onUserMoved() {
        placement.playerMoved = true
    }

    override fun shouldShow(): Boolean = PolyPlusConfig.apolloTimers && hasContent

    override fun showByDefault(): Boolean = true

    override fun multipleInstancesAllowed(): Boolean = false

    override fun deletable(): Boolean = false

    /** Top right, under the status effect icons. */
    override fun defaultPosition(): Pair<Float, Float> = (HudManager.guiScreenWidth - 64f - EDGE) to EFFECT_ICONS_BOTTOM
}

class ApolloHeightLimitHud : TextHud("apollo_height_limit.json", "Height Limit", Category.INFO, "") {
    override val description: String
        get() = "How many blocks you can still build up when a server sets a height limit through Lunar Client support."

    override val searchTags: List<String>
        get() = listOf("apollo", "lunar", "height", "build limit")

    // read from the Hud constructor, before this class's fields are set
    private var ready = false
    private var hasContent = false

    override var hidden: Boolean
        get() = !PolyPlusConfig.apolloHeightLimit
        set(value) {
            if (ready) hideOption(PolyPlusConfig::apolloHeightLimit, value)
        }

    override fun setup() {
        super.setup()
        ready = isReal
    }

    override val drawsUnderChat: Boolean get() = true

    override fun updateFrequency(): Long = UPDATE_NANOS

    override fun getText(): String? = null

    override fun getTextRuns(): List<TextRun> {
        val limit = Minecraft.getInstance().player?.let { ApolloHeightLimits.shown(it.y) }
        hasContent = limit != null || !isReal || HudManager.isEditing
        if (limit == null) {
            return if (hasContent) listOf(TextRun("Height limit"), TextRun(": " + ApolloHeightLimits.status(5), PolyColor(ApolloHeightLimits.argb(5)))) else emptyList()
        }
        val (override, blocks) = limit
        val name = override.displayNameJson.ifBlank { null }?.let(ApolloHudElements::runs) ?: listOf(TextRun("Height limit"))
        return name + TextRun(": " + ApolloHeightLimits.status(blocks), PolyColor(ApolloHeightLimits.argb(blocks)))
    }

    override fun shouldShow(): Boolean = PolyPlusConfig.apolloHeightLimit && hasContent

    override fun showByDefault(): Boolean = true

    override fun multipleInstancesAllowed(): Boolean = false

    override fun deletable(): Boolean = false

    /** Top left: vanilla draws nothing there outside the debug screen. */
    override fun defaultPosition(): Pair<Float, Float> = EDGE to EDGE
}
