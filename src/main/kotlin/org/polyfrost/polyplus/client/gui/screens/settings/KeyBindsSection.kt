@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalLayoutApi::class)

package org.polyfrost.polyplus.client.gui.screens.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.KeyCap
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.SegmentedChips
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.cardSurface
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.screens.world.ConfirmDialog
import org.polyfrost.polyplus.client.gui.screens.world.DialogSpec

private val ChipMinWidth = 104.dp
private val ChipHeight = 30.dp
private val RowMinHeight = 56.dp
private val ToolbarGap = 12.dp
private val CardGap = 8.dp
private const val MAX_QUERY = 64
private const val MOUSE_PREFIX = "key.mouse."
internal const val KEYBIND_FOCUS = "keybind:"

internal enum class KeyBindSearch(val label: String, val placeholder: String) {
    Name("Name", "Search by name"),
    Key("Key", "Search by key"),
    Category("Category", "Search by category"),
    Any("Everything", "Search names, keys and categories"),
}

internal enum class KeyBindView { All, Conflicts, Unbound }

internal enum class KeyBindSort(val label: String) {
    Default("Default order"),
    NameAZ("Name A to Z"),
    NameZA("Name Z to A"),
    KeyAZ("Key A to Z"),
    KeyZA("Key Z to A"),
}

internal class KeyBindsState {
    var selectedKey by mutableStateOf<String?>(null)
    var showFree by mutableStateOf(false)
    var query by mutableStateOf("")
    var mode by mutableStateOf(KeyBindSearch.Name)
    var view by mutableStateOf(KeyBindView.All)
    var sort by mutableStateOf(KeyBindSort.Default)
    var category by mutableStateOf<String?>(null)
    var confirmReset by mutableStateOf(false)

    fun find(name: String) {
        query = name.take(MAX_QUERY)
        mode = KeyBindSearch.Name
        view = KeyBindView.All
        category = null
        selectedKey = null
    }
}

private val Prefixes = listOf(
    "name:" to KeyBindSearch.Name,
    "key:" to KeyBindSearch.Key,
    "category:" to KeyBindSearch.Category,
    "cat:" to KeyBindSearch.Category,
)

private fun matches(row: KeyBindRow, query: String, mode: KeyBindSearch): Boolean {
    var needle = query.trim().lowercase()
    var active = mode
    Prefixes.firstOrNull { needle.startsWith(it.first) }?.let { (prefix, forced) ->
        needle = needle.removePrefix(prefix).trim()
        active = forced
    }
    if (needle.isEmpty()) return true
    fun byKey(): Boolean {
        val key = row.key.lowercase()
        return if (needle.length == 1) key == needle else needle in key
    }
    fun byCategory(): Boolean = needle in row.category.lowercase() || needle in row.owner.lowercase()
    return when (active) {
        KeyBindSearch.Name -> needle in row.name.lowercase()
        KeyBindSearch.Key -> byKey()
        KeyBindSearch.Category -> byCategory()
        KeyBindSearch.Any -> needle in row.name.lowercase() || byKey() || byCategory()
    }
}

private fun sorted(rows: List<KeyBindRow>, sort: KeyBindSort): List<KeyBindRow> = when (sort) {
    KeyBindSort.Default -> rows
    KeyBindSort.NameAZ -> rows.sortedBy { it.name.lowercase() }
    KeyBindSort.NameZA -> rows.sortedByDescending { it.name.lowercase() }
    KeyBindSort.KeyAZ -> rows.sortedWith(compareBy<KeyBindRow>({ it.unbound }, { it.key.lowercase() }, { it.name.lowercase() }))
    KeyBindSort.KeyZA -> rows.sortedWith(compareBy<KeyBindRow>({ it.unbound }).thenByDescending { it.key.lowercase() }.thenByDescending { it.name.lowercase() })
}

@Composable
internal fun rememberKeyBindRows(refresh: Int): List<KeyBindRow> {
    val revision = KeyBindCapture.revision
    val state = remember(refresh, revision) { KeyBindsPlatform.bindState() }
    return remember(state, revision) { KeyBindsPlatform.rows() }
}

@Composable
internal fun KeyBindsKeymap(state: KeyBindsState, rows: List<KeyBindRow>) {
    if (!KeyBindsPlatform.keymap) return
    Keymap(rows, state.selectedKey, { state.selectedKey = it }, state.showFree, { state.showFree = it })
}

private fun shown(state: KeyBindsState, rows: List<KeyBindRow>): List<KeyBindRow> {
    val selectedKey = state.selectedKey
    val filtered = rows.filter { row ->
        (selectedKey == null || (!row.unbound && row.uses(selectedKey))) &&
            (state.category == null || row.category == state.category) &&
            when (state.view) {
                KeyBindView.All -> true
                KeyBindView.Conflicts -> row.conflicts.isNotEmpty()
                KeyBindView.Unbound -> row.unbound
            } &&
            matches(row, state.query, state.mode)
    }
    return sorted(filtered, state.sort)
}

@Composable
internal fun KeyBindsSession(state: KeyBindsState, reveal: suspend () -> Unit) {
    val focus = LocalSettingsFocus.current
    val currentReveal by rememberUpdatedState(reveal)
    LaunchedEffect(focus, state) {
        snapshotFlow { focus.key }.collect {
            val name = focus.take(KEYBIND_FOCUS) ?: return@collect
            state.find(name)
            currentReveal()
        }
    }
    DisposableEffect(Unit) { onDispose { KeyBindsPlatform.stop() } }
    if (state.confirmReset) {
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
            state.confirmReset = false
            if (confirmed) KeyBindsPlatform.resetAll()
        }
    }
}

internal fun LazyListScope.keyBindItems(state: KeyBindsState, rows: List<KeyBindRow>, gap: Dp) {
    item(key = "keybinds", contentType = "keybinds") { KeyBindsToolbar(state, rows, Modifier.padding(top = gap)) }
    val shown = shown(state, rows)
    if (shown.isEmpty()) {
        item(key = "empty", contentType = "empty") { NoKeyBinds(state.selectedKey, rows, Modifier.padding(top = ToolbarGap)) }
    } else if (state.sort != KeyBindSort.Default) {
        keyBindCards(shown, ToolbarGap)
    } else {
        shown.groupBy { it.category }.forEach { (title, groupRows) ->
            item(key = "category:$title", contentType = "category") {
                SectionHeader(title, Modifier.padding(start = 4.dp, top = ToolbarGap + 4.dp), contentPadding = PaddingValues(0.dp))
            }
            keyBindCards(groupRows, CardGap)
        }
    }
}

private fun LazyListScope.keyBindCards(rows: List<KeyBindRow>, firstGap: Dp) {
    itemsIndexed(rows, key = { _, row -> "bind:" + row.id }, contentType = { _, _ -> "bind" }) { index, row ->
        Box(Modifier.padding(top = if (index == 0) firstGap else CardGap)) { KeyBindCard(row, row.id == KeyBindCapture.target) }
    }
}

@Composable
private fun KeyBindsToolbar(state: KeyBindsState, rows: List<KeyBindRow>, modifier: Modifier = Modifier) {
    val changed = rows.any { !it.isDefault }
    val categories = remember(rows) { rows.map { it.category }.distinct() }
    val conflictCount = rows.count { it.conflicts.isNotEmpty() }
    val unboundCount = rows.count { it.unbound }
    val theme = PolyTheme.current
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(ToolbarGap)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionHeader(KeyBindsPlatform.text("controls.keybinds.title"), Modifier.padding(start = 4.dp).weight(1f), contentPadding = PaddingValues(0.dp))
            SearchField(
                state.query,
                { state.query = it.take(MAX_QUERY) },
                Modifier.weight(1f),
                placeholder = state.mode.placeholder,
                size = ControlSize.Regular,
            )
            Select(
                selected = state.mode,
                options = KeyBindSearch.entries,
                onSelect = { state.mode = it },
                modifier = Modifier.width(140.dp),
                label = { it.label },
                size = ControlSize.Regular,
                contentDescription = "Search by",
            )
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SegmentedChips(
                KeyBindView.entries,
                state.view,
                { state.view = it },
                Modifier.align(Alignment.CenterVertically),
                label = {
                    when (it) {
                        KeyBindView.All -> "All"
                        KeyBindView.Conflicts -> "Clashing ($conflictCount)"
                        KeyBindView.Unbound -> "Not bound ($unboundCount)"
                    }
                },
            )
            Select(
                selected = state.category,
                options = listOf<String?>(null) + categories,
                onSelect = { state.category = it },
                modifier = Modifier.width(190.dp),
                label = { it ?: "All categories" },
                contentDescription = "Category",
            )
            Select(
                selected = state.sort,
                options = KeyBindSort.entries,
                onSelect = { state.sort = it },
                modifier = Modifier.width(160.dp),
                label = { it.label },
                contentDescription = "Sort",
            )
            TextButton(KeyBindsPlatform.text("controls.resetAll"), { state.confirmReset = true }, enabled = changed)
        }
        state.selectedKey?.let { keyId ->
            Row(Modifier.fillMaxWidth().padding(start = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Showing key binds on", color = theme.textColorSecondary, style = theme.typography.small, maxLines = 1)
                KeyCap(keymapLabel(keyId).ifEmpty { "Space" })
                TextButton("Show all", { state.selectedKey = null }, style = ControlStyle.Ghost)
            }
        }
    }
}

@Composable
private fun NoKeyBinds(selectedKey: String?, rows: List<KeyBindRow>, modifier: Modifier = Modifier) {
    if (selectedKey != null && rows.none { !it.unbound && it.uses(selectedKey) }) {
        EmptyState(
            "Nothing uses ${keymapLabel(selectedKey)}",
            modifier.fillMaxWidth().height(160.dp),
            text = "Click a key bind's button, then press this key to use it.",
        )
    } else {
        EmptyState("No key binds match", modifier.fillMaxWidth().height(160.dp), text = "Try a different search or filter.")
    }
}

@Composable
private fun KeyBindCard(row: KeyBindRow, capturing: Boolean) {
    val theme = PolyTheme.current
    val conflict = row.conflicts.isNotEmpty() && !capturing
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Row(
        Modifier
            .fillMaxWidth()
            .hoverable(source)
            .cardSurface()
            .heightIn(min = RowMinHeight)
            .padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(row.name, color = theme.textColor, style = theme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            Text(
                "${row.owner} / ${row.category}",
                color = theme.textColorSecondary,
                style = theme.typography.caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
            if (conflict) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon("alert-circle", null, Modifier.size(12.dp), tint = theme.error)
                    Text(
                        "Clashes with " + row.conflicts.joinToString(", "),
                        color = theme.error,
                        style = theme.typography.caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        softWrap = false,
                    )
                }
            }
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
