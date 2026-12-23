package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.apollo.ApolloCrystals
import org.polyfrost.polyplus.client.apollo.ApolloHeightLimits
import org.polyfrost.polyplus.client.apollo.ApolloWorld
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.HeightLimit

class ApolloRulesParityTest {
    @Test
    fun `crystal optimizer only breaks a crystal the hit can damage`() {
        // no weakness: always
        assertTrue(ApolloCrystals.damages(null, null, 1.0, 0.0))
        // weakness I with a bare hand (1 base - 4) does nothing
        assertFalse(ApolloCrystals.damages(0, null, 1.0, 0.0))
        // weakness I with a diamond sword's +6 does
        assertTrue(ApolloCrystals.damages(0, null, 1.0, 6.0))
        // strength I (+3) outweighs weakness I (-4) only with something more than the bare hand
        assertFalse(ApolloCrystals.damages(0, 0, 0.0, 1.0))
        assertTrue(ApolloCrystals.damages(0, 0, 1.0, 0.5))
        // an attack damage attribute above weakness + 5 skips the item check
        assertTrue(ApolloCrystals.damages(0, null, 9.5, -100.0))
        assertFalse(ApolloCrystals.damages(0, null, 9.0, -100.0))
    }

    @Test
    fun `a height limit only shows in the world it was set for`() {
        ApolloHeightLimits.initialize()
        ApolloFeatures.reset()
        try {
            ApolloFeatures.handle(HeightLimit.Override("world", 200, ""))
            ApolloWorld.current = ""
            assertNull(ApolloHeightLimits.current())
            ApolloWorld.current = "world"
            assertEquals(200, ApolloHeightLimits.current()?.limit)
        } finally {
            ApolloWorld.current = ""
            ApolloFeatures.reset()
        }
    }
}
