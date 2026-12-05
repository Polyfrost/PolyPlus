@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.world

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.ControlSize
import org.polyfrost.oneconfig.api.ui.v1.components.ControlStyle
import org.polyfrost.oneconfig.api.ui.v1.components.Divider
import org.polyfrost.oneconfig.api.ui.v1.components.IconButton
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.components.TextField
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.oneconfig.internal.ui.components.item.ItemIcon
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.lobbyshell.PanelHint
import org.polyfrost.polyplus.client.gui.lobbyshell.PanelPageColumn
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.screens.ScreenShell

private const val PRESET_COLUMNS = 3
private const val MAX_CODE = 1230

class FlatWorldShell(shell: ScreenShell, private val draft: FlatWorldDraft) : WorldShellScreen(shell) {
    override val title: String get() = "Customize superflat"

    override fun back() = draft.cancel()

    @Composable
    override fun Body() {
        FlatWorldContent(draft)
    }
}

@Composable
fun FlatWorldContent(draft: FlatWorldDraft) {
    WorldContentColumn {
        PanelPageColumn(Modifier.weight(1f)) {
            LayersBlock(draft)
            SectionSpace()
            WorldBlock("Presets", "Picking one replaces your layers and biome.") {
                ChoiceGrid(draft.presets, PRESET_COLUMNS) { preset ->
                    ChoiceCard(
                        preset.name,
                        preset.biome,
                        preset.code == draft.code,
                        { draft.usePreset(preset.code) },
                        Modifier.fillMaxSize(),
                        leading = { ItemIcon(preset.item, Modifier.size(34.dp)) },
                    )
                }
            }
            SectionSpace()
            CodeBlock(draft)
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton("Cancel", draft::cancel, style = ControlStyle.Ghost, size = ControlSize.Large)
            TextButton("Use vanilla screen", draft::useVanilla, style = ControlStyle.Ghost, size = ControlSize.Large)
            Spacer(Modifier.weight(1f))
            TextButton("Done", draft::done, style = ControlStyle.Primary, size = ControlSize.Large)
        }
    }
}

@Composable
private fun LayersBlock(draft: FlatWorldDraft) {
    val layers = draft.layers
    WorldBlock("Layers", "Listed from top to bottom. Biome: ${draft.biome}.") {
        if (layers.isEmpty()) {
            PanelHint("No layers left. Pick a preset to start again.")
        } else {
            Column(Modifier.fillMaxWidth().card(WorldKit.CardRadius).padding(4.dp)) {
                layers.forEachIndexed { index, layer ->
                    if (index > 0) Divider(Modifier.fillMaxWidth().padding(horizontal = 12.dp))
                    val place = when {
                        layers.size == 1 -> null
                        index == 0 -> "Top layer"
                        index == layers.size - 1 -> "Bottom layer"
                        else -> null
                    }
                    LayerRow(layer, place) { draft.removeLayer(index) }
                }
            }
        }
    }
}

@Composable
private fun LayerRow(layer: FlatLayer, place: String?, onRemove: () -> Unit) {
    val theme = OneConfigTheme.current
    val height = if (layer.height == 1) "1 block" else "${layer.height} blocks"
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ItemIcon(layer.item, Modifier.size(32.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(layer.name, color = theme.textColor, style = theme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            Text(listOfNotNull(height, place).joinToString("  ·  "), color = theme.textColorSecondary, style = theme.typography.small)
        }
        IconButton(
            icon = SOCIAL_ASSETS + "trash-01.svg",
            contentDescription = "Remove ${layer.name}",
            onClick = onRemove,
            tint = theme.textColorSecondary,
            frameSize = 28.dp,
            iconSize = 16.dp,
        )
    }
}

@Composable
private fun CodeBlock(draft: FlatWorldDraft) {
    var text by remember(draft.code) { mutableStateOf(draft.code) }
    val code = text.trim()
    val usable = code.length > 1 && code != draft.code
    val apply = { if (usable) draft.usePreset(code) }
    WorldBlock("Preset code", "Copy this to share your layers, or paste a code to use it.") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                maxLength = MAX_CODE,
                onSubmit = apply,
            )
            TextButton("Use code", apply, enabled = usable)
        }
    }
}
