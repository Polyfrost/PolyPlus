package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.PolyPlusMainMenuConfig

class MainMenuShowOptionsTest {
    private fun shownAsOpposite(): List<String> =
        ConfigManager.active().get("${PolyPlusConstants.ID}-mainmenu.json").map.values
            .filter { it.getMetadata<Any?>("inverted") == true }.map { it.id!! }

    @Test
    fun `options saved as hide keep reading as show after a profile switch`() {
        PolyPlusMainMenuConfig.preload()
        val before = shownAsOpposite()
        assertEquals(8, before.size)

        val previous = ConfigManager.activeProfile()
        val profile = "show-${System.nanoTime()}"
        ConfigManager.createProfile(profile)
        try {
            assertEquals(before, shownAsOpposite())
        } finally {
            ConfigManager.openProfile(previous)
            ConfigManager.deleteProfile(profile)
        }
    }
}
