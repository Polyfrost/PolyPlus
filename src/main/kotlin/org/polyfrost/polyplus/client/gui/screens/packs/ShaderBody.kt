@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.packs

import org.polyfrost.design.ui.ExperimentalDesignUiApi

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.contextMenu
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.isMinecraftTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.screens.settings.SHADERS_OFF
import org.polyfrost.polyplus.client.gui.screens.world.ConfirmDialog
import org.polyfrost.polyplus.client.gui.screens.world.DialogSpec

private val ShaderPackScrollbarGutter = 12.dp
private val ShaderPackGap = 8.dp
private val ShaderCellMinWidth = 56.dp
private val ShaderCellMaxWidth = 188.dp
private val ShaderIconMaxSize = 124.dp
private const val SHADER_COLUMNS = 6

private enum class ShaderView(val label: String, val icon: String) {
    List("List view", "align-left"),
    Grid("Grid view", "grid"),
}

@Composable
internal fun ShaderBody(
    session: ShaderSession,
    modifier: Modifier = Modifier,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    LaunchedEffect(session) {
        while (true) {
            delay(50)
            session.tick()
        }
    }

    DisposableEffect(session) {
        PackDrops.shaders = session
        onDispose { if (PackDrops.shaders === session) PackDrops.shaders = null }
    }

    var query by remember(session) { mutableStateOf("") }
    var packView by remember(session) { mutableStateOf(ShaderView.Grid) }
    val options = session.optionsScreen
    if (options != null) {
        ShaderOptionsView(
            root = options,
            revision = session.optionsRevision,
            onChanged = session::notifyOptionsChanged,
            onClose = session::closePackOptions,
            modifier = modifier,
        )
    } else {
        ShaderPackList(session, query, { query = it }, packView, { packView = it }, modifier, trailing)
    }
    ShaderDialogs(session)
}

@Composable
private fun ShaderPackList(
    session: ShaderSession,
    query: String,
    onQuery: (String) -> Unit,
    view: ShaderView,
    onViewChange: (ShaderView) -> Unit,
    modifier: Modifier,
    trailing: (@Composable RowScope.() -> Unit)?,
) {
    val theme = PolyTheme.current
    val filter = query.trim()
    val items = session.items().filter { it.title.contains(filter, ignoreCase = true) || it.label.contains(filter, ignoreCase = true) }
    Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(Modifier.fillMaxWidth().padding(end = ShaderPackScrollbarGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            SearchField(query, onQuery, Modifier.weight(1f), placeholder = "Search shader packs", size = ControlSize.Regular)
            ShaderView.entries.forEach { layout ->
                IconButton(if (layout == ShaderView.Grid && isMinecraftTheme) "assets/polyplus/mainmenu/minecraft/shader-grid.svg" else layout.icon, layout.label, { onViewChange(layout) }, active = layout == view, tooltip = layout.label)
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val grid = view == ShaderView.Grid
            val width = maxWidth - ShaderPackScrollbarGutter
            val cell = ((width - ShaderPackGap * (SHADER_COLUMNS - 1)) / SHADER_COLUMNS).coerceIn(ShaderCellMinWidth, ShaderCellMaxWidth)
            val columns = if (grid) ((width + ShaderPackGap) / (cell + ShaderPackGap) + 0.01f).toInt().coerceAtLeast(1) else 1
            val iconSize = minOf((width - ShaderPackGap * (columns - 1)) / columns - 20.dp, ShaderIconMaxSize)
            if (items.isEmpty()) {
                Text("No matching shader packs", Modifier.align(Alignment.Center), color = theme.mutedText)
            } else {
                val scroll = key(filter) { rememberScrollState() }
                ScrollContainer(scroll, Modifier.fillMaxSize(), gutter = ShaderPackScrollbarGutter, fadingEdges = true) {
                    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(if (grid) 10.dp else 4.dp)) {
                        items.chunked(columns).forEach { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ShaderPackGap)) {
                                row.forEach { item ->
                                    key(item.id) {
                                        ShaderPackRow(item, session, Modifier.weight(1f), grid, iconSize)
                                    }
                                }
                                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(end = ShaderPackScrollbarGutter), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            TextButton("Open shader folder", "folder", session::openFolder, style = ControlStyle.Secondary)
            Spacer(Modifier.weight(1f))
            TextButton(
                "Shader options",
                session::openPackOptions,
                enabled = session.hasPackOptions,
                style = ControlStyle.Secondary,
            )
            trailing?.invoke(this)
        }
    }
}

@Composable
private fun ShaderPackRow(item: ShaderItem, session: ShaderSession, modifier: Modifier, grid: Boolean, iconSize: Dp) {
    val theme = PolyTheme.current
    val accent = PolyTheme.accent
    val selected = item.id == session.activeName
    val tile = modifier.card(10.dp, selected = selected)
            .clip(PolyTheme.shape(10.dp))
            .contextMenu(entries = {
                buildList {
                    if (item.file != null) {
                        add(MenuAction("Show in folder", { session.showInFolder(item) }, icon = "folder"))
                    }
                    if (item.file != null || selected && session.hasPackOptions) {
                        add(MenuAction("Shader options", session::openPackOptions, icon = "cog", enabled = selected && session.hasPackOptions))
                    }
                    if (item.file != null) {
                        add(MenuAction("Delete", { session.askDelete(item) }, icon = "trash"))
                    }
                }
            })
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
            .selectable(selected = selected, role = Role.RadioButton) { session.select(item.id) }
    if (grid) {
        Column(
            tile.height(iconSize + if (iconSize < 100.dp) 72.dp else 74.dp).padding(horizontal = 1.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShaderPackIcon(item, iconSize)
            TooltipBox(item.title) {
                Text(
                    item.label,
                    style = if (iconSize < 100.dp) theme.typography.caption.copy(fontSize = theme.typography.caption.fontSize * if (iconSize < 50.dp) 0.68f else 0.9f) else theme.typography.body, maxLines = 3,
                    overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
                )
            }
        }
    } else {
        Row(
            tile.heightIn(min = 58.dp).padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ShaderPackIcon(item, 42.dp)
            Text(item.title, Modifier.weight(1f), style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (selected) Text("Active", color = accent, style = theme.typography.small)
        }
    }
}

@Composable
private fun ShaderPackIcon(item: ShaderItem, size: Dp) {
    val bitmap by produceState<ImageBitmap?>(null, item.file) {
        value = withContext(Dispatchers.IO) { item.loadIcon() }
    }
    val theme = PolyTheme.current
    Box(Modifier.size(size).clip(PolyTheme.shape(8.dp)).background(theme.componentBackground), contentAlignment = Alignment.Center) {
        val image = bitmap
        if (image != null) {
            Image(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
        } else {
            val fallback = if (item.id == SHADERS_OFF) "close" else "paintbrush"
            Icon(fallback, null, Modifier.size(size * 0.55f), theme.textColorSecondary)
        }
    }
}

@Composable
private fun ShaderDialogs(session: ShaderSession) {
    when (val dialog = session.dialog) {
        is ShaderDialog.Notice -> ConfirmDialog(
            DialogSpec(dialog.title, dialog.message, "OK", null, danger = false) {},
        ) { session.dialog = null }
        is ShaderDialog.Delete -> ConfirmDialog(
            DialogSpec("Delete shader pack?", dialog.item.title, "Delete", "Cancel", danger = true) {},
        ) { session.deleteShader(dialog.item, it) }
        is ShaderDialog.HardDelete -> ConfirmDialog(
            DialogSpec("Delete permanently?", PackSession.names(dialog.paths), "Delete", "Cancel", danger = true) {},
        ) { session.deleteHard(dialog.paths, it) }
        null -> Unit
    }
}
