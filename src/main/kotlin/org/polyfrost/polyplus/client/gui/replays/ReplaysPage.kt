@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.replays

import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.polyplus.client.gui.lobbyshell.UnderlineTabs
import org.polyfrost.design.ui.components.TextButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay
import org.polyfrost.polyplus.client.gui.lobbyshell.EmptyState
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.NoMatchState
import org.polyfrost.polyplus.client.gui.lobbyshell.PageGrid
import org.polyfrost.polyplus.client.gui.lobbyshell.PageHeader
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.gui.screens.packs.PackFiles
import org.polyfrost.polyplus.client.social.SocialErrors
import org.polyfrost.polyplus.compat.replay.ReplayEntry
import org.polyfrost.polyplus.compat.replay.ReplayProvider
import org.polyfrost.design.ui.components.ScrollContainer

private const val RETRY_ARM_MILLIS = 600L

private class ReplayDeletion(val entry: ReplayEntry, val trash: Boolean, val retry: Boolean = false)

private class ReplaysView {
    var query by mutableStateOf("")
    var providerId by mutableStateOf<String?>(null)
    var deletion by mutableStateOf<ReplayDeletion?>(null)
    var closed = false

    fun askDelete(entry: ReplayEntry) {
        deletion = ReplayDeletion(entry, PackFiles.trashSupported)
    }

    fun delete(confirmed: ReplayDeletion) {
        deletion = null
        val entry = confirmed.entry
        ReplayLibrary.delete(entry, confirmed.trash) { result ->
            when {
                result == DeleteResult.CHANGED -> SocialErrors.emit("${entry.name} changed since it was listed, so it wasn't deleted.")
                confirmed.trash && !closed -> deletion = ReplayDeletion(entry, trash = false, retry = true)
                else -> SocialErrors.emit("Couldn't delete ${entry.name}. It may be in use.")
            }
        }
    }

    fun provider(providers: List<ReplayProvider>): ReplayProvider? =
        providers.firstOrNull { it.id == providerId } ?: providers.singleOrNull()

    val narrowed: Boolean get() = query.isNotBlank() || providerId != null

    fun matching(entries: List<ReplayEntry>): List<ReplayEntry> {
        val needle = query.trim()
        return entries.filter { entry ->
            (providerId == null || entry.provider.id == providerId) &&
                (needle.isEmpty() || entry.name.contains(needle, true) || entry.world?.contains(needle, true) == true)
        }
    }
}

@Composable
internal fun ReplaysPage(selected: ReplayEntry?, onBack: () -> Unit, onSelect: (ReplayEntry) -> Unit, onWatch: (ReplayEntry) -> Unit) {
    if (!ReplayLibrary.enabled) return
    val view = remember { ReplaysView() }
    LaunchedEffect(Unit) { ReplayLibrary.reload() }
    DisposableEffect(view) { onDispose { view.closed = true } }
    Row(
        Modifier.fillMaxSize().padding(start = LobbyLayout.Margin, end = LobbyLayout.Margin, top = LobbyLayout.Top),
        horizontalArrangement = Arrangement.spacedBy(LobbyLayout.Gap),
    ) {
        Column(
            Modifier.weight(1f).fillMaxHeight().padding(bottom = LobbyLayout.PageBottom),
            verticalArrangement = Arrangement.spacedBy(PageGrid.Gap),
        ) {
            ReplaysHeader(view, onBack)
            val latest = ReplayLibrary.entries.firstOrNull()
            if (latest != null && !view.narrowed) LatestReplayStrip(latest, latest.path == selected?.path, onSelect, onWatch, view::askDelete)
            ReplaysBody(view, latest, selected, onSelect, onWatch, Modifier.weight(1f).fillMaxWidth())
        }
        ReplayDetailsPanel(selected, onWatch, view::askDelete, Modifier.width(LobbyLayout.UnitWidth).fillMaxHeight().padding(bottom = LobbyLayout.RightColumnBottom))
    }
    view.deletion?.let { DeleteReplayDialog(it, onConfirm = { view.delete(it) }, onDismiss = { view.deletion = null }) }
}

@Composable
private fun DeleteReplayDialog(deletion: ReplayDeletion, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val name = deletion.entry.name
    var armed by remember(deletion) { mutableStateOf(!deletion.retry) }
    LaunchedEffect(deletion) {
        delay(RETRY_ARM_MILLIS)
        armed = true
    }
    ConfirmDialog(
        title = if (deletion.retry) "Couldn't use the ${PackFiles.trashLabel}" else "Delete $name?",
        text = when {
            deletion.retry -> "Delete $name for good instead? This can't be undone."
            deletion.trash -> "The replay goes to the ${PackFiles.trashLabel}."
            else -> "This can't be undone."
        },
        confirmLabel = "Delete",
        dismissLabel = "Cancel",
        icon = LobbyIcons.TRASH,
        danger = true,
        confirmEnabled = armed,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

@Composable
private fun ReplaysHeader(view: ReplaysView, onBack: () -> Unit) {
    val providers = ReplayLibrary.providers
    val focus = view.provider(providers)
    PageHeader(
        "Replays",
        view.query,
        { view.query = it },
        "Search replays",
        onBack,
        filters = if (providers.size > 1) {
            { UnderlineTabs(listOf(TabItem<String?>(null, "All")) + providers.map { TabItem<String?>(it.id, it.name) }, view.providerId) { view.providerId = it } }
        } else {
            null
        },
    ) {
        if (ReplayLibrary.failed && ReplayLibrary.entries.isNotEmpty()) {
            TextButton(text = "Some replays didn't load. Try again", onClick = { ReplayLibrary.reload() }, style = ControlStyle.Secondary, size = ControlSize.Large)
        }
        if (focus != null) {
            TextButton(text = "Open folder", icon = FOLDER_ICON, onClick = { focus.openFolderSafely() }, style = ControlStyle.Secondary, size = ControlSize.Large)
            TextButton(text = "Open ${focus.name}", icon = VIDEO_ICON, onClick = { focus.openBrowserSafely() }, style = ControlStyle.Secondary, size = ControlSize.Large)
        } else {
            providers.forEach { provider ->
                TextButton(text = "Open ${provider.name}", icon = VIDEO_ICON, onClick = { provider.openBrowserSafely() }, style = ControlStyle.Secondary, size = ControlSize.Large)
            }
        }
    }
}

@Composable
private fun ReplaysBody(
    view: ReplaysView,
    latest: ReplayEntry?,
    selected: ReplayEntry?,
    onSelect: (ReplayEntry) -> Unit,
    onWatch: (ReplayEntry) -> Unit,
    modifier: Modifier,
) {
    val entries = ReplayLibrary.entries
    when {
        entries.isEmpty() && (ReplayLibrary.loading || !ReplayLibrary.loaded) -> EmptyState("Loading replays", modifier.panel())
        entries.isEmpty() && ReplayLibrary.failed -> EmptyState("Couldn't load replays", modifier.panel(), "Your replay folder couldn't be read.") {
            TextButton(text = "Try again", onClick = { ReplayLibrary.reload() }, style = ControlStyle.Primary, size = ControlSize.Large)
        }
        entries.isEmpty() -> EmptyState("No replays yet", modifier.panel(), "Start recording from the pause menu.") {
            view.provider(ReplayLibrary.providers)?.let { provider ->
                TextButton(text = "Open folder", icon = FOLDER_ICON, onClick = { provider.openFolderSafely() }, style = ControlStyle.Primary, size = ControlSize.Large)
            }
        }
        else -> {
            val matching = view.matching(entries)
            val visible = if (view.narrowed) matching else matching.filter { it !== latest }
            when {
                visible.isNotEmpty() -> ReplayGrid(visible, selected, onSelect, onWatch, view::askDelete, modifier)
                view.narrowed -> NoMatchState("replays", ReplayLibrary.providers.firstOrNull { it.id == view.providerId }?.name, view.query, modifier.panel())
                else -> EmptyState("No other replays", modifier.panel(), "Your latest replay is above.")
            }
        }
    }
}

@Composable
private fun ReplayGrid(entries: List<ReplayEntry>, selected: ReplayEntry?, onSelect: (ReplayEntry) -> Unit, onWatch: (ReplayEntry) -> Unit, onDelete: (ReplayEntry) -> Unit, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val rowHeight = PageGrid.rowHeight(maxHeight)
        val grid = rememberLazyGridState()
        ScrollContainer(grid, Modifier.fillMaxSize(), scrollbar = false) {
            LazyVerticalGrid(
                GridCells.Fixed(PageGrid.COLUMNS),
                Modifier.fillMaxSize(),
                grid,
                horizontalArrangement = Arrangement.spacedBy(PageGrid.Gap),
                verticalArrangement = Arrangement.spacedBy(PageGrid.Gap),
            ) {
                items(entries, key = { "${it.provider.id}:${it.path}" }) { entry ->
                    ReplayCard(entry, entry.path == selected?.path, onSelect, onWatch, onDelete, Modifier.fillMaxWidth().height(rowHeight))
                }
            }
        }
    }
}
