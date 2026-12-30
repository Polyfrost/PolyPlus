package org.polyfrost.polyplus.test

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.PolyPlusLobbyConfig
import org.polyfrost.polyplus.client.PolyPlusMainMenuConfig
import org.polyfrost.polyplus.client.PolyPlusPartyConfig
import org.polyfrost.polyplus.client.PolyPlusPauseConfig
import org.polyfrost.polyplus.client.PolyPlusScreensConfig
import org.polyfrost.polyplus.client.gui.OneClientSettingsLayout

class OneClientSettingsLayoutTest {
    private companion object {
        const val MAIN = "${PolyPlusConstants.ID}.json"
    }

    private var standIn = false

    @BeforeEach
    fun load() {
        listOf(
            PolyPlusCosmeticsConfig, PolyPlusLobbyConfig, PolyPlusMainMenuConfig, PolyPlusPartyConfig, PolyPlusPauseConfig, PolyPlusScreensConfig,
        ).forEach { it.preload() }
        // the main config has tests that must be the first to load it
        if (ConfigManager.active().get(MAIN) == null) {
            ConfigManager.active().register(Tree.tree(MAIN))
            standIn = true
        }
    }

    @AfterEach
    fun removeStandIn() {
        if (standIn) ConfigManager.active().unregister(MAIN)
    }

    private fun page(config: String, option: String): String? =
        ConfigManager.active().get("${PolyPlusConstants.ID}$config.json").getProp(option).getMetadata("settingsPage")

    private fun shownAsOpposite(): List<String> =
        ConfigManager.active().get("${PolyPlusConstants.ID}-mainmenu.json").map.values
            .filter { it.getMetadata<Any?>("inverted") == true }.map { it.id!! }

    @Test
    fun `search knows every option's page from the start`() {
        OneClientSettingsLayout.mark()
        assertEquals("polyplus:oneclient/party", page("-party", "partyShareServer"))
        assertEquals("polyplus:oneclient/mainmenu", page("-screens", "customSettings"))
    }

    @Test
    fun `main menu options saved as hide read as show`() = assertEquals(8, shownAsOpposite().size)
}
