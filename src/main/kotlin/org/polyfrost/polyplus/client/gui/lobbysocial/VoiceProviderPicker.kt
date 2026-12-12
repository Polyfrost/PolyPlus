@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.lobbysocial

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.rememberGridReorderState
import org.polyfrost.design.ui.components.reorderContainer
import org.polyfrost.design.ui.components.reorderOverlay
import org.polyfrost.design.ui.components.reorderableItem
import org.polyfrost.design.ui.components.withItemMoved
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.network.http.responses.VoiceProviderId
import org.polyfrost.polyplus.client.party.VoiceProviderMode
import org.polyfrost.polyplus.client.party.VoiceProviderOption
import org.polyfrost.polyplus.client.party.VoiceProviders

internal val ProviderMenuWidth = 260.dp

private val ProviderRowHeight = 56.dp
private const val REFRESH_MS = 1_000L
private const val OFF_ALPHA = 0.5f

@Composable
internal fun VoiceProviderList(mode: VoiceProviderMode, modifier: Modifier = Modifier) {
    val ticks by produceState(0) {
        while (true) {
            delay(REFRESH_MS)
            value++
        }
    }
    var revision by remember { mutableStateOf(0) }
    val options = remember(ticks, revision) { VoiceProviders.options() }
    val ranked = mode == VoiceProviderMode.MY_ORDER
    val usable = options.filter { it.available }
    val unusable = options.filterNot { it.available }
    if (!ranked && unusable.none { VoiceProviders.of(it.id) != null }) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ProviderFrame {
            if (ranked) {
                RankedRows(usable) { order ->
                    VoiceProviders.setOrder(order + unusable.map { it.id }.filter { VoiceProviders.of(it) != null })
                    revision++
                }
                unusable.forEachIndexed { index, option -> RankedRow(option, null, first = usable.isEmpty() && index == 0) }
            } else {
                options.forEachIndexed { index, option -> StatusRow(option, first = index == 0) }
            }
        }
        if (ranked) ProviderNote("When you lead, your party uses the first provider in your order that everyone in voice can use.")
    }
}

@Composable
private fun ProviderFrame(content: @Composable () -> Unit) {
    val palette = shellPalette()
    val shape = PolyTheme.shape(12.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(palette.raise).border(1.dp, palette.line, shape)) { content() }
}

@Composable
private fun RankedRows(usable: List<VoiceProviderOption>, onOrder: (List<VoiceProviderId>) -> Unit) {
    if (usable.isEmpty()) return
    val palette = shellPalette()
    var dragged by remember { mutableStateOf<List<VoiceProviderOption>?>(null) }
    val rows = dragged?.takeIf { moved -> moved.map { it.id }.toSet() == usable.map { it.id }.toSet() } ?: usable
    val currentRows by rememberUpdatedState(rows)
    val listState = rememberLazyListState()
    val reorder = rememberGridReorderState(
        listState,
        { from, to -> currentRows.withItemMoved(from, to)?.let { dragged = it } },
        {
            dragged?.let { moved -> onOrder(moved.map { it.id }) }
            dragged = null
        },
        { null },
        {},
        axisLock = true,
        lift = false,
        sound = null,
        keyboardReorder = false,
    )
    Box(Modifier.fillMaxWidth().height(ProviderRowHeight * rows.size).reorderContainer(reorder)) {
        LazyColumn(Modifier.fillMaxWidth(), listState, userScrollEnabled = false) {
            itemsIndexed(rows, key = { _, option -> option.id.serializedName }) { index, option ->
                RankedRow(
                    option,
                    index + 1,
                    first = index == 0,
                    modifier = Modifier.animateItem(placementSpec = Motion.itemPlacementSpec()),
                    drag = Modifier.reorderableItem(reorder, option.id.serializedName, index, enabled = rows.size > 1),
                )
            }
        }
        reorder.overlayKey?.let { key -> rows.indexOfFirst { it.id.serializedName == key } }?.takeIf { it >= 0 }?.let { index ->
            RankedRow(rows[index], index + 1, first = true, modifier = Modifier.reorderOverlay(reorder).background(palette.popup))
        }
    }
}

@Composable
private fun RankedRow(option: VoiceProviderOption, rank: Int?, first: Boolean, modifier: Modifier = Modifier, drag: Modifier = Modifier) {
    val palette = shellPalette()
    Column(modifier.then(drag).fillMaxWidth()) {
        if (!first) HLine()
        Row(
            Modifier.fillMaxWidth().height(if (first) ProviderRowHeight else ProviderRowHeight - 1.dp).alpha(if (rank == null) OFF_ALPHA else 1f).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(Modifier.size(22.dp).clip(PolyTheme.shape(6.dp)).background(palette.account), contentAlignment = Alignment.Center) {
                ShellLine(rank?.toString() ?: "–", 12.sp, color = palette.text, weight = FontWeight.SemiBold, align = TextAlign.Center)
            }
            ProviderText(option, Modifier.weight(1f))
            if (rank != null) Icon(name = "dots-grid", contentDescription = null, modifier = Modifier.size(16.dp), tint = palette.faint)
        }
    }
}

@Composable
private fun StatusRow(option: VoiceProviderOption, first: Boolean) {
    val palette = shellPalette()
    if (!first) HLine()
    Row(
        Modifier.fillMaxWidth().height(if (first) ProviderRowHeight else ProviderRowHeight - 1.dp).alpha(if (option.available) 1f else OFF_ALPHA).padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProviderText(option, Modifier.weight(1f))
        ShellLine(if (option.available) "Available" else "Unavailable", 12.sp, color = if (option.available) ShellOnline else palette.sub)
    }
}

@Composable
private fun ProviderText(option: VoiceProviderOption, modifier: Modifier) {
    val palette = shellPalette()
    Column(modifier) {
        ShellLine(option.label, 14.sp, color = palette.text, weight = FontWeight.Medium, line = 18.sp)
        ShellLine(option.detail, 12.sp, color = palette.sub, line = 16.sp)
    }
}

@Composable
private fun ProviderNote(text: String) {
    val palette = shellPalette()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        ShellIcon("info", palette.sub, 14.dp, Modifier.padding(top = 1.dp))
        ShellLine(text, 12.sp, color = palette.sub, line = 17.sp, maxLines = 3)
    }
}
