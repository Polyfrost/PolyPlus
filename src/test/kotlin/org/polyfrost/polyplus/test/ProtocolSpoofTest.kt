package org.polyfrost.polyplus.test

//? if >= 26.4 {
/*import net.minecraft.SharedConstants
import net.minecraft.client.multiplayer.ServerData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.network.ProtocolSpoof

class ProtocolSpoofTest {
    companion object {
        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            SharedConstants.tryDetectVersion()
        }
    }

    private fun pinged(protocol: Int, type: ServerData.Type = ServerData.Type.OTHER) =
        ServerData("Server", "example.com", type).also { it.protocol = protocol }

    @Test
    fun `a 26_4_1 client sends the 26_4 protocol to servers that pinged as 26_4`() {
        assertEquals(778, ProtocolSpoof.protocolFor(pinged(778), 779))
    }

    @Test
    fun `realms keep the real protocol`() {
        assertEquals(779, ProtocolSpoof.protocolFor(pinged(778, ServerData.Type.REALM), 779))
    }

    @Test
    fun `only 26_4_1 to 26_4 is spoofed`() {
        assertEquals(779, ProtocolSpoof.protocolFor(pinged(777), 779))
        assertEquals(780, ProtocolSpoof.protocolFor(pinged(778), 780))
    }
}
*///?}
