package org.polyfrost.polyplus.test

import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Tree
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimitHud

class ApolloHudVisibilityTest {
    private val hud = ApolloHeightLimitHud()

    @AfterEach
    fun cleanUp() {
        if (hud.isReal) HudManager.removeHud(hud, delete = true)
        PolyPlusConfig.apolloHeightLimit = true
    }

    @Test
    fun `undoing a hide and delete shows the HUD again`() {
        hud.make()
        hud.hidden = true
        assertFalse(PolyPlusConfig.apolloHeightLimit)
        HudManager.removeHud(hud, delete = true)

        hud.make(Tree.tree("huds/${hud.id}"))
        hud.hidden = false
        assertTrue(PolyPlusConfig.apolloHeightLimit)
    }

    @Test
    fun `the option wins over the visibility stored in the HUD file`() {
        hud.make()
        ConfigManager.active().save(hud.tree)
        HudManager.removeHud(hud)
        ConfigManager.active().unregister("huds/${hud.id}")

        PolyPlusConfig.apolloHeightLimit = false
        hud.make()
        assertTrue(hud.hidden)
    }
}
