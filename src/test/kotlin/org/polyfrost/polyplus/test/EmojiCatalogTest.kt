package org.polyfrost.polyplus.test

import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.emoji.EmojiRegistry
import java.util.regex.Pattern
import javax.imageio.ImageIO
import kotlin.random.Random

class EmojiCatalogTest {

    @Test
    fun `catalog holds one entry per distinct glyph`() {
        val catalog = EmojiRegistry.catalog
        assertTrue(catalog.size > 500) { "expected the packed catalog, got ${catalog.size} entries" }
        assertEquals(catalog.size, catalog.map { it.glyph }.toSet().size)
        assertTrue(catalog.all { it.alias in it.aliases })
    }

    @Test
    fun `catalog is ordered by atlas index and stays inside the atlas`() {
        val indices = EmojiRegistry.catalog.map { EmojiRegistry.atlasIndex(it.glyph) }
        assertTrue(indices.all { it >= 0 }) { "every catalog glyph must live in the atlas" }
        assertEquals(indices.sorted(), indices)
        val cells = EmojiRegistry.ATLAS_COLUMNS * EmojiRegistry.ATLAS_ROWS
        assertTrue(indices.last() < cells) { "atlas holds $cells cells, saw index ${indices.last()}" }
    }

    @Test
    fun `atlas texture matches the declared geometry`() {
        val image = javaClass.getResourceAsStream("/assets/polyplus/textures/emoji/emoji_0.png")!!.use { ImageIO.read(it) }
        assertEquals(EmojiRegistry.ATLAS_COLUMNS * EmojiRegistry.ATLAS_CELL, image.width)
        assertEquals(EmojiRegistry.ATLAS_ROWS * EmojiRegistry.ATLAS_CELL, image.height)
    }

    @Test
    fun `catalog covers the full emoji set`() {
        assertTrue(EmojiRegistry.catalog.size > 1800) { "expected every base emoji, got ${EmojiRegistry.catalog.size}" }
        val rose = EmojiRegistry.resolve("wilted_flower")
        assertNotNull(rose)
        assertEquals(rose, EmojiRegistry.segments("\uD83E\uDD40").single().let { (it as EmojiRegistry.Segment.Emoji).glyph })
        assertEquals(":wilted_flower:", EmojiRegistry.toShortcodes("\uD83E\uDD40", always = true))
    }

    @Test
    fun `text-default symbols stay text unless they carry U+FE0F`() {
        for (text in listOf("\u00A9", "\u00AE", "\u2122", "\u2714", "\u2660", "#\u20E3", "1\u20E3")) {
            assertEquals(text, EmojiRegistry.toShortcodes(text, always = true))
            assertTrue(EmojiRegistry.segments(text).none { it is EmojiRegistry.Segment.Emoji }) { "matched $text" }
        }
        assertEquals(":heart:", EmojiRegistry.toShortcodes("\u2764\uFE0F", always = true))
        assertEquals(":hash:", EmojiRegistry.toShortcodes("#\uFE0F\u20E3", always = true))
    }

    @Test
    fun `bare hearts and arrows still match`() {
        assertEquals(":heart:", EmojiRegistry.toShortcodes("\u2764", always = true))
        assertEquals(":arrow_right:", EmojiRegistry.toShortcodes("\u27A1", always = true))
    }

    @Test
    fun `flags need the flag_ prefix`() {
        for (alias in listOf("ca", "no", "de", "us", "jp", "uk")) assertNull(EmojiRegistry.resolve(alias)) { alias }
        assertNotNull(EmojiRegistry.resolve("flag_ca"))
        assertNotNull(EmojiRegistry.resolve("flag-de"))
        assertEquals(":flag-de:", EmojiRegistry.toShortcodes("\uD83C\uDDE9\uD83C\uDDEA", always = true))
    }

    @Test
    fun `colon-separated letters stay text`() {
        val kept = setOf("+1", "-1", "on", "ox", "v", "wc", "fu", "om")
        for (alias in listOf("a", "b", "ab", "o", "x", "m", "id", "ok", "up", "tv", "vs")) assertNull(EmojiRegistry.resolve(alias)) { alias }
        assertTrue(EmojiRegistry.catalog.flatMap { it.aliases }.none { it.length <= 2 && it !in kept })
        assertTrue(EmojiRegistry.segments("a:b:c x:ok:up id:tv:0").none { it is EmojiRegistry.Segment.Emoji })
        assertNotNull(EmojiRegistry.resolve("a_button_blood_type"))
        assertNotNull(EmojiRegistry.resolve("cross_mark"))
    }

    @Test
    fun `emoji past the chat limit stay raw`() {
        val squares = "\u2B1B".repeat(13)
        assertEquals(":black_large_square:".repeat(12) + "\u2B1B", EmojiRegistry.toShortcodes(squares, always = true, limit = 256))
        assertTrue(EmojiRegistry.toShortcodes(squares, always = true).length > 256)
        assertEquals(":skull:", EmojiRegistry.toShortcodes("\uD83D\uDC80", always = true, limit = 100))
    }

    @Test
    fun `atlasIndex rejects text that is not one of our glyphs`() {
        assertEquals(-1, EmojiRegistry.atlasIndex(""))
        assertEquals(-1, EmojiRegistry.atlasIndex("a"))
        assertEquals(-1, EmojiRegistry.atlasIndex("😀"))
    }

    @Test
    fun `search prefers prefix matches and honours the limit`() {
        val results = EmojiRegistry.search("smil")
        assertTrue(results.isNotEmpty())
        assertTrue(results.first().aliases.any { it.startsWith("smil") })
        assertTrue(results.any { it.glyph == EmojiRegistry.resolve("smile") })
        assertEquals(3, EmojiRegistry.search("s", 3).size)
    }

    @Test
    fun `search accepts a colon-wrapped query and an empty one`() {
        assertEquals(EmojiRegistry.search("smile"), EmojiRegistry.search(":smile:"))
        assertEquals(EmojiRegistry.catalog, EmojiRegistry.search(" "))
    }

    @Test
    fun `segments split shortcodes and unicode out of the surrounding text`() {
        val smile = EmojiRegistry.resolve("smile")
        assertNotNull(smile)
        val segments = EmojiRegistry.segments("hi :smile: there 😀")
        assertEquals(
            listOf("hi ", "<emoji>", " there ", "<emoji>"),
            segments.map {
                when (it) {
                    is EmojiRegistry.Segment.Text -> it.text
                    is EmojiRegistry.Segment.Emoji -> "<emoji>"
                }
            },
        )
        assertEquals(smile, (segments[1] as EmojiRegistry.Segment.Emoji).glyph)
    }

    @Test
    fun `segments leave plain text alone`() {
        val segments = EmojiRegistry.segments("no emoji here")
        assertEquals(1, segments.size)
        assertEquals("no emoji here", (segments.single() as EmojiRegistry.Segment.Text).text)
    }

    @Test
    fun `catalog follows the unicode category order`() {
        val first = EmojiRegistry.catalog.take(3).map { it.alias }
        assertEquals(listOf("grinning", "smiley", "smile"), first)
        val skull = EmojiRegistry.catalog.indexOfFirst { it.glyph == EmojiRegistry.resolve("skull") }
        val apple = EmojiRegistry.catalog.indexOfFirst { it.glyph == EmojiRegistry.resolve("apple") }
        val aries = EmojiRegistry.catalog.indexOfFirst { it.glyph == EmojiRegistry.resolve("aries") }
        assertTrue(skull in 0 until apple && apple < aries)
    }

    @Test
    fun `discord style short names resolve next to the long names`() {
        val rofl = EmojiRegistry.resolve("rofl")
        assertNotNull(rofl)
        assertEquals(rofl, EmojiRegistry.resolve("rolling_on_the_floor_laughing"))
        assertEquals(EmojiRegistry.resolve("slightly_smiling_face"), EmojiRegistry.resolve("slight_smile"))
        assertEquals(EmojiRegistry.resolve("thinking_face"), EmojiRegistry.resolve("thinking"))
        assertNotNull(EmojiRegistry.resolve("face_with_open_eyes_and_hand_over_mouth"))
        assertEquals(EmojiRegistry.resolve("man-facepalming"), EmojiRegistry.resolve("man_facepalming"))
        val entry = EmojiRegistry.search("rofl").first()
        assertEquals(rofl, entry.glyph)
        assertEquals("rolling_on_the_floor_laughing", entry.alias)
    }

    @Test
    fun `segments match the reference alternation regex`() {
        val unicode = Json.decodeFromString<Map<String, String>>(
            EmojiRegistry::class.java.getResourceAsStream("/assets/polyplus/emoji/unicode.json")!!.bufferedReader().use { it.readText() },
        )
        val alts = StringBuilder(":[a-z0-9_+\\-]+:")
        for (seq in unicode.keys) alts.append('|').append(Pattern.quote(seq))
        val pattern = Pattern.compile(alts.toString())

        fun reference(text: String): List<String> {
            if (text.isEmpty()) return listOf("T")
            val matcher = pattern.matcher(text)
            val out = ArrayList<String>()
            var last = 0
            while (matcher.find()) {
                val token = matcher.group()
                val glyph = if (token.length >= 2 && token[0] == ':' && token[token.length - 1] == ':') {
                    EmojiRegistry.resolve(token.substring(1, token.length - 1))
                } else {
                    unicode[token]
                } ?: continue
                if (matcher.start() > last) out.add("T" + text.substring(last, matcher.start()))
                out.add("E$glyph")
                last = matcher.end()
            }
            if (out.isEmpty()) return listOf("T$text")
            if (last < text.length) out.add("T" + text.substring(last))
            return out
        }

        fun actual(text: String): List<String> = EmojiRegistry.segments(text).map {
            when (it) {
                is EmojiRegistry.Segment.Text -> "T" + it.text
                is EmojiRegistry.Segment.Emoji -> "E" + it.glyph
            }
        }

        val keys = unicode.keys.toList()
        val keyChars = keys.flatMap { it.toList() }.distinct()
        val pieces = listOf(":", "::", ":smile:", ":Smile:", ":not_an_emoji:", ":+1:", ":-1:", "a", " ", "_", "\uFE0F", "\u200D", "\uD83D", "\uDE00")
        val random = Random(1203)
        val fixed = listOf("", ":", "::", ":smile", "smile:", ":smile::smile:", ":smile:smile:", "😀😀", "\uD83D", "\uDE00\uD83D") + keys
        for (text in fixed) assertEquals(reference(text), actual(text)) { "mismatch for ${text.codePoints().toArray().joinToString { Integer.toHexString(it) }}" }
        repeat(20_000) {
            val sb = StringBuilder()
            repeat(random.nextInt(1, 12)) {
                when (random.nextInt(4)) {
                    0 -> sb.append(keys[random.nextInt(keys.size)])
                    1 -> sb.append(keyChars[random.nextInt(keyChars.size)])
                    2 -> sb.append(pieces[random.nextInt(pieces.size)])
                    else -> sb.append(keys[random.nextInt(keys.size)].let { it.substring(0, random.nextInt(it.length + 1)) })
                }
            }
            val text = sb.toString()
            assertEquals(reference(text), actual(text)) { "mismatch for ${text.codePoints().toArray().joinToString { Integer.toHexString(it) }}" }
        }
    }
}
