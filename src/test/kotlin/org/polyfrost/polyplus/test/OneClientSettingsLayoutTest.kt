package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.CosmeticVisibility
import org.polyfrost.polyplus.client.PolyPlusCosmeticsConfig
import org.polyfrost.polyplus.client.PolyPlusMainMenuConfig
import org.polyfrost.polyplus.client.PolyPlusScreensConfig
import org.polyfrost.polyplus.client.gui.OneClientSettingsLayout

class OneClientSettingsLayoutTest {
    private fun option(config: String, id: String): Property<*> =
        ConfigManager.active().get("${PolyPlusConstants.ID}-$config.json").getProp(id)

    @Test
    fun `search knows an option's page from the start`() {
        PolyPlusScreensConfig.preload()
        PolyPlusCosmeticsConfig.preload()
        OneClientSettingsLayout.mark()
        assertEquals("polyplus:oneclient/mainmenu", option("screens", "customSettings").getMetadata("settingsPage"))
        assertEquals("polyplus:oneclient/cosmetics", option("cosmetics", "capesVisibility").getMetadata("settingsPage"))
        assertEquals(listOf("All Cosmetics"), option("cosmetics", "capesVisibility").getMetadata("searchTags"))
    }

    @Test
    fun `all cosmetics sets every type and has no value while they differ`() {
        PolyPlusCosmeticsConfig.preload()
        val all = OneClientSettingsLayout.options("cosmetics").filterIsInstance<Property<*>>().first { it.id == "allCosmetics" }
        val types = ConfigManager.active().get("${PolyPlusConstants.ID}-cosmetics.json").map.values
            .filterIsInstance<Property<*>>().filter { it.type == CosmeticVisibility::class.java }
        val before = types.map { it.get() }
        try {
            all.setAsReferential(CosmeticVisibility.FRIENDS)
            assertEquals(12, types.size)
            assertEquals(setOf<Any?>(CosmeticVisibility.FRIENDS), types.map { it.get() }.toSet())
            assertEquals(CosmeticVisibility.FRIENDS, all.get())

            types.last().setAsReferential(CosmeticVisibility.EVERYONE)
            assertNull(all.get())
        } finally {
            types.forEachIndexed { index, type -> type.setAsReferential(before[index]) }
        }
    }

    @Test
    fun `main menu options saved as hide read as show`() {
        PolyPlusMainMenuConfig.preload()
        val options = ConfigManager.active().get("${PolyPlusConstants.ID}-mainmenu.json").map.values
        assertEquals(8, options.count { it.getMetadata<Any?>("inverted") == true })
    }
}
