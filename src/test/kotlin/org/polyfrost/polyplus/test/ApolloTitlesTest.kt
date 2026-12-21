package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloTitles

class ApolloTitlesTest {
    @Test
    fun `title scale moves toward the interpolation scale`() {
        assertEquals(1f, ApolloTitles.scaleAt(0f, 0f, 0f, 100f))
        assertEquals(2f, ApolloTitles.scaleAt(2f, 5f, 0f, 100f))
        assertEquals(1.5f, ApolloTitles.scaleAt(1f, 3f, 0.1f, 5f), 1e-5f)
        assertEquals(3f, ApolloTitles.scaleAt(1f, 3f, 0.1f, 100f))
        assertEquals(1f, ApolloTitles.scaleAt(2f, 1f, 0.25f, 4f), 1e-5f)
        assertEquals(0.5f, ApolloTitles.scaleAt(2f, 0.5f, 1f, 50f))
        assertEquals(100f, ApolloTitles.scaleAt(1000f, 0f, 0f, 0f))
    }
}
