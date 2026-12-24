package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.settings.SHADERS_ENTRY_ID
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsCategory
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsEntry
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsGroup
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsOwner
import org.polyfrost.polyplus.client.gui.screens.settings.SettingsPages
import org.polyfrost.polyplus.client.gui.screens.settings.entryId
import org.polyfrost.polyplus.client.gui.screens.settings.shaderSettingsEntry

class ShaderSettingsPlacementTest {
    @Test
    fun `shaders appears directly below resource packs as a single page`() {
        val videoId = SettingsCategory.Video.entryId
        val packsId = SettingsCategory.Packs.entryId
        val builtIn = listOf(
            SettingsEntry(videoId, "Video", "hud", SettingsOwner.Minecraft, SettingsGroup.Game),
            SettingsEntry(packsId, "Resource packs", "package", SettingsOwner.Minecraft, SettingsGroup.Game),
        )

        val nodes = SettingsPages.nodes(builtIn, listOf(shaderSettingsEntry))
        assertEquals(listOf(videoId, packsId, SHADERS_ENTRY_ID), nodes.map { it.id })
        assertEquals(listOf(SHADERS_ENTRY_ID), nodes.last().tabs.map { it.id })
    }
}
