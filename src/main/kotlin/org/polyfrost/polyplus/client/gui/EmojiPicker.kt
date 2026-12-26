@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.ControlDefaults
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.components.rememberAnchoredPosition
import org.polyfrost.design.ui.components.rememberHoverState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.internal.components.LocalSearchFieldFocused
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.emoji.EmojiRecents
import org.polyfrost.polyplus.client.emoji.EmojiRegistry
import org.polyfrost.polyplus.client.gui.lobbyshell.popup

private const val PICKER_COLUMNS = 8
private const val SEARCH_MAX_LENGTH = 32
private val PickerWidth = 296.dp
private val PickerGridHeight = 232.dp

@Composable
internal fun EmojiPickerButton(enabled: Boolean = true, returnFocus: FocusRequester? = null, onSubmit: () -> Unit = {}, onPick: (String) -> Unit) {
    if (!EmojiRegistry.enabled() || EmojiAtlas.bitmap == null) return

    var open by remember { mutableStateOf(false) }
    val background by animateColorAsState(if (open) PolyTheme.accent.asSocialSelected else Color.Transparent, tween(Motion.standard))
    val buttonGlyph = remember { EmojiRegistry.resolve("smile") }
    val disabledAlpha = PolyTheme.current.disabledAlpha

    Box {
        Box(
            modifier = Modifier
                .size(34.dp)
                .graphicsLayer { alpha = if (enabled) 1f else disabledAlpha }
                .clip(SocialFieldShape)
                .background(background)
                .control("Emoji picker", { open = !open }, enabled = enabled, shape = SocialFieldShape, recipe = ControlDefaults.Media),
            contentAlignment = Alignment.Center,
        ) {
            if (buttonGlyph != null) {
                EmojiGlyph(buttonGlyph, Modifier.size(18.dp))
            } else {
                ThemedIcon(SOCIAL_ASSETS + "stars.svg", if (open) PolyTheme.accent else SocialTextSecondary, 16.dp)
            }
        }
        if (open) {
            val close: () -> Unit = {
                open = false
                runCatching { returnFocus?.requestFocus() }
            }
            EscapeCloses(close)
            Popup(
                popupPositionProvider = rememberAnchoredPosition(Placement.AboveEnd),
                onDismissRequest = close,
                properties = PopupProperties(focusable = true),
            ) {
                CompositionLocalProvider(LocalSearchFieldFocused provides remember { mutableStateOf(false) }) {
                    EmojiPickerPanel(
                        onPick = onPick,
                        onClose = close,
                        onSubmit = {
                            close()
                            onSubmit()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmojiPickerPanel(onPick: (String) -> Unit, onClose: () -> Unit, onSubmit: () -> Unit) {
    var query by remember { mutableStateOf("") }
    var picks by remember { mutableIntStateOf(0) }
    var picked by remember { mutableStateOf(false) }
    var enterHeld by remember { mutableStateOf(false) }
    var hovered by remember { mutableStateOf<EmojiRegistry.EmojiEntry?>(null) }
    val searchFocused = LocalSearchFieldFocused.current
    val searchFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { searchFocus.requestFocus() }

    val recents = remember(picks) { EmojiRecents.entries() }
    val results = remember(query) {
        if (query.isBlank()) EmojiRegistry.catalog else EmojiRegistry.search(query)
    }
    val pick: (EmojiRegistry.EmojiEntry) -> Unit = { entry ->
        EmojiRecents.record(entry.alias)
        picks++
        picked = true
        onPick(entry.alias)
    }

    Column(
        modifier = Modifier
            .width(PickerWidth)
            .popup(SocialPanelShape)
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        SearchField(
            query = query,
            onQueryChange = {
                val next = it.take(SEARCH_MAX_LENGTH)
                if (next != query && next.isNotBlank()) picked = false
                query = next
            },
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { searchFocused?.value = it.hasFocus }
                .onPreviewKeyEvent { event ->
                    val enter = event.key == Key.Enter || event.key == Key.NumPadEnter
                    if (enter && event.type == KeyEventType.KeyUp) {
                        if (enterHeld && !picked && query.isBlank()) onClose()
                        enterHeld = false
                    } else if (enter && !enterHeld) {
                        enterHeld = true
                        if (!event.isShiftPressed) {
                            if (picked) onSubmit() else if (query.isNotBlank()) EmojiRegistry.search(query).firstOrNull()?.let(pick)
                        }
                    }
                    enter
                },
            placeholder = "Search emoji",
            clearable = false,
            focusRequester = searchFocus,
        )

        if (results.isEmpty() && recents.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(PickerGridHeight), contentAlignment = Alignment.Center) {
                Text("No emoji match \"$query\"", color = SocialTextSecondary, style = PolyTheme.current.typography.small)
            }
        } else {
            val grid = rememberLazyGridState()
            ScrollContainer(grid, Modifier.fillMaxWidth().height(PickerGridHeight), scrollbar = false) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(PICKER_COLUMNS),
                    state = grid,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (query.isBlank() && recents.isNotEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("Recently used") }
                        items(recents, key = { "recent-${it.glyph}" }) { entry ->
                            EmojiCell(entry, onHover = { hovered = it }, onClick = { pick(entry) })
                        }
                        item(span = { GridItemSpan(maxLineSpan) }) { SectionHeader("All emoji") }
                    }
                    items(results, key = { it.glyph }) { entry ->
                        EmojiCell(entry, onHover = { hovered = it }, onClick = { pick(entry) })
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().height(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val preview = hovered
            if (preview != null) {
                EmojiGlyph(preview.glyph, Modifier.size(16.dp))
                Text(":${preview.alias}:", color = SocialTextSecondary, style = PolyTheme.current.typography.small, maxLines = 1, softWrap = false)
            } else {
                Text("Pick an emoji", color = SocialTextSecondary, style = PolyTheme.current.typography.small, maxLines = 1, softWrap = false)
            }
        }
    }
}

@Composable
private fun EmojiCell(
    entry: EmojiRegistry.EmojiEntry,
    onHover: (EmojiRegistry.EmojiEntry?) -> Unit,
    onClick: () -> Unit,
) {
    val hover = rememberHoverState()
    LaunchedEffect(hover.hovered) { if (hover.hovered) onHover(entry) }
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(SocialFieldShape)
            .hoverable(hover.interactionSource)
            .control(":${entry.alias}:", onClick, shape = SocialFieldShape, recipe = ControlDefaults.Media),
        contentAlignment = Alignment.Center,
    ) {
        EmojiGlyph(entry.glyph, Modifier.fillMaxSize().padding(4.dp))
    }
}
