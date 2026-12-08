package org.polyfrost.polyplus.client.gui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
//? if > 1.8.9 {
import net.minecraft.client.gui.screens.Screen
//?} else {
/*import net.minecraft.client.gui.screen.Screen
*///?}
import org.polyfrost.polyplus.client.gui.screens.packs.ShaderBody
import org.polyfrost.polyplus.client.gui.screens.packs.ShaderSession
import org.polyfrost.polyplus.compat.Mods

internal object ShadersSettingsPages : SettingsEntryProvider {
    fun register() {
        if (Mods.loaded(SHADER_MOD)) SettingsPages.register(this)
    }

    override fun entries(): List<SettingsEntry> = if (Shaders.available) {
        listOf(shaderSettingsEntry)
    } else {
        emptyList()
    }

    override fun search(entry: SettingsEntry, parent: () -> Screen?): List<SettingsSearchItem> =
        listOf(SettingsSearchItem("Shader packs", "Manage installed shader packs", null, null))

    @Composable
    override fun Page(entry: SettingsEntry, parent: () -> Screen?) {
        val session = remember { ShaderSession() }
        DisposableEffect(session) {
            onDispose { session.close() }
        }
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            if (session.optionsScreen == null) {
                SettingsPageHeader("Shaders", "Select a shader pack to enable it.")
            }
            ShaderBody(session, Modifier.weight(1f))
        }
    }
}

//? if > 1.8.9 {
private const val SHADER_MOD = "iris"
//?} else {
/*private const val SHADER_MOD = "cera"
*///?}

internal val shaderSettingsEntry = SettingsEntry(
    id = SHADERS_ENTRY_ID,
    label = "Shaders",
    icon = "paintbrush",
    owner = SettingsOwner.mod(SHADER_MOD),
    group = SettingsGroup.Game,
    placement = SettingsPlacement.After(SettingsCategory.Packs.entryId),
)
