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
import org.polyfrost.oneconfig.api.config.v1.annotations.RadioButton
import org.polyfrost.oneconfig.api.config.v1.annotations.Switch
import org.polyfrost.oneconfig.api.config.v1.annotations.Text
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.oneconfig.api.hud.v1.TextHud
import org.polyfrost.oneconfig.api.hud.v1.TextRun
import org.polyfrost.oneconfig.api.notifications.v1.SvgMask
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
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

// vanilla's hotbar, health or food row and armour row, with room for a second heart row
private const val ABOVE_STATUS_BARS = 62f
private const val EFFECT_ICONS_BOTTOM = 56f
private const val EDGE = 4f
private val TRACK = PolyColor(0x80000000.toInt())
private const val SAMPLE_MS = 9_000L
private const val DISPLAY_FULL = 0
private const val DISPLAY_NUMBER = 2
private val SAMPLE_PEARL = ApolloIcon.Item("minecraft:ender_pearl", 368, 0)

/** The Apollo cooldown, timer and height limit displays as OneConfig HUDs the player can move, scale and hide. */
object ApolloHudElements {
    fun register() {
        val icon = "assets/polyplus/brand/oneclient.svg"
        HudManager.register(ApolloCooldownHud(), PolyPlusConstants.ID, icon)
        HudManager.register(ApolloTimersHud(), PolyPlusConstants.ID, icon)
        HudManager.register(ApolloHeightLimitHud(), PolyPlusConstants.ID, icon)
        // the next server's pack may use the same ids for other textures
        ApolloFeatures.onReset {
            resources.clear()
            misses.clear()
        }
    }

    // shortcut: a loaded resource stays cached for the session; clear on resource reload if servers swap packs live
    private val resources = ConcurrentHashMap<String, PolyBitmap>()

    // a miss is retried later: the server's resource pack may still be loading when the first cooldown arrives
    private val misses = ConcurrentHashMap<String, Long>()
    private const val MISS_RETRY_NANOS = 5_000_000_000L
    private const val MAX_CACHED = 256

    /** A resource pack texture (PNG) or SVG an Apollo icon points at. */
    fun resource(location: String): PolyBitmap? {
        resources[location]?.let { return it }
        if (resources.size + misses.size >= MAX_CACHED) {
            resources.clear()
            misses.clear()
        }
        val now = System.nanoTime()
        misses[location]?.let { if (now - it < MISS_RETRY_NANOS) return null }
        val bitmap = loadResource(location)
        if (bitmap == null) misses[location] = now else resources[location] = bitmap
        return bitmap
    }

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
// the resource bitmap is looked up in update, so a late load changes the row and redraws the icon
private data class CooldownRow(val name: String, val icon: ApolloIcon?, val bitmap: PolyBitmap?, val left: Float?, val time: String, val style: Cooldown.Style?)

class ApolloCooldownHud : Hud(id = "apollo_cooldowns.json", title = "Server Cooldowns", category = Category.COMBAT) {
    override val description: String
        get() = "Cooldowns a server sends through Lunar Client support, such as ender pearl or shield cooldowns."

    override val searchTags: List<String>
        get() = listOf("apollo", "lunar", "cooldown", "pearl")

    @Switch(title = "Show Icon")
    var showIcon = true

    @Switch(title = "Show Timer Bar")
    var showBar = true

    @Switch(title = "Time in Ticks", description = "Show the time left in ticks instead of seconds. 20 ticks are one second.")
    var ticks = false

    @Text(
        title = "Hidden Cooldowns",
        description = "Items whose cooldown is not shown, comma separated. Use the item's name or ID, or the server's name for the cooldown.",
        placeholder = "ender pearl, golden apple",
    )
    var hiddenCooldowns = ""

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
        val live = ApolloHud.cooldowns().filterNot(::filteredOut).sortedBy { it.name }.map { cooldown ->
            val left = (cooldown.durationMs - (now - cooldown.startMs)).coerceAtLeast(0)
            val fraction = if (cooldown.durationMs <= 0) 0f else left.toFloat() / cooldown.durationMs
            val icon = cooldown.icon.takeIf { showIcon }
            val bitmap = (icon as? ApolloIcon.Resource)?.let { ApolloHudElements.resource(it.location) }
            CooldownRow(cooldown.name, icon, bitmap, fraction.takeIf { showBar }, ApolloHud.cooldownText(left, ticks), cooldown.style)
        }
        val next = if (live.isEmpty() && (!isReal || HudManager.isEditing)) {
            listOf(CooldownRow("sample", SAMPLE_PEARL.takeIf { showIcon }, null, 0.6f.takeIf { showBar }, ApolloHud.cooldownText(SAMPLE_MS, ticks), null))
        } else live
        if (next == rows.value) return false
        rows.value = next
        return true
    }

    private fun filteredOut(cooldown: ApolloHud.ShownCooldown): Boolean {
        if (hiddenCooldowns.isBlank()) return false
        val item = cooldown.icon as? ApolloIcon.Item
        val itemName = item?.let(ApolloHudRenderer::item)?.let {
            //? if > 1.8.9 {
            it.hoverName.string
            //?} else {
            /*it.hoverName
            *///?}
        }
        return ApolloHud.matchesFilter(hiddenCooldowns, cooldown.name, item?.name, itemName)
    }

    override fun shouldShow(): Boolean = PolyPlusConfig.apolloCooldowns && rows.value.isNotEmpty()

    override fun showByDefault(): Boolean = true

    override fun multipleInstancesAllowed(): Boolean = false

    override fun deletable(): Boolean = false

    /**
     * Centred above the hotbar, over the health, armour and food rows. In the middle third OneConfig anchors it by its
     * centre, so it stays on screen whatever width it has when the position is first set.
     */
    override fun defaultPosition(): Pair<Float, Float> =
        (HudManager.guiScreenWidth - scaledWidth) / 2f to (HudManager.guiScreenHeight - ABOVE_STATUS_BARS - scaledHeight)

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
            if (row.icon != null) {
                NodeBox(modifier = centered.size(SLOT * scale, SLOT * scale)) {
                    ApolloIconNode(row.icon, row.bitmap, ICON * scale, centered)
                }
            }
            if (row.left != null) {
                NodeCanvas(centered.size(SLOT * scale, BAR * scale)) { x, y, w, h ->
                    val edge = row.style?.circleEdge
                    rect(x, y, w, h, if (edge != null) PolyColor(edge or OPAQUE) else TRACK)
                    rect(x, y, w * row.left, h, PolyColor(ApolloHud.barColor(row.style, row.left)))
                }
            }
            NodeMcText(
                row.time,
                color = row.style?.text?.let { PolyColor(it or OPAQUE) } ?: PolyColor(textColor, textChroma, textChromaSpeed),
                shadow = showShadow,
                scale = scale,
                modifier = centered,
                literal = true,
            )
        }
    }
}

/** An Apollo icon: an item, or a resource pack texture or SVG. */
@Composable
private fun ApolloIconNode(icon: ApolloIcon?, bitmap: PolyBitmap?, size: Float, modifier: PolyModifier) {
    if (icon is ApolloIcon.Item) {
        val stack = ApolloHudRenderer.item(icon)
        if (stack != null) {
            NodeMcItemIcon(stack, size, modifier, decorations = false)
            return
        }
    }
    if (icon is ApolloIcon.Resource && bitmap != null) {
        NodeCanvas(modifier.size(size, size)) { x, y, w, h ->
            // advanced icons cut a region out of a sheet; UVs above 1 are in the sheet's pixels
            val ranged = icon.maxU > icon.minU && icon.maxV > icon.minV
            val uScale = if (ranged && icon.maxU > 1f) bitmap.width.toFloat() else 1f
            val vScale = if (ranged && icon.maxV > 1f) bitmap.height.toFloat() else 1f
            if (ranged) image(bitmap, x, y, w, h, icon.minU / uScale, icon.minV / vScale, icon.maxU / uScale, icon.maxV / vScale, PolyColor.WHITE)
            else image(bitmap, x, y, w, h)
        }
    }
}

class ApolloTimersHud : TextHud("apollo_timers.json", "Server Timers", Category.INFO, "") {
    override val description: String
        get() = "Stopwatches and timers a server sends through Lunar Client support."

    override val searchTags: List<String>
        get() = listOf("apollo", "lunar", "stopwatch", "timer")

    // read from the Hud constructor, before this class's fields are set
    private var ready = false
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
        val shown = ApolloHud.clocks().filter { it.position == null && (!it.hideWhenStopped || it.running) }.sortedBy { it.id }
        hasContent = shown.isNotEmpty() || !isReal || HudManager.isEditing
        if (shown.isEmpty()) return if (hasContent) listOf(TextRun("0:01:30")) else emptyList()
        return shown.mapIndexed { i, clock ->
            val label = ApolloHud.format(clock.shown(now), clock.format)
            TextRun(if (i > 0) "\n$label" else label, clock.textArgb?.let { PolyColor(it or OPAQUE) })
        }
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

    @RadioButton(title = "Display", options = ["Full Text", "No Label", "Number Only"])
    var display = 0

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
            return if (hasContent) labelled("", 5) else emptyList()
        }
        val (override, blocks) = limit
        return labelled(override.displayNameJson, blocks)
    }

    private fun labelled(nameJson: String, blocks: Int): List<TextRun> {
        val status = ApolloHeightLimits.status(blocks, numberOnly = display == DISPLAY_NUMBER)
        val color = PolyColor(ApolloHeightLimits.argb(blocks))
        if (display != DISPLAY_FULL) return listOf(TextRun(status, color))
        val name = nameJson.ifBlank { null }?.let(ApolloHudElements::runs) ?: listOf(TextRun("Height limit"))
        return name + TextRun(": $status", color)
    }

    override fun shouldShow(): Boolean = PolyPlusConfig.apolloHeightLimit && hasContent

    override fun showByDefault(): Boolean = true

    override fun multipleInstancesAllowed(): Boolean = false

    override fun deletable(): Boolean = false

    /** Top left: vanilla draws nothing there outside the debug screen. */
    override fun defaultPosition(): Pair<Float, Float> = EDGE to EDGE
}
