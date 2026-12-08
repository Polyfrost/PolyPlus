package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.LobbyGlass
import java.nio.ByteBuffer

class LobbyGlassTest {
    @Test
    fun `onboarding frost strength applies only to the preview panel`() {
        val previewKey = Any()
        val regularKey = Any()
        val preview = LobbyGlass.Panel(0.25f, 0.5f, 0.2f, 0.3f, 0.02f)
        val regular = LobbyGlass.Panel(0.75f, 0.5f, 0.2f, 0.3f, 0.04f)
        var strength = 0.3f
        val target = ByteBuffer.allocate(LobbyGlass.BLOCK_BYTES)

        try {
            LobbyGlass.putFloating(regularKey, regular)
            LobbyGlass.putOnboarding(previewKey, preview) { strength }
            LobbyGlass.write(target)

            assertEquals(LobbyGlass.BLOCK_BYTES, target.position())
            assertEquals(2f, target.getFloat(8))
            assertEquals(0.3f, target.getFloat(12))
            assertEquals(preview.centerX, target.getFloat(16))
            assertEquals(regular.centerX, target.getFloat(32))
            assertEquals(preview.radius, target.getFloat(208))
            assertEquals(regular.radius, target.getFloat(212))

            strength = 0.8f
            target.clear()
            LobbyGlass.write(target)
            assertEquals(0.8f, target.getFloat(12))

            LobbyGlass.remove(previewKey)
            target.clear()
            LobbyGlass.write(target)
            assertEquals(1f, target.getFloat(8))
            assertEquals(1f, target.getFloat(12))
            assertEquals(regular.centerX, target.getFloat(16))
            assertEquals(regular.radius, target.getFloat(208))
        } finally {
            LobbyGlass.remove(previewKey)
            LobbyGlass.remove(regularKey)
        }
    }
}
