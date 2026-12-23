package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloTransferConsent

class ApolloTransferConsentTest {
    @Test
    fun `consent records are looked up on the target and its parent domains`() {
        assertEquals(listOf("lobby.eu.example.net", "eu.example.net", "example.net"), ApolloTransferConsent.queryNames("Lobby.EU.example.net:25566"))
        assertEquals(listOf("example.net"), ApolloTransferConsent.queryNames("example.net."))
        assertEquals(emptyList<String>(), ApolloTransferConsent.queryNames("127.0.0.1:25565"))
        assertEquals(emptyList<String>(), ApolloTransferConsent.queryNames("localhost"))
        assertNull(ApolloTransferConsent.host("[::1]:25565"))
        assertEquals("play.example.com", ApolloTransferConsent.host("arena@Play.Example.com:25566?region=eu"))
    }

    @Test
    fun `txt records parse into a whitelist`() {
        val records = listOf(
            "\"mc_transfer_accept_from=hub.example.org, *.example.com\"",
            // long TXT values arrive split into quoted chunks
            "\"MC_TRANSFER_ACCEPT_FROM=play.\" \"other.net.\"",
            "\"v=spf1 -all\"",
            "\"mc_transfer_accept_from=\"",
        )
        assertEquals(listOf("hub.example.org", "*.example.com", "play.other.net"), ApolloTransferConsent.whitelist(records))
    }

    @Test
    fun `whitelist matches exact hosts and subdomain wildcards`() {
        val whitelist = listOf("hub.example.org", "*.example.com")
        assertTrue(ApolloTransferConsent.allows(whitelist, "hub.example.org"))
        assertTrue(ApolloTransferConsent.allows(whitelist, "eu.lobby.example.com"))
        assertFalse(ApolloTransferConsent.allows(whitelist, "example.com"))
        assertFalse(ApolloTransferConsent.allows(whitelist, "badexample.com"))
        assertFalse(ApolloTransferConsent.allows(whitelist, "evil.hub.example.org"))
    }
}
