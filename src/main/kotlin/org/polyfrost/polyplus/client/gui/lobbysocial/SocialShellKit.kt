@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.design.ui.theme.ThemeStyle
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import org.polyfrost.polyplus.client.gui.SocialGroupAvatar
import org.polyfrost.polyplus.client.gui.ThemedIcon
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import java.util.UUID
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.painter.BitmapPainter
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHeads

internal const val SHELL_ICONS = "assets/polyplus/social/"

internal val ShellOnline = Color(0xFF23A55A)
internal val ShellAway = Color(0xFFF0B232)
internal val ShellBusy = Color(0xFFF23F43)
internal val ShellOffline = Color(0xFF80848E)
internal val ShellDiscord = Color(0xFF8C95F5)

private const val HEAD_ROUND = 0.22f

internal class ShellPalette(
    val side: Color,
    val main: Color,
    val aside: Color,
    val account: Color,
    val raise: Color,
    val hover: Color,
    val selected: Color,
    val line: Color,
    val sub: Color,
    val faint: Color,
    val text: Color,
    val popup: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val link: Color,
)

@Composable
internal fun shellPalette(): ShellPalette {
    val theme = PolyTheme.current
    val light = theme.isLight
    val glass = theme.style == ThemeStyle.Glass
    return ShellPalette(
        side = if (light) Color(0xF0E8ECF5) else if (glass) Color(0x990E1317) else Color(0xF00E1317),
        main = if (light) Color(0xF0F6F8FC) else if (glass) Color(0x80151B20) else Color(0xF0151B20),
        aside = if (light) Color(0xF0EEF1F8) else if (glass) Color(0x9911161A) else Color(0xF011161A),
        account = if (light) Color(0xFFDDE2EE) else if (glass) Color(0x990A0E11) else Color(0xFF0A0E11),
        raise = if (light) Color(0x0A000000) else Color(0x0DFFFFFF),
        hover = if (light) Color(0x08000000) else Color(0x0AFFFFFF),
        selected = if (light) Color(0x12000000) else Color(0x14FFFFFF),
        line = if (light) Color(0x14000000) else Color(0x12FFFFFF),
        sub = if (light) Color(0xFF4A5068) else Color(0xFFA3AAC4),
        faint = if (light) Color(0xFF6B7189) else Color(0xFF7C839C),
        text = theme.textColor,
        popup = theme.popupBackground,
        accent = PolyTheme.accent,
        onAccent = theme.accentTextColor,
        danger = theme.error,
        link = PolyTheme.accent,
    )
}

@Composable
internal fun shellText(size: TextUnit, line: TextUnit = TextUnit.Unspecified, weight: FontWeight = FontWeight.Normal): TextStyle =
    PolyTheme.current.typography.body.copy(fontSize = size, lineHeight = line, fontWeight = weight)

@Composable
internal fun ShellLine(
    text: String,
    size: TextUnit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    weight: FontWeight = FontWeight.Normal,
    line: TextUnit = TextUnit.Unspecified,
    maxLines: Int = 1,
    align: TextAlign? = null,
) {
    Text(
        text,
        modifier,
        color = color,
        style = shellText(size, line, weight),
        maxLines = maxLines,
        overflow = TextOverflow.Ellipsis,
        softWrap = maxLines > 1,
        textAlign = align,
    )
}

@Composable
internal fun ShellIcon(name: String, tint: Color, size: Dp, modifier: Modifier = Modifier) {
    ThemedIcon(if ('/' in name) name else "$SHELL_ICONS$name.svg", tint, size, modifier)
}

internal fun headRound(size: Dp): Dp = size * HEAD_ROUND

@Composable
internal fun headShapeOf(size: Dp): Shape = PolyTheme.shape(headRound(size))

internal fun presenceColor(person: SocialPerson): Color? = when {
    !person.presenceKnown -> null
    !person.online -> ShellOffline
    person.presence == PlayerStatus.Busy -> ShellBusy
    person.presence == PlayerStatus.Away -> ShellAway
    else -> ShellOnline
}

@Composable
internal fun ShellHead(seed: UUID, size: Dp, modifier: Modifier = Modifier, status: Color? = null, ring: Color = Color.Transparent, ghost: Boolean = false) {
    val small = size <= 32.dp
    val dot = if (small) 9.dp else 12.dp
    val edge = if (small) 2.5.dp else 3.dp
    val shift = if (small) 2.dp else 3.dp
    Box(modifier.size(size)) {
        val face = if (ghost) remember(seed) { PlayerHeads.face(seed) } else null
        if (face != null) {
            Image(
                BitmapPainter(face, filterQuality = FilterQuality.None),
                null,
                Modifier.size(size).clip(headShapeOf(size)),
                alpha = GHOST_ALPHA,
                colorFilter = GhostFilter,
            )
        } else {
            PlayerHead(seed, size, if (ghost) Modifier.alpha(GHOST_ALPHA) else Modifier, shape = headShapeOf(size))
        }
        if (status != null) {
            val circle = PolyTheme.current.circleShape
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = shift, y = shift)
                    .size(dot + edge * 2)
                    .clip(circle)
                    .background(ring)
                    .padding(edge)
                    .clip(circle)
                    .background(status),
            )
        }
    }
}

private const val GHOST_ALPHA = 0.45f

private val GhostFilter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

@Composable
internal fun PersonFace(person: SocialPerson, size: Dp, ring: Color, modifier: Modifier = Modifier, showStatus: Boolean = true, ghost: Boolean = false) {
    ShellHead(person.seed, size, modifier, if (showStatus) presenceColor(person) else null, ring, ghost)
}

@Composable
internal fun GroupFace(ids: List<String>, size: Dp, ring: Color, modifier: Modifier = Modifier) {
    val first = ids.getOrNull(0)
    val second = ids.getOrNull(1)
    if (first == null || second == null) {
        SocialGroupAvatar(ids, size, modifier, ringColor = Color.Transparent)
        return
    }
    val inner = size * GROUP_HEAD
    val shape = PolyTheme.shape(size * GROUP_ROUND)
    Box(modifier.size(size)) {
        PlayerHead(seedOf(first), inner, Modifier.align(Alignment.TopStart), shape = shape)
        Box(Modifier.align(Alignment.BottomEnd).size(inner + 4.dp).offset(2.dp, 2.dp).clip(PolyTheme.shape(size * GROUP_ROUND + 2.dp)).background(ring).padding(2.dp)) {
            PlayerHead(seedOf(second), inner, Modifier, shape = shape)
        }
    }
}

private const val GROUP_HEAD = 0.6875f
private const val GROUP_ROUND = 0.156f

@Composable
internal fun Hub(icon: String, on: Boolean, size: Dp = 32.dp, iconSize: Dp = 16.dp) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(size * HEAD_ROUND)
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(if (on) palette.accent else palette.raise)
            .border(1.dp, if (on) Color.Transparent else palette.line, shape),
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon, if (on) palette.onAccent else palette.text, iconSize)
    }
}

@Composable
internal fun CountBadge(count: Int, modifier: Modifier = Modifier, muted: Boolean = false) {
    if (count <= 0) return
    val palette = shellPalette()
    Box(
        modifier
            .defaultMinSize(minWidth = 18.dp)
            .height(18.dp)
            .clip(PolyTheme.shape(9.dp))
            .background(if (muted) palette.text.copy(alpha = MUTED_BADGE_ALPHA) else ShellBusy)
            .padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        ShellLine(count.toString(), 11.sp, color = if (muted) palette.sub else Color.White, weight = FontWeight.SemiBold)
    }
}

private const val MUTED_BADGE_ALPHA = 0.16f

@Composable
internal fun SectionLabel(text: String, modifier: Modifier = Modifier, count: Int? = null, trailing: (@Composable () -> Unit)? = null) {
    val palette = shellPalette()
    val ink = palette.text.copy(alpha = palette.text.alpha * LABEL_ALPHA)
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            text.uppercase(),
            color = ink,
            style = shellText(11.sp, weight = FontWeight.SemiBold).copy(letterSpacing = 1.6.sp),
            maxLines = 1,
            softWrap = false,
        )
        Box(Modifier.weight(1f))
        if (count != null) {
            Text(
                count.toString(),
                Modifier.padding(start = 4.dp).alpha(COUNT_ALPHA),
                color = ink,
                style = shellText(11.sp, weight = FontWeight.SemiBold).copy(letterSpacing = 1.6.sp),
                maxLines = 1,
                softWrap = false,
            )
        }
        trailing?.invoke()
    }
}

private const val LABEL_ALPHA = 0.8f
private const val COUNT_ALPHA = 0.7f

internal enum class ShellButtonKind { Primary, Outline, Danger }

@Composable
internal fun ShellButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: ShellButtonKind = ShellButtonKind.Outline,
    icon: String? = null,
    small: Boolean = false,
    enabled: Boolean = true,
    red: Boolean = false,
    trailingIcon: String? = null,
    center: Boolean = false,
) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(8.dp)
    val fill = when (kind) {
        ShellButtonKind.Primary -> palette.accent
        ShellButtonKind.Danger -> ShellBusy
        ShellButtonKind.Outline -> palette.raise
    }
    val ink = when {
        kind != ShellButtonKind.Outline -> Color.White
        red -> Color(0xFFFF8A8C)
        else -> palette.text
    }
    Row(
        modifier
            .height(if (small) 28.dp else 34.dp)
            .alpha(if (enabled) 1f else DISABLED_ALPHA)
            .clip(shape)
            .background(fill)
            .then(if (kind == ShellButtonKind.Outline) Modifier.border(1.dp, palette.line, shape) else Modifier)
            .control(text, onClick, enabled = enabled, shape = shape)
            .padding(horizontal = if (small) 10.dp else if (kind == ShellButtonKind.Outline) 12.dp else 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, if (center) Alignment.CenterHorizontally else Alignment.Start),
    ) {
        icon?.let { ShellIcon(it, ink, if (small) 14.dp else 16.dp) }
        ShellLine(text, if (small) 13.sp else 14.sp, color = ink, weight = FontWeight.Medium)
        trailingIcon?.let { ShellIcon(it, ink, 14.dp) }
    }
}

internal const val DISABLED_ALPHA = 0.45f

@Composable
internal fun SquareButton(icon: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 32.dp, iconSize: Dp = 16.dp, on: Boolean = false) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(7.dp)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(if (on) palette.selected else palette.raise)
            .border(1.dp, palette.line, shape)
            .control(label, onClick, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon, palette.text, iconSize)
    }
}

@Composable
internal fun ToolButton(icon: String, label: String, onClick: () -> Unit, modifier: Modifier = Modifier, on: Boolean = false, size: Dp = 32.dp, iconSize: Dp = 20.dp, tint: Color? = null) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(6.dp)
    Box(
        modifier
            .size(size)
            .clip(shape)
            .background(if (on) palette.selected else Color.Transparent)
            .control(label, onClick, shape = shape, selected = on.takeIf { it }),
        contentAlignment = Alignment.Center,
    ) {
        ShellIcon(icon, tint ?: if (on) palette.text else palette.sub, iconSize)
    }
}

@Composable
internal fun TopBar(modifier: Modifier = Modifier, height: Dp = 64.dp, content: @Composable RowScope.() -> Unit) {
    val palette = shellPalette()
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(height - 1.dp).padding(start = 16.dp, end = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.line))
    }
}

@Composable
internal fun TopTitle(title: String, subtitle: String?, modifier: Modifier = Modifier, subtitleColor: Color? = null) {
    val palette = shellPalette()
    Column(modifier) {
        ShellLine(title, 17.sp, color = palette.text, weight = FontWeight.SemiBold, line = 22.sp)
        subtitle?.let { ShellLine(it, 13.sp, color = subtitleColor ?: palette.sub, line = 17.sp) }
    }
}

@Composable
internal fun HLine(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(shellPalette().line))
}

@Composable
internal fun GroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(12.dp)
    Column(modifier.fillMaxWidth().clip(shape).background(palette.raise).border(1.dp, palette.line, shape), content = content)
}

@Composable
internal fun OptionRow(title: String, detail: String?, first: Boolean, onClick: (() -> Unit)? = null, control: @Composable RowScope.() -> Unit) {
    val palette = shellPalette()
    if (!first) HLine()
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .then(if (onClick != null) Modifier.control(title, onClick, shape = PolyTheme.shape(0.dp)) else Modifier)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            ShellLine(title, 14.sp, color = palette.text, weight = FontWeight.Medium, line = 19.sp, maxLines = 2)
            detail?.let { ShellLine(it, 12.sp, Modifier.padding(top = 2.dp), color = palette.sub, line = 16.sp, maxLines = 2) }
        }
        control()
    }
}

@Composable
internal fun SelectBox(label: String, open: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier
            .height(32.dp)
            .widthIn(min = 150.dp)
            .clip(shape)
            .background(palette.account)
            .border(1.dp, if (open) palette.accent else palette.line, shape)
            .control(label, onClick, shape = shape)
            .padding(start = 12.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        ShellLine(label, 13.sp, Modifier.weight(1f, fill = false).padding(end = 8.dp), color = palette.text)
        ShellIcon(if (open) "up" else "down", palette.text, 14.dp)
    }
}

@Composable
internal fun <T> ShellSegments(options: List<Pair<T, String>>, selected: T, onSelect: (T) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val palette = shellPalette()
    val outer = PolyTheme.shape(8.dp)
    Row(
        modifier.height(30.dp).alpha(if (enabled) 1f else DISABLED_ALPHA).clip(outer).background(palette.raise).border(1.dp, palette.line, outer).padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { (value, label) ->
            val on = selected == value
            val shape = PolyTheme.shape(6.dp)
            Box(
                Modifier
                    .fillMaxHeight()
                    .clip(shape)
                    .background(if (on) palette.accent else Color.Transparent)
                    .control(label, { onSelect(value) }, A11yRole.Option, enabled = enabled, selected = on, shape = shape)
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                ShellLine(label, 12.sp, color = if (on) Color.White else palette.sub, weight = FontWeight.Medium)
            }
        }
    }
}

@Composable
internal fun KeyValue(key: String, modifier: Modifier = Modifier, value: @Composable RowScope.() -> Unit) {
    val palette = shellPalette()
    Column(modifier.fillMaxWidth()) {
        HLine()
        Row(
            Modifier.fillMaxWidth().padding(vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ShellLine(key, 13.sp, color = palette.sub)
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), content = value)
        }
    }
}

@Composable
internal fun KeyText(key: String, value: String) {
    KeyValue(key) { ShellLine(value, 13.sp, color = shellPalette().text, weight = FontWeight.Medium) }
}

@Composable
internal fun HeadStack(ids: List<String>, ring: Color, size: Dp = 20.dp) {
    Row(horizontalArrangement = Arrangement.spacedBy(-4.dp)) {
        ids.forEach { id ->
            Box(Modifier.size(size + 4.dp).clip(PolyTheme.shape(6.dp)).background(ring).padding(2.dp)) {
                PlayerHead(seedOf(id), size, Modifier, shape = PolyTheme.shape(4.dp))
            }
        }
    }
}

@Composable
internal fun EmptyBlock(icon: String, title: String?, text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    val palette = shellPalette()
    Column(
        modifier.padding(horizontal = 32.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        val shape = PolyTheme.shape(14.dp)
        Box(
            Modifier.padding(bottom = 4.dp).size(48.dp).clip(shape).background(palette.raise).border(1.dp, palette.line, shape),
            contentAlignment = Alignment.Center,
        ) { ShellIcon(icon, palette.sub, 20.dp) }
        title?.let { ShellLine(it, 16.sp, color = palette.text, weight = FontWeight.SemiBold, align = TextAlign.Center) }
        ShellLine(text, 13.sp, Modifier.widthIn(max = 360.dp), color = palette.sub, line = 19.sp, maxLines = 4, align = TextAlign.Center)
        action?.let { Box(Modifier.padding(top = 6.dp)) { it() } }
    }
}

internal enum class NoteTone { Warn, Danger, Good, Plain }

@Composable
internal fun NoteBanner(icon: String, text: String, tone: NoteTone, modifier: Modifier = Modifier, trailing: (@Composable () -> Unit)? = null) {
    val palette = shellPalette()
    val base = when (tone) {
        NoteTone.Warn -> ShellAway
        NoteTone.Danger -> ShellBusy
        NoteTone.Good -> ShellOnline
        NoteTone.Plain -> palette.sub
    }
    val ink = when (tone) {
        NoteTone.Danger -> palette.danger
        NoteTone.Plain -> palette.sub
        else -> lerp(base, palette.text, NOTE_INK_MIX)
    }
    val shape = PolyTheme.shape(10.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .then(if (tone == NoteTone.Plain) Modifier else Modifier.background(base.copy(alpha = NOTE_FILL)))
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon(icon, ink, 16.dp)
        ShellLine(text, 13.sp, Modifier.weight(1f), color = ink, line = 17.sp, maxLines = 3)
        trailing?.invoke()
    }
}

@Composable
internal fun InlineNote(icon: String, text: String, good: Boolean = false, modifier: Modifier = Modifier, onClose: (() -> Unit)? = null) {
    val palette = shellPalette()
    val base = if (good) ShellOnline else ShellBusy
    val ink = if (good) lerp(base, palette.text, NOTE_INK_MIX) else palette.danger
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(base.copy(alpha = if (good) NOTE_FILL else ERROR_FILL))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = if (good) Alignment.CenterVertically else Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        ShellIcon(icon, ink, 14.dp, if (good) Modifier else Modifier.padding(top = 2.dp))
        ShellLine(text, 13.sp, Modifier.weight(1f), color = ink, line = 18.sp, maxLines = 4)
        if (onClose != null) {
            ShellIcon("close", ink, 14.dp, Modifier.padding(top = 2.dp).control("Dismiss", onClose))
        }
    }
}

private const val ERROR_FILL = 0.13f
private const val NOTE_INK_MIX = 0.3f
private const val NOTE_FILL = 0.14f

@Composable
internal fun SmallNote(icon: String, text: String, modifier: Modifier = Modifier) {
    val palette = shellPalette()
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellIcon(icon, palette.sub, 14.dp, Modifier.padding(top = 1.dp))
        ShellLine(text, 12.sp, color = palette.sub, line = 17.sp, maxLines = 4)
    }
}

@Composable
internal fun Modifier.hoverFill(source: MutableInteractionSource, selected: Boolean, shape: Shape): Modifier {
    val palette = shellPalette()
    val hovered by source.collectIsHoveredAsState()
    val fill = when {
        selected -> palette.selected
        hovered -> palette.hover
        else -> Color.Transparent
    }
    return clip(shape).background(fill).hoverable(source)
}

@Composable
internal fun rememberHoverSource(): MutableInteractionSource = remember { MutableInteractionSource() }

@Composable
internal fun Modifier.shellRow(label: String, selected: Boolean, shape: Shape, source: MutableInteractionSource, onClick: () -> Unit): Modifier =
    hoverFill(source, selected, shape).control(label, onClick, A11yRole.Option, selected = selected, shape = shape, indication = false, interactionSource = source)

@Composable
internal fun StatusLine(color: Color?, text: String) {
    val palette = shellPalette()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        color?.let { Box(Modifier.size(8.dp).clip(PolyTheme.current.circleShape).background(it)) }
        ShellLine(text, 13.sp, color = palette.sub, line = 18.sp)
    }
}

internal fun Color.over(base: Color): Color = compositeOver(base)
