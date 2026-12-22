package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloTitles
import org.polyfrost.polyplus.server.apollo.Title

class ApolloTitlesTest {
    private fun line(fadeIn: Long, stay: Long, fadeOut: Long) = Title.Display(true, "", 1f, fadeIn, stay, fadeOut, 1f, 0f)

    @Test
    fun `title times are the sent milliseconds in ticks`() {
        assertEquals(Triple(5, 20, 5), ApolloTitles.times(line(250, 1000, 250)))
        assertEquals(Triple(0, 0, 0), ApolloTitles.times(line(0, 0, 0)))
        assertEquals(Triple(0, 1, 0), ApolloTitles.times(line(49, 99, 0)))
    }

    @Test
    fun `title scale steps toward the interpolation scale each tick`() {
        assertEquals(1.1f, ApolloTitles.step(1f, 3f, 0.1f), 1e-5f)
        assertEquals(0.5f, ApolloTitles.step(0.6f, 0.5f, 0.25f))
        assertEquals(0.2f, ApolloTitles.step(0.1f, 1f, 0.1f), 1e-5f)
        assertEquals(1f, ApolloTitles.step(0.95f, 1f, 0.1f))
        // no interpolation without a rate or target, or outside 0..1
        assertEquals(0.5f, ApolloTitles.step(0.5f, 1f, 0f))
        assertEquals(0.5f, ApolloTitles.step(0.5f, 0f, 0.1f))
        assertEquals(2f, ApolloTitles.step(2f, 3f, 0.1f))
        assertEquals(-1f, ApolloTitles.step(-1f, 1f, 0.1f))
    }
}
