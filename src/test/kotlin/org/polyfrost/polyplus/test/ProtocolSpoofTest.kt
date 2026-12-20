package org.polyfrost.polyplus.test

//? if >= 26.4 {
import net.minecraft.SharedConstants
import net.minecraft.client.multiplayer.ServerData
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.network.ProtocolSpoof
import java.net.ConnectException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.function.BiConsumer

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

    private fun pongs(server: ServerData, pingAgain: BiConsumer<ServerData, Runnable>): Boolean {
        val pong = CountDownLatch(1)
        ProtocolSpoof.probeBeforePong(server, 779, pong::countDown, pingAgain).run()
        return pong.await(5, TimeUnit.SECONDS)
    }

    @Test
    fun `servers that answer a 26_4_1 ping with another version get pinged again as 26_4`() {
        val server = pinged(774)
        var sent = 0
        assertTrue(pongs(server) { probe, onPong ->
            sent = ProtocolSpoof.protocolFor(probe, 779)
            probe.protocol = 778
            onPong.run()
        })
        assertEquals(778, sent)
        assertEquals(778, server.protocol)
    }

    @Test
    fun `a failed 26_4 ping leaves the server as it was`() {
        val server = pinged(774)
        assertTrue(pongs(server) { _, _ -> throw ConnectException() })
        assertEquals(774, server.protocol)
    }

    @Test
    fun `servers that answer with 26_4_1 or 26_4 are not pinged again`() {
        assertTrue(pongs(pinged(779)) { _, _ -> fail("pinged again") })
        assertTrue(pongs(pinged(778)) { _, _ -> fail("pinged again") })
    }
}
//?}
