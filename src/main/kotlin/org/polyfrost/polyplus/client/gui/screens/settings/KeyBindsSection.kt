@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalFoundationApi::class)

package org.polyfrost.polyplus.client.gui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.KeyCap
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SegmentedChips
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcon
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.screens.world.ConfirmDialog
import org.polyfrost.polyplus.client.gui.screens.world.DialogSpec

private val ChipMinWidth = 104.dp
private val ChipHeight = 28.dp
private val RowMinHeight = 38.dp
private const val MAX_QUERY = 64
private const val MOUSE_PREFIX = "key.mouse."
private const val REVEAL_DELAY_MILLIS = 150L
internal const val KEYBIND_FOCUS = "keybind:"

internal class KeyBindsState {
    var query by mutableStateOf("")
    var filter by mutableStateOf(KeyBindFilter.All)
    var keyboard by mutableStateOf(false)
    var selectedKey by mutableStateOf<String?>(null)
    var showFree by mutableStateOf(false)

    val narrowed: Boolean get() = query.isNotBlank() || filter != KeyBindFilter.All || selectedKey != null
}

@Composable
private fun rememberKeyBindRows(refresh: Int): List<KeyBindRow> {
    val revision = KeyBindCapture.revision
    return remember(refresh, revision) { KeyBindsPlatform.rows() }
}

@Composable
internal fun KeyBindsSection(state: KeyBindsState, refresh: Int, options: @Composable () -> Unit) {
    var confirmReset by remember { mutableStateOf(false) }
    var reveal by remember { mutableIntStateOf(0) }
    val requester = remember { BringIntoViewRequester() }
    val focus = LocalSettingsFocus.current
    LaunchedEffect(focus) {
        snapshotFlow { focus.key }.collect { key ->
            if (key == null) return@collect
            // Any search result clears the bind filter, since a narrowed list hides the options above it.
            val name = focus.take(KEYBIND_FOCUS)
            state.query = name?.take(MAX_QUERY).orEmpty()
            state.filter = KeyBindFilter.All
            state.selectedKey = null
            if (name != null) reveal++
        }
    }
    LaunchedEffect(reveal) {
        if (reveal == 0) return@LaunchedEffect
        delay(REVEAL_DELAY_MILLIS)
        requester.bringIntoView()
    }
    val selectedKey = state.selectedKey
    val rows = rememberKeyBindRows(refresh)
    val changed = rows.any { !it.isDefault }
    DisposableEffect(Unit) { onDispose { KeyBindsPlatform.stop() } }
    val shown = rows.filter { row ->
        (selectedKey == null || (!row.unbound && row.uses(selectedKey))) && state.filter.accepts(row) && row.matches(state.query)
    }

    Column(Modifier.fillMaxWidth().bringIntoViewRequester(requester), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SearchField(
                state.query,
                { state.query = it.take(MAX_QUERY) },
                Modifier.weight(1f),
                placeholder = "Search by name, key or mod",
                size = ControlSize.Regular,
            )
            if (KeyBindsPlatform.keymap) {
                TextButton(
                    if (state.keyboard) "Hide keyboard" else "Show keyboard",
                    {
                        state.keyboard = !state.keyboard
                        if (!state.keyboard) state.selectedKey = null
                    },
                )
            }
            TextButton(KeyBindsPlatform.text("controls.resetAll"), { confirmReset = true }, enabled = changed)
        }
        SegmentedChips(KeyBindFilter.entries, state.filter, { state.filter = it }, label = { it.label(rows) })
        if (state.keyboard) {
            Keymap(rows, selectedKey, { state.selectedKey = it }, state.showFree, { state.showFree = it })
        }
        if (selectedKey != null) SelectedKey(selectedKey) { state.selectedKey = null }
        if (!state.narrowed) options()
        when {
            shown.isNotEmpty() -> groupKeyBinds(shown).forEach { group -> key(group.id) { GroupCard(group, state.narrowed) } }
            selectedKey != null && rows.none { !it.unbound && it.uses(selectedKey) } -> EmptyState(
                "Nothing uses ${keymapLabel(selectedKey)}",
                Modifier.fillMaxWidth().height(160.dp),
                text = "Click a key bind's button, then press this key to use it.",
            )
            else -> EmptyState("No key binds match", Modifier.fillMaxWidth().height(160.dp), text = "Try a different search or filter.")
        }
    }
    if (confirmReset) {
        ConfirmDialog(
            DialogSpec(
                title = "Reset all key binds?",
                message = "Every key bind goes back to its default key. This can't be undone.",
                confirmLabel = KeyBindsPlatform.text("controls.resetAll"),
                dismissLabel = "Cancel",
                danger = true,
                onResult = {},
            ),
        ) { confirmed ->
            confirmReset = false
            if (confirmed) KeyBindsPlatform.resetAll()
        }
    }
}

@Composable
private fun SelectedKey(keyId: String, clear: () -> Unit) {
    val theme = PolyTheme.current
    Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Showing key binds on", color = theme.textColorSecondary, style = theme.typography.small, maxLines = 1)
        KeyCap(keymapLabel(keyId).ifEmpty { "Space" })
        TextButton("Show all", clear, style = ControlStyle.Ghost)
    }
}

@Composable
private fun GroupCard(group: KeyBindGroup, narrowed: Boolean) {
    val theme = PolyTheme.current
    val open = narrowed || KeyBindFolds.isOpen(group.id)
    val clashes = group.rows.count { it.conflicts.isNotEmpty() }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Column(Modifier.fillMaxWidth().card(14.dp).padding(6.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = RowMinHeight)
                .background(theme.textColor.copy(alpha = if (hovered && !narrowed) 0.06f else 0f), theme.shapes.field)
                .control(
                    group.title + if (open) ", open" else ", closed",
                    { KeyBindFolds.toggle(group.id) },
                    enabled = !narrowed,
                    shape = theme.shapes.field,
                    indication = false,
                    interactionSource = source,
                )
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LobbyIcon("chevron-right", theme.textColorSecondary, 16.dp, Modifier.rotate(if (open) 90f else 0f))
            Text(
                group.title,
                Modifier.weight(1f),
                color = theme.textColor,
                style = theme.typography.bodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
            if (clashes > 0) Text("$clashes clashing", color = theme.error, style = theme.typography.caption, maxLines = 1)
            Text(group.rows.size.toString(), color = theme.textColorSecondary, style = theme.typography.caption, maxLines = 1)
        }
        if (open) group.rows.forEach { row -> key(row.id) { KeyBindLine(row, row.id == KeyBindCapture.target) } }
    }
}

@Composable
private fun KeyBindLine(row: KeyBindRow, capturing: Boolean) {
    val theme = PolyTheme.current
    val conflict = row.conflicts.isNotEmpty() && !capturing
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .hoverable(source)
            .background(theme.textColor.copy(alpha = if (hovered) 0.04f else 0f), theme.shapes.field)
            .heightIn(min = RowMinHeight)
            .padding(start = 36.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            if (capturing) "Press a key, or Escape to unbind" else row.name,
            Modifier.weight(1f),
            color = theme.textColor,
            style = theme.typography.body,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            softWrap = false,
        )
        if (conflict) {
            Text(
                "Same key as " + row.conflicts.joinToString(", "),
                Modifier.weight(1f).padding(end = 4.dp),
                color = theme.error,
                style = theme.typography.caption,
                textAlign = TextAlign.End,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        }
        val resetLabel = KeyBindsPlatform.text("controls.reset")
        Row(Modifier.alpha(if (row.isDefault) 0f else 1f)) {
            IconButton(
                "undo",
                "$resetLabel ${row.name}",
                { KeyBindsPlatform.reset(row.id) },
                enabled = !row.isDefault,
                size = ControlSize.Compact,
                restTint = theme.textColorSecondary,
                tooltip = resetLabel,
            )
        }
        Row(Modifier.alpha(if (!row.unbound && (hovered || capturing)) 1f else 0f)) {
            IconButton(
                "trash",
                "Unbind " + row.name,
                { KeyBindsPlatform.clear(row.id) },
                enabled = !row.unbound,
                size = ControlSize.Compact,
                restTint = theme.textColorSecondary,
                tooltip = "Unbind",
            )
        }
        val hint = when {
            capturing && row.chord -> "Press a key, mouse button or combination like Ctrl + K, then let go. Click this again to cancel. Escape unbinds."
            capturing -> "Press a key or mouse button. Click this again to cancel. Escape unbinds."
            conflict -> row.conflictText
            else -> null
        }
        TooltipBox(hint, placement = TooltipPlacement.AboveCenter, maxWidth = 320.dp) {
            KeyChip(row, capturing, conflict)
        }
    }
}

@Composable
private fun KeyChip(row: KeyBindRow, capturing: Boolean, conflict: Boolean) {
    val theme = PolyTheme.current
    val accent = PolyTheme.accent
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    val shape = theme.shapes.field
    val fill by animateColorAsState(
        when {
            capturing -> accent.copy(alpha = 0.2f)
            conflict -> theme.error.copy(alpha = 0.12f)
            else -> theme.componentBackground
        },
        tween(Motion.standard),
    )
    val border by animateColorAsState(
        when {
            capturing -> accent
            conflict -> theme.error
            hovered -> theme.textColor.copy(alpha = 0.25f)
            else -> theme.borderColor
        },
        tween(Motion.standard),
    )
    val content by animateColorAsState(
        when {
            capturing -> accent
            conflict -> theme.error
            row.unbound -> theme.textColorSecondary
            else -> theme.textColor
        },
        tween(Motion.standard),
    )
    if (capturing) {
        DisposableEffect(hovered) {
            KeyBindCapture.overChip = hovered
            onDispose { KeyBindCapture.overChip = false }
        }
    }
    val label = when {
        capturing -> KeyBindCapture.preview ?: "Press a key"
        row.unbound -> "Not bound"
        else -> row.key
    }
    Row(
        Modifier
            .widthIn(min = ChipMinWidth)
            .height(ChipHeight)
            .background(fill, shape)
            .border(1.dp, border, shape)
            .control(
                row.name,
                { if (capturing) KeyBindsPlatform.stop() else KeyBindsPlatform.start(row.id) },
                shape = shape,
                indication = false,
                interactionSource = source,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (row.keyId.startsWith(MOUSE_PREFIX) && !row.unbound && !capturing) {
            MouseGlyph(content)
        } else {
            Icon("keyboard", null, Modifier.size(16.dp), tint = content)
        }
        Text(label, color = content, style = theme.typography.smallMedium, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun MouseGlyph(color: Color) {
    Canvas(Modifier.size(16.dp)) {
        val stroke = 1.4.dp.toPx()
        val w = size.width * 0.56f
        val h = size.height * 0.84f
        val left = (size.width - w) / 2f
        val top = (size.height - h) / 2f
        drawRoundRect(color, Offset(left, top), Size(w, h), CornerRadius(w / 2f), style = Stroke(stroke))
        drawLine(color, Offset(size.width / 2f, top + h * 0.14f), Offset(size.width / 2f, top + h * 0.36f), stroke)
    }
}
