package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.cosmetics.capes.CapeOrder
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider.BETTER_CLOAKS
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider.MOJANG
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider.POLYPLUS
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider.WYNNTILS

class CapeOrderTest {
    @Test
    fun `a new player gets the default order`() {
        assertEquals(listOf(POLYPLUS, BETTER_CLOAKS, WYNNTILS, MOJANG), CapeOrder.merge(""))
    }

    @Test
    fun `Better Cloaks goes above Minecraft in an order saved before it was added`() {
        assertEquals(
            listOf(POLYPLUS, BETTER_CLOAKS, MOJANG, WYNNTILS),
            CapeOrder.merge("polyplus,optifine,mojang,minecraftcapes,cosmetica,wynntils,other"),
        )
    }

    @Test
    fun `an order with Better Cloaks below Minecraft stays that way`() {
        assertEquals(listOf(POLYPLUS, MOJANG, BETTER_CLOAKS, WYNNTILS), CapeOrder.merge("polyplus,mojang,bettercloaks,wynntils"))
    }
}
