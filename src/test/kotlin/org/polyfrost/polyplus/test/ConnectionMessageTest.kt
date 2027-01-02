package org.polyfrost.polyplus.test

//? if > 1.8.9 {
import net.minecraft.network.chat.Component
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.connection.ConnectionRoutes
import org.polyfrost.polyplus.client.gui.screens.connection.TerrainCard

class ConnectionMessageTest {
    @Test
    fun `messages from other mods keep their own screen`() {
        assertFalse(ConnectionRoutes.replacesMessage(Component.literal("Switching mods. One moment.")))
        assertFalse(ConnectionRoutes.replacesMessage(Component.translatable("othermod.switching")))
    }

    @Test
    fun `world messages use our card`() {
        assertTrue(ConnectionRoutes.replacesMessage(Component.translatable("menu.savingLevel")))
        assertTrue(ConnectionRoutes.replacesMessage(TerrainCard.PREPARING))
    }
}
//?}
