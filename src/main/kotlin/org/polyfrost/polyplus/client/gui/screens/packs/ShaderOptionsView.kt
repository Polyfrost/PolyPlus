@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.packs

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.IntSize
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.ExperimentalDesignUiApi

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.DrillRow
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderConfigEntry
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderConfigScreen
import org.polyfrost.polyplus.client.gui.screens.world.ConfirmDialog
import org.polyfrost.polyplus.client.gui.screens.world.DialogSpec

private val OptionsTwoColumnWidth = 720.dp
private val OptionsCompactWidth = 560.dp
private val OptionsCompactHeight = 480.dp
private val OptionRowMinHeight = 62.dp
private val OptionsScrollbarGutter = 12.dp
private val OptionLabelGap = 4.dp
private val OptionControlGap = 8.dp
private val OptionHelpHeight = 128.dp
private val OptionHelpMaxWidth = 760.dp
private val FormattingRegex = Regex("§.")

@Composable
internal fun ShaderOptionsView(
    root: ShaderConfigScreen,
    revision: Int,
    onChanged: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stack = remember(root) { mutableStateListOf(root) }
    val current = stack.lastOrNull() ?: root
    var query by remember(root) { mutableStateOf("") }
    var confirmReset by remember { mutableStateOf(false) }
    var confirmExit by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }

    val saveOptions = {
        runCatching { root.save() }
            .onSuccess { onClose() }
            .onFailure { saveFailed = true }
        Unit
    }

    val handleBack: () -> Unit = {
        if (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        } else if (root.isModified()) {
            confirmExit = true
        } else {
            onClose()
        }
    }

    EscapeCloses(handleBack)

    val result = remember(current, revision) { runCatching { current.entries() } }
    val filter = query.trim()
    val entries = remember(root, current, revision, result, filter) {
        if (filter.isEmpty()) result.getOrDefault(emptyList()).map { ShaderOptionResult(it, emptyList()) }
        else searchShaderOptions(root, filter)
    }
    val modified = remember(root, revision) { runCatching { root.isModified() }.getOrDefault(false) }
    val theme = PolyTheme.current
    var help by remember(current, filter) { mutableStateOf<ShaderConfigEntry?>(null) }

    val actions: @Composable () -> Unit = {
        val status = if (saveFailed) "Couldn't save shader options." else if (modified) "Unsaved changes" else null
        if (status != null) {
            Text(status, color = theme.textColorSecondary, style = theme.typography.small, maxLines = 1)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(OptionControlGap), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Discard", {
                runCatching { root.cancel() }
                onChanged()
            }, style = ControlStyle.Secondary, size = ControlSize.Regular, enabled = modified)
            TextButton("Reset all", { confirmReset = true }, style = ControlStyle.Secondary, size = ControlSize.Regular)
            TextButton(
                "Apply",
                saveOptions,
                style = ControlStyle.Primary,
                size = ControlSize.Regular,
                enabled = modified,
            )
        }
    }

    BoxWithConstraints(modifier.fillMaxSize()) {
        val compact = maxWidth < OptionsCompactWidth || maxHeight < OptionsCompactHeight
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (compact) 10.dp else 18.dp)) {
            Row(Modifier.fillMaxWidth().padding(end = OptionsScrollbarGutter), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                IconButton("left-arrow", "Back", handleBack, size = ControlSize.Regular)
                Text(
                    stripFormatting(current.title),
                    Modifier.weight(1f),
                    color = theme.textColor,
                    style = theme.typography.title,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
                if (!compact) actions()
            }

            Row(Modifier.fillMaxWidth().padding(end = OptionsScrollbarGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchField(query, { query = it }, Modifier.weight(1f), placeholder = "Search shader options", size = ControlSize.Regular)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val effectiveColumns = if (filter.isEmpty() && maxWidth >= OptionsTwoColumnWidth) {
                    current.columnsHint.coerceIn(1, 2)
                } else 1
                if (entries.isEmpty()) {
                    val message = when {
                        result.isFailure -> "Couldn't load shader options"
                        filter.isNotEmpty() -> "No matching shader options"
                        else -> "No options on this screen"
                    }
                    EmptyState(message, Modifier.fillMaxSize(), icon = "settings")
                } else {
                    val scroll = key(current, filter) { rememberScrollState() }
                    ScrollContainer(scroll, Modifier.fillMaxSize(), gutter = OptionsScrollbarGutter, fadingEdges = true) {
                        Column(
                            Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            entries.chunked(effectiveColumns).forEach { line ->
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    line.forEach { result ->
                                        val hover = remember { MutableInteractionSource() }
                                        val hovered by hover.collectIsHoveredAsState()
                                        LaunchedEffect(hovered, result.entry) {
                                            if (hovered) {
                                                help = result.entry
                                            } else if (help?.raw === result.entry.raw) {
                                                help = null
                                            }
                                        }
                                        val tooltip = if (compact) shaderOptionTooltip(result.entry.description) else null
                                        val row: @Composable () -> Unit = {
                                            Box(
                                                Modifier.fillMaxWidth().card(10.dp).hoverable(hover).heightIn(min = OptionRowMinHeight)
                                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                key(result.entry.raw, result.path.map { it.identity }) {
                                                    ShaderOptionValue(result.entry, result.path, { screen ->
                                                        if (filter.isNotEmpty()) {
                                                            stack.clear()
                                                            stack.add(root)
                                                            stack.addAll(result.path)
                                                            query = ""
                                                        }
                                                        stack.add(screen)
                                                    }, onChanged)
                                                }
                                            }
                                        }
                                        Box(Modifier.weight(1f)) {
                                            if (tooltip != null) TooltipBox(tooltip) { row() } else row()
                                        }
                                    }
                                    repeat(effectiveColumns - line.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    }
                }
            }
            if (compact) {
                Row(
                    Modifier.fillMaxWidth().padding(end = OptionsScrollbarGutter),
                    horizontalArrangement = Arrangement.spacedBy(OptionControlGap, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                ) { actions() }
            } else {
                ShaderOptionHelp(help, Modifier.fillMaxWidth().padding(end = OptionsScrollbarGutter))
            }
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            DialogSpec("Reset all shader options?", "Resets every option in this shader pack back to its default.", "Reset all", "Cancel", danger = true) {},
        ) { accepted ->
            confirmReset = false
            if (accepted) {
                runCatching { root.fullReset() }
                    .onSuccess { onClose() }
                    .onFailure { saveFailed = true }
            }
        }
    }

    if (confirmExit) {
        ConfirmDialog(
            DialogSpec("Save modified settings?", "You have unapplied shader option changes.", "Save", "Discard", danger = false) {},
        ) { save ->
            confirmExit = false
            if (save) saveOptions() else onClose()
        }
    }
}

@Composable
private fun ShaderOptionHelp(entry: ShaderConfigEntry?, modifier: Modifier = Modifier) {
    val theme = PolyTheme.current
    val description = remember(entry) { entry?.let { shaderOptionTooltip(it.description) } }
    Box(modifier.height(OptionHelpHeight), contentAlignment = Alignment.BottomCenter) {
        if (entry != null && description != null) {
            val shape = PolyTheme.shape(10.dp)
            Column(
                Modifier.wrapContentHeight(Alignment.Bottom, unbounded = true)
                    .widthIn(max = OptionHelpMaxWidth).fillMaxWidth()
                    .background(theme.popupBackground, shape)
                    .border(1.dp, theme.borderColor, shape)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(OptionControlGap),
            ) {
                Text(stripFormatting(entry.name), color = theme.textColor, style = theme.typography.body, textAlign = TextAlign.Center)
                Text(description, color = theme.textColorSecondary, style = theme.typography.small, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun ResetShaderOption(entry: ShaderConfigEntry.MutableEntry, onChanged: () -> Unit) {
    if (entry.isDefault) {
        Spacer(Modifier.width(ControlSize.Compact.height))
    } else {
        IconButton("undo", "Reset to default", {
            entry.resetToDefault()
            onChanged()
        }, size = ControlSize.Compact)
    }
}

@Composable
private fun ShaderOptionLabel(
    entry: ShaderConfigEntry,
    path: List<ShaderConfigScreen>,
    modifier: Modifier = Modifier,
) {
    val theme = PolyTheme.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(OptionLabelGap)) {
        if (path.isNotEmpty()) {
            Text(
                path.joinToString(" / ") { stripFormatting(it.title) },
                color = theme.textColorSecondary,
                style = theme.typography.small,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            stripFormatting(entry.name),
            color = if (entry is ShaderConfigEntry.Switch && entry.isProfile) PolyTheme.accent else theme.textColor,
            style = theme.typography.body,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun ShaderOptionRow(
    entry: ShaderConfigEntry.MutableEntry,
    path: List<ShaderConfigScreen>,
    onChanged: () -> Unit,
    content: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = ControlSize.Regular.height).padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OptionControlGap),
    ) {
        ShaderOptionLabel(entry, path, Modifier.weight(1f))
        ResetShaderOption(entry, onChanged)
        content()
    }
}

@Composable
private fun ShaderOptionValue(
    entry: ShaderConfigEntry,
    path: List<ShaderConfigScreen>,
    onOpenScreen: (ShaderConfigScreen) -> Unit,
    onChanged: () -> Unit,
) {
    when (entry) {
        is ShaderConfigEntry.SubScreen -> {
            DrillRow(
                null,
                stripFormatting(entry.name),
                path.takeIf { it.isNotEmpty() }?.joinToString(" / ") { stripFormatting(it.title) },
                { onOpenScreen(entry.screen) },
            )
        }
        is ShaderConfigEntry.Fixed -> {
            Row(
                Modifier.fillMaxWidth().height(ControlSize.Regular.height).padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OptionControlGap),
            ) {
                ShaderOptionLabel(entry, path, Modifier.weight(1f))
                val value = stripFormatting(entry.valueText)
                if (value.isNotBlank()) {
                    Text(value, color = PolyTheme.current.textColorSecondary, style = PolyTheme.current.typography.small, maxLines = 1)
                }
            }
        }
        is ShaderConfigEntry.Toggle -> {
            ShaderOptionRow(entry, path, onChanged) {
                Switch(
                    entry.checked,
                    {
                        entry.set(it)
                        onChanged()
                    },
                    label = stripFormatting(entry.name),
                    stateLabel = false,
                )
            }
        }
        is ShaderConfigEntry.Switch -> {
            ShaderOptionRow(entry, path, onChanged) {
                val choices = entry.choices
                if (choices != null && choices.labels.isNotEmpty()) {
                    ShortChoices {
                        Select(
                            choices.selected, choices.labels.indices.toList(),
                            { index ->
                                choices.select(index)
                                onChanged()
                            },
                            Modifier.widthIn(min = 152.dp, max = 260.dp),
                            label = { stripFormatting(choices.labels[it]) },
                            placeholder = stripFormatting(entry.valueText),
                            contentDescription = stripFormatting(entry.name),
                            size = ControlSize.Compact,
                        )
                    }
                } else {
                    IconButton("left-arrow", "Previous", { entry.prev(); onChanged() }, size = ControlSize.Compact)
                    Text(stripFormatting(entry.valueText), Modifier.width(88.dp), maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                    IconButton("right-arrow", "Next", { entry.next(); onChanged() }, size = ControlSize.Compact)
                }
            }
        }
        is ShaderConfigEntry.Slider -> {
            var drag by remember { mutableStateOf<Float?>(null) }
            ShaderOptionRow(entry, path, onChanged) {
                val text = stripFormatting(entry.valueText)
                Slider(
                    drag ?: entry.progress,
                    { value ->
                        drag = entry.set(value)
                        onChanged()
                    },
                    Modifier.width(128.dp),
                    onValueChangeFinished = { drag = null },
                    contentDescription = stripFormatting(entry.name),
                    valueDescription = { text },
                    size = ControlSize.Compact,
                )
                Text(
                    text, Modifier.widthIn(min = 54.dp, max = 116.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                )
            }
        }
    }
}

internal data class ShaderOptionResult(val entry: ShaderConfigEntry, val path: List<ShaderConfigScreen>)

internal fun searchShaderOptions(root: ShaderConfigScreen, query: String): List<ShaderOptionResult> = buildList {
    fun visit(screen: ShaderConfigScreen, path: List<ShaderConfigScreen>, ancestors: Set<Any>) {
        for (entry in runCatching { screen.entries() }.getOrDefault(emptyList())) {
            if (stripFormatting(entry.name).contains(query, ignoreCase = true)) add(ShaderOptionResult(entry, path))
            if (entry is ShaderConfigEntry.SubScreen && entry.raw !in ancestors) {
                visit(entry.screen, path + entry.screen, ancestors + entry.raw)
            }
        }
    }
    visit(root, emptyList(), emptySet())
}

private fun shaderOptionTooltip(description: List<String>): String? = buildString {
    description.asSequence().map(::stripFormatting).filter { it.isNotBlank() }.forEach { line ->
        if (line.startsWith("- ")) {
            if (isNotEmpty()) append('\n')
            append(line.removePrefix("- "))
        } else {
            if (isNotEmpty()) append(' ')
            append(line)
        }
    }
}.ifBlank { null }

private fun stripFormatting(text: String): String = text.replace(FormattingRegex, "")

@Composable
private fun ShortChoices(content: @Composable () -> Unit) {
    val window = LocalWindowInfo.current
    val height = with(LocalDensity.current) { 252.dp.roundToPx() }
    val short = object : WindowInfo by window {
        override val containerSize get() = IntSize(window.containerSize.width, minOf(window.containerSize.height, height))
    }
    CompositionLocalProvider(LocalWindowInfo provides short, content = content)
}
