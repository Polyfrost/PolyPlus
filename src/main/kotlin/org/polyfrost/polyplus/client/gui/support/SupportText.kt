@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalLayoutApi::class)

package org.polyfrost.polyplus.client.gui.support

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.LinkText
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.SocialTextSecondary
import org.polyfrost.polyplus.client.gui.SocialWarnText
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal data class SupportCategory(val id: String, val label: String, val icon: String)

internal fun supportIcon(name: String): String = "$SOCIAL_ASSETS$name.svg"

@Composable
internal fun supportStyle(size: Int, weight: FontWeight = FontWeight.Normal, line: Int = 0, spacing: Float = 0f): TextStyle =
    PolyTheme.current.typography.body.copy(
        fontSize = size.sp,
        fontWeight = weight,
        lineHeight = if (line > 0) line.sp else TextUnit.Unspecified,
        letterSpacing = if (spacing != 0f) spacing.sp else TextUnit.Unspecified,
    )

internal val SupportFaint: Color
    @Composable get() = SocialTextSecondary.copy(alpha = SocialTextSecondary.alpha * 0.78f)

internal val SupportLight: Boolean
    @Composable get() = PolyTheme.current.textColor.luminanceIsDark()

internal val SupportSunken: Color
    @Composable get() = Color.Black.copy(alpha = if (PolyTheme.current.textColor.luminanceIsDark()) 0.07f else 0.28f)

internal val SupportInfo: Color
    @Composable get() = if (PolyTheme.current.textColor.luminanceIsDark()) Color(0xFF005375) else Color(0xFF00AAEC)

internal val SupportDnd = Color(0xFFF23F43)

internal val SupportAway = Color(0xFFF0B232)

internal val SupportDeep: Color
    @Composable get() = if (PolyTheme.current.textColor.luminanceIsDark()) Color(0xFFDDE2EE) else Color(0xFF0A0E11)

internal fun supportMix(base: Color, tone: Color, amount: Float): Color {
    val baseWeight = base.alpha * (1f - amount)
    val toneWeight = tone.alpha * amount
    val alpha = baseWeight + toneWeight
    if (alpha <= 0f) return Color.Transparent
    return Color(
        (base.red * baseWeight + tone.red * toneWeight) / alpha,
        (base.green * baseWeight + tone.green * toneWeight) / alpha,
        (base.blue * baseWeight + tone.blue * toneWeight) / alpha,
        alpha,
    )
}

internal val SupportHover: Color
    @Composable get() = PolyTheme.current.textColor.copy(alpha = 0.04f)

internal val SupportSelected: Color
    @Composable get() = PolyTheme.current.textColor.copy(alpha = 0.08f)

private fun Color.luminanceIsDark(): Boolean = (0.299f * red + 0.587f * green + 0.114f * blue) < 0.5f

internal val SUPPORT_CATEGORIES = listOf(
    SupportCategory("crash", "Crash", supportIcon("alert-triangle")),
    SupportCategory("bug", "Bug", supportIcon("bug")),
    SupportCategory("performance", "Performance", supportIcon("zap")),
    SupportCategory("how_to", "How do I…", supportIcon("help-circle")),
    SupportCategory("cosmetics_store", "Cosmetics and store", supportIcon("shopping-bag")),
    SupportCategory("account", "Account", supportIcon("user-01")),
    SupportCategory("feature_request", "Feature idea", supportIcon("lightbulb")),
    SupportCategory("partnership", "Partnership", supportIcon("users-01")),
    SupportCategory("appeal", "Appeal", supportIcon("flag")),
    SupportCategory("other", "Something else", "dots-grid"),
)

internal val LOG_CATEGORIES = setOf("crash", "bug", "performance")

internal fun categoryLabel(id: String?): String = SUPPORT_CATEGORIES.firstOrNull { it.id == id }?.label ?: "Something else"

internal fun categoryIcon(id: String?): String = SUPPORT_CATEGORIES.firstOrNull { it.id == id }?.icon ?: "dots-grid"

internal fun statusLabel(status: String, resolution: String?): String = when (status) {
    "open" -> "Waiting for support"
    "pending" -> "Waiting for you"
    "on_hold" -> "On hold"
    "resolved" -> if (resolution == "bug_filed") "Bug filed" else "Solved"
    "closed" -> "Closed"
    else -> status.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

internal fun resolutionNote(status: String, resolution: String?, resolutionLabel: String?): String? {
    if (status != "resolved" || resolution == "bug_filed") return null
    val note = resolutionLabel ?: when (resolution) {
        "no_reply" -> "No reply"
        "known_issue" -> "Known issue"
        "duplicate" -> "Merged"
        else -> null
    }
    return note?.replaceFirstChar { it.uppercase() }
}

@Composable
internal fun supportAccentText(): Color = lerp(PolyTheme.accent, SocialTextPrimary, 0.3f)

@Composable
internal fun statusColor(status: String, resolution: String? = null): Color = when {
    status == "resolved" && resolution == "bug_filed" -> supportAccentText()
    status == "pending" -> SocialWarnText
    status == "resolved" -> SocialSuccessText
    status == "on_hold" -> SupportInfo
    status == "closed" -> SupportFaint
    else -> SocialTextSecondary
}

private val DAY_FORMAT = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH)
private val DATE_FORMAT = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm", Locale.ENGLISH)

private fun zoned(value: String?) = value?.let { runCatching { Instant.parse(it) }.getOrNull() }?.atZone(ZoneId.systemDefault())

internal fun shortTime(value: String?): String {
    val zoned = zoned(value) ?: return ""
    val today = LocalDate.now()
    return when (zoned.toLocalDate()) {
        today -> zoned.format(TIME_FORMAT)
        today.minusDays(1) -> "Yesterday ${zoned.format(TIME_FORMAT)}"
        else -> if (zoned.year == today.year) "${zoned.format(DAY_FORMAT)}, ${zoned.format(TIME_FORMAT)}" else zoned.format(DATE_FORMAT)
    }
}

internal fun clockTime(value: String?): String = zoned(value)?.format(TIME_FORMAT).orEmpty()

internal fun dayLabel(value: String?): String {
    val zoned = zoned(value) ?: return ""
    val today = LocalDate.now()
    return when (zoned.toLocalDate()) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> if (zoned.year == today.year) zoned.format(DAY_FORMAT) else zoned.format(DATE_FORMAT)
    }
}

internal fun dayKey(value: String?): LocalDate? = zoned(value)?.toLocalDate()

internal fun openedText(value: String?): String {
    val zoned = zoned(value) ?: return ""
    val today = LocalDate.now()
    return when (zoned.toLocalDate()) {
        today -> "Today, ${zoned.format(TIME_FORMAT)}"
        today.minusDays(1) -> "Yesterday, ${zoned.format(TIME_FORMAT)}"
        else -> if (zoned.year == today.year) zoned.format(DAY_FORMAT) else zoned.format(DATE_FORMAT)
    }
}

internal fun dateText(value: String?): String {
    val zoned = zoned(value) ?: return ""
    return if (zoned.year == LocalDate.now().year) zoned.format(DAY_FORMAT) else zoned.format(DATE_FORMAT)
}

internal fun laterText(value: String?): String {
    val zoned = zoned(value) ?: return "later"
    val today = LocalDate.now()
    return when (zoned.toLocalDate()) {
        today -> "at ${zoned.format(TIME_FORMAT)}"
        today.plusDays(1) -> "at ${zoned.format(TIME_FORMAT)} tomorrow"
        else -> "on ${zoned.format(DAY_FORMAT)} at ${zoned.format(TIME_FORMAT)}"
    }
}

internal fun shortDay(value: String?): String? = zoned(value)?.format(DAY_FORMAT)

internal fun whenText(value: String?): String {
    val zoned = zoned(value) ?: return "later"
    return if (zoned.toLocalDate() == LocalDate.now()) "at ${zoned.format(TIME_FORMAT)}" else "on ${zoned.format(DAY_FORMAT)} at ${zoned.format(TIME_FORMAT)}"
}

internal fun fileSize(bytes: Long): String = when {
    bytes >= 500L * 1024L -> "%.1f MB".format(Locale.ENGLISH, bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> "${bytes / 1024} KB"
    else -> "$bytes B"
}

internal fun joinNumbers(numbers: List<Long>): String {
    val tags = numbers.map { "#$it" }
    return when (tags.size) {
        0 -> ""
        1 -> tags[0]
        else -> tags.dropLast(1).joinToString(", ") + " and " + tags.last()
    }
}

private val URL = Regex("""https?://[^\s<>()]+[^\s<>().,!?:;'"]""")
private val HEADING = Regex("""\*\*[^*]+\*\*""")
private val PARAGRAPH_GAP = 6.dp
private val INLINE = Regex("""\*\*(.+?)\*\*|`([^`]+)`""")

@Composable
internal fun SupportRichText(content: String, color: Color, style: TextStyle = PolyTheme.current.typography.body, modifier: Modifier = Modifier, suffix: String? = null) {
    val theme = PolyTheme.current
    val lines = remember(content) { content.replace("\r\n", "\n").trimEnd('\n').split('\n') }
    Column(modifier) {
        for ((index, raw) in lines.withIndex()) {
            if (raw.isBlank()) continue
            val previous = lines.getOrNull(index - 1)
            val gap = previous != null && (previous.isBlank() || HEADING.matches(previous.trim()))
            val rowModifier = Modifier.fillMaxWidth().padding(top = if (gap) PARAGRAPH_GAP else 0.dp)
            val tail = suffix?.takeIf { index == lines.lastIndex }
            val small = raw.startsWith("-# ")
            val line = if (small) raw.removePrefix("-# ") else raw
            val lineStyle = if (small) theme.typography.small else style
            val lineColor = if (small) SocialTextSecondary else color
            val links = URL.findAll(line).toList()
            val code = SupportDeep
            if (links.isEmpty()) {
                Text(inline(line, code, tail, SupportFaint), rowModifier, color = lineColor, style = lineStyle)
                continue
            }
            val after = line.substring(links.last().range.last + 1).trim()
            FlowRow(rowModifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                var at = 0
                for (link in links) {
                    val gap = line.substring(at, link.range.first)
                    val before = if (at == 0) gap.trimEnd() else gap.trim()
                    if (before.isNotEmpty()) Text(inline(before, code), color = lineColor, style = lineStyle)
                    Text(
                        link.value.trimEnd('/'),
                        Modifier.align(Alignment.CenterVertically).control(link.value, { ClientPlatform.openUri(link.value) }, A11yRole.Link, shape = PolyTheme.shape(4.dp), indication = false),
                        color = lerp(SocialTextPrimary, PolyTheme.accent, 0.6f),
                        style = supportStyle(13, FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                    )
                    at = link.range.last + 1
                }
                if (after.isNotEmpty()) Text(inline(after, code), color = lineColor, style = lineStyle)
                if (tail != null) Text(tail, color = SupportFaint, style = supportStyle(11, line = lineStyle.lineHeight.value.toInt()))
            }
        }
    }
}

private fun inline(text: String, code: Color, suffix: String? = null, suffixColor: Color = Color.Unspecified): AnnotatedString = buildAnnotatedString {
    var at = 0
    for (match in INLINE.findAll(text)) {
        append(text.substring(at, match.range.first))
        val bold = match.groups[1]?.value
        if (bold != null) {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(bold) }
        } else {
            withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, background = code)) { append(" ${match.groups[2]?.value.orEmpty()} ") }
        }
        at = match.range.last + 1
    }
    append(text.substring(at))
    if (suffix != null) withStyle(SpanStyle(color = suffixColor, fontSize = 11.sp)) { append(" $suffix") }
}
