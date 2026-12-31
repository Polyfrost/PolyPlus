package org.polyfrost.polyplus.client.emoji

import net.minecraft.network.chat.Component
import net.minecraft.network.chat.FormattedText
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style
import net.minecraft.network.chat.contents.PlainTextContents
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.util.FormattedCharSequence
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusConfig
import java.util.regex.Pattern
//? if = 1.8.9 {
/*import net.minecraft.text.LiteralText
import net.minecraft.network.chat.Component as Text
import net.minecraft.network.chat.contents.TranslatableContents as TranslatableText
*///?}
import kotlinx.serialization.json.Json

object EmojiRegistry {
    private val LOGGER = LogManager.getLogger()
    private const val SHORTCODE = ":[a-z0-9_+\\-]+:"
    private const val PUA_START = 0xF0000
    private const val PUA_END = 0xFFFFD

    const val ATLAS_CELL = 40
    const val ATLAS_COLUMNS = 51
    const val ATLAS_ROWS = 38
    private val JSON = Json { ignoreUnknownKeys = true }

    private val shortcodes: Map<String, String> by lazy { loadMap("shortcodes.json") }

    private val allShortcodes: Map<String, String> by lazy { shortcodes + loadMap("shortcodes_extra.json") }

    private val unicode: Map<String, String> by lazy { loadMap("unicode.json") }

    private val aliasesSorted: List<String> by lazy { allShortcodes.keys.sorted() }

    private val EMOJI_SHORTCODE: Pattern by lazy { Pattern.compile(SHORTCODE) }

    private val unicodeOrder: Map<String, Int> by lazy {
        val map = HashMap<String, Int>(unicode.size * 2)
        unicode.keys.forEachIndexed { index, seq -> map[seq] = index }
        map
    }

    private val unicodeMaxLength: Int by lazy { unicode.keys.maxOfOrNull { it.length } ?: 0 }

    private val unicodeStarts: Set<Char> by lazy { unicode.keys.mapTo(HashSet()) { it[0] } }

    @Volatile private var inputCache: InputCache? = null

    @Volatile private var inputCachePrev: InputCache? = null

    private class InputCache(val text: String, val style: Style, val styled: MutableComponent?)

    private val unicodeToShortcode: Map<String, String> by lazy {
        val glyphToAlias = HashMap<String, String>()
        for ((alias, glyph) in shortcodes) {
            val existing = glyphToAlias[glyph]
            if (existing == null || alias.length < existing.length) glyphToAlias[glyph] = alias
        }
        val map = LinkedHashMap<String, String>()
        for (seq in unicode.keys.sortedByDescending { it.length }) {
            val alias = glyphToAlias[unicode[seq]] ?: continue
            map[seq] = ":$alias:"
        }
        map
    }

    private val UNICODE_SEQ: Pattern? by lazy {
        if (unicodeToShortcode.isEmpty()) return@lazy null
        val alts = StringBuilder()
        var first = true
        for (seq in unicodeToShortcode.keys) {
            if (!first) alts.append('|')
            alts.append(Pattern.quote(seq))
            first = false
        }
        Pattern.compile(alts.toString())
    }

    private fun loadMap(name: String): Map<String, String> {
        val stream = EmojiRegistry::class.java.getResourceAsStream("/assets/polyplus/emoji/$name")
        if (stream == null) {
            LOGGER.warn("Emoji map {} not found; chat emoji disabled", name)
            return emptyMap()
        }
        return runCatching {
            stream.bufferedReader().use { JSON.decodeFromString<Map<String, String>>(it.readText()) }
        }.onFailure { LOGGER.error("Failed to load emoji map {}", name, it) }.getOrDefault(emptyMap())
    }

    @JvmStatic
    fun resolve(alias: String): String? = allShortcodes[alias]

    @JvmStatic
    fun suggestionRow(alias: String): FormattedCharSequence {
        val comp = Component.empty()
        allShortcodes[alias]?.let { comp.append(EmojiFont.glyph(it, Style.EMPTY)).append(Component.literal(" ")) }
        comp.append(Component.literal(":$alias:"))
        return comp.visualOrderText
    }

    private fun glyphFor(token: String): String? =
        if (token.length >= 2 && token[0] == ':' && token[token.length - 1] == ':') {
            allShortcodes[token.substring(1, token.length - 1)]
        } else {
            unicode[token]
        }

    private fun isShortcodeChar(c: Char): Boolean =
        c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '+' || c == '-'

    private fun tokenEnd(text: String, start: Int): Int {
        val first = text[start]
        if (first == ':') {
            var end = start + 1
            while (end < text.length && isShortcodeChar(text[end])) end++
            if (end > start + 1 && end < text.length && text[end] == ':') return end + 1
        }
        if (first !in unicodeStarts) return -1
        var best = -1
        var bestOrder = Int.MAX_VALUE
        for (length in 1..minOf(unicodeMaxLength, text.length - start)) {
            val order = unicodeOrder[text.substring(start, start + length)] ?: continue
            if (order < bestOrder) {
                bestOrder = order
                best = start + length
            }
        }
        return best
    }

    private inline fun forEachEmoji(text: String, action: (start: Int, end: Int, glyph: String) -> Unit) {
        var start = 0
        while (start < text.length) {
            val end = tokenEnd(text, start)
            if (end < 0) {
                start++
                continue
            }
            glyphFor(text.substring(start, end))?.let { action(start, end, it) }
            start = end
        }
    }

    @JvmStatic
    fun completions(prefix: String, limit: Int): List<String> {
        if (prefix.isEmpty()) return emptyList()
        val p = prefix.lowercase()
        return aliasesSorted.asSequence().filter { it.startsWith(p) }.take(limit).toList()
    }

    @JvmStatic
    fun enabled(): Boolean = PolyPlusConfig.showChatEmoji

    @JvmStatic
    fun transformForViewer(text: FormattedText): FormattedText =
        if (text is Component && enabled()) transform(text) else text

    //? if = 1.8.9 {
    /*@JvmStatic
    fun transformLegacy(text: Text?): Text? = if (text == null || !enabled()) text else legacy(text)

    private fun legacy(text: Text): Text {
        val out: Text = when (text) {
            is Component -> return transform(text)
            is LiteralText -> LiteralText(expandLegacy(text.rawString))
            is TranslatableText -> TranslatableText(text.key, *text.args.map {
                when (it) {
                    is Text -> legacy(it)
                    is String -> expandLegacy(it)
                    else -> it
                }
            }.toTypedArray())
            else -> return text
        }
        out.setStyle(text.style.deepCopy())
        for (sibling in text.siblings) out.append(legacy(sibling))
        return out
    }

    private fun expandLegacy(text: String): String {
        val matcher = EMOJI_SHORTCODE.matcher(text)
        if (!matcher.find()) return text
        val sb = StringBuilder(text.length)
        var last = 0
        do {
            val glyph = glyphFor(matcher.group()) ?: continue
            sb.append(text, last, matcher.start()).append(EmojiFont.legacyChar(glyph))
            last = matcher.end()
        } while (matcher.find())
        return sb.append(text, last, text.length).toString()
    }

    @JvmStatic
    fun suggestionText(alias: String): String =
        (allShortcodes[alias]?.let { EmojiFont.legacyChar(it) + " " } ?: "") + ":$alias:"
    *///?}

    fun transform(component: Component): Component {
        val contents = component.contents
        val expandedSelf: MutableComponent? = when (contents) {
            is PlainTextContents -> expand(contents.text(), component.style, EMOJI_SHORTCODE)
            is TranslatableContents -> transformTranslatable(contents, component.style)
            else -> null
        }

        val siblings = component.siblings
        var siblingsChanged = false
        val newSiblings = ArrayList<Component>(siblings.size)
        for (sibling in siblings) {
            //? if > 1.8.9 {
            val transformed = transform(sibling)
            //?} else {
            /*val transformed = transform(sibling as Component)
            *///?}
            if (transformed !== sibling) siblingsChanged = true
            newSiblings.add(transformed)
        }

        if (expandedSelf == null && !siblingsChanged) return component

        val root: MutableComponent = expandedSelf ?: component.plainCopy().setStyle(component.style)
        for (sibling in newSiblings) root.append(sibling)
        return root
    }

    private fun transformTranslatable(
        contents: TranslatableContents,
        style: Style,
    ): MutableComponent? {
        //? if > 1.8.9 {
        val args: Array<out Any?> = contents.args
        var changed = false
        val newArgs = arrayOfNulls<Any>(args.size)
        for (i in args.indices) {
            val arg = args[i]
            when (arg) {
                is Component -> {
                    val t = transform(arg)
                    if (t !== arg) changed = true
                    newArgs[i] = t
                }

                is String -> {
                    val expanded = expand(arg, style, EMOJI_SHORTCODE)
                    if (expanded != null) { changed = true; newArgs[i] = expanded } else newArgs[i] = arg
                }

                else -> newArgs[i] = arg
            }
        }
        if (!changed) return null
        // every slot was filled from the original non-null arguments
        @Suppress("UNCHECKED_CAST")
        val rebuilt = TranslatableContents(contents.key, contents.fallback, newArgs as Array<Any>)
        return MutableComponent.create(rebuilt).setStyle(style)
        //?} else {
        /*return null
        *///?}
    }

    private fun expand(text: String, style: Style, pattern: Pattern): MutableComponent? {
        val matcher = pattern.matcher(text)
        var root: MutableComponent? = null
        var last = 0
        while (matcher.find()) {
            val glyph = glyphFor(matcher.group()) ?: continue
            if (root == null) root = Component.empty().setStyle(style)
            if (matcher.start() > last) {
                root.append(Component.literal(text.substring(last, matcher.start())).setStyle(style))
            }
            root.append(EmojiFont.glyph(glyph, style))
            last = matcher.end()
        }
        val built = root ?: return null
        if (last < text.length) built.append(Component.literal(text.substring(last)).setStyle(style))
        return built
    }

    @JvmStatic
    fun styleInput(text: String, base: Style): FormattedCharSequence? {
        inputCache?.takeIf { it.text == text && it.style == base }?.let { return it.styled?.visualOrderText }
        inputCachePrev?.takeIf { it.text == text && it.style == base }?.let { return it.styled?.visualOrderText }
        var root: MutableComponent? = null
        var last = 0
        forEachEmoji(text) { start, end, glyph ->
            val built = root ?: Component.empty().setStyle(base).also { root = it }
            if (start > last) built.append(Component.literal(text.substring(last, start)).setStyle(base))
            built.append(EmojiFont.glyph(glyph, base))
            last = end
        }
        val styled = root?.also {
            if (last < text.length) it.append(Component.literal(text.substring(last)).setStyle(base))
        }
        inputCachePrev = inputCache
        inputCache = InputCache(text, base, styled)
        return styled?.visualOrderText
    }

    data class EmojiEntry(val glyph: String, val alias: String, val aliases: List<String>)

    sealed interface Segment {
        data class Text(val text: String) : Segment
        data class Emoji(val glyph: String) : Segment
    }

    val catalog: List<EmojiEntry> by lazy {
        val byGlyph = LinkedHashMap<String, MutableList<String>>()
        for ((alias, glyph) in shortcodes) byGlyph.getOrPut(glyph) { ArrayList() }.add(alias)
        val extras = HashMap<String, MutableList<String>>()
        for ((alias, glyph) in allShortcodes) {
            if (alias !in shortcodes) extras.getOrPut(glyph) { ArrayList() }.add(alias)
        }
        byGlyph.entries
            .sortedBy { atlasIndex(it.key) }
            .map { (glyph, aliases) ->
                val all = aliases + extras[glyph].orEmpty()
                EmojiEntry(glyph, aliases.minByOrNull { it.length } ?: "", all.sorted())
            }
    }

    @JvmStatic
    @JvmOverloads
    fun search(query: String, limit: Int = Int.MAX_VALUE): List<EmojiEntry> {
        val q = query.trim().lowercase().removePrefix(":").removeSuffix(":")
        if (q.isEmpty()) return if (limit >= catalog.size) catalog else catalog.take(limit)
        val prefixed = ArrayList<EmojiEntry>()
        val contained = ArrayList<EmojiEntry>()
        for (entry in catalog) {
            when {
                entry.aliases.any { it.startsWith(q) } -> prefixed.add(entry)
                entry.aliases.any { it.contains(q) } -> contained.add(entry)
            }
        }
        prefixed.addAll(contained)
        return if (limit >= prefixed.size) prefixed else prefixed.subList(0, limit).toList()
    }

    @JvmStatic
    fun atlasIndex(glyph: String): Int {
        if (glyph.isEmpty()) return -1
        val cp = glyph.codePointAt(0)
        return if (cp < PUA_START || cp > PUA_END) -1 else cp - PUA_START
    }

    @JvmStatic
    fun segments(text: String): List<Segment> {
        if (text.isEmpty()) return listOf(Segment.Text(text))
        val out = ArrayList<Segment>()
        var last = 0
        forEachEmoji(text) { start, end, glyph ->
            if (start > last) out.add(Segment.Text(text.substring(last, start)))
            out.add(Segment.Emoji(glyph))
            last = end
        }
        if (out.isEmpty()) return listOf(Segment.Text(text))
        if (last < text.length) out.add(Segment.Text(text.substring(last)))
        return out
    }

    /** [always] converts even when Chat Emoji is off, for surfaces that can never draw raw emoji. */
    @JvmStatic @JvmOverloads
    fun toShortcodes(text: String, always: Boolean = false, limit: Int = Int.MAX_VALUE): String {
        if (!(always || enabled()) || text.isEmpty()) return text
        val pattern = UNICODE_SEQ ?: return text
        val matcher = pattern.matcher(text)
        if (!matcher.find()) return text
        val sb = StringBuilder(text.length)
        var last = 0
        var length = text.length
        do {
            val code = unicodeToShortcode[matcher.group()] ?: continue
            val grown = length + code.length - (matcher.end() - matcher.start())
            if (grown > limit) continue
            sb.append(text, last, matcher.start()).append(code)
            last = matcher.end()
            length = grown
        } while (matcher.find())
        sb.append(text, last, text.length)
        return sb.toString()
    }

    private val TEXT_DATA_COMMANDS = setOf(
        "execute", "scoreboard", "tellraw", "title", "bossbar", "team", "data", "give", "item",
        "summon", "setblock", "fill", "clone", "loot", "place", "function", "return", "dialog",
        "waypoint", "trigger", "blockdata", "entitydata", "replaceitem", "testfor", "testforblock",
    )

    @JvmStatic
    fun commandToShortcodes(command: String, limit: Int): String {
        val root = command.removePrefix("/").substringBefore(' ').substringAfter(':').lowercase()
        return if (root in TEXT_DATA_COMMANDS) command else toShortcodes(command, limit = limit)
    }
}
