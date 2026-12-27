package org.polyfrost.polyplus.test

import net.minecraft.world.item.Items
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.gradle.test.TestBootstrap
import org.polyfrost.polyplus.client.apollo.ApolloHudRenderer
import org.polyfrost.polyplus.server.apollo.ApolloIcon

class ApolloItemTypeTest {
    companion object {
        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            TestBootstrap.run()
        }
    }

    private fun type(name: String) = ApolloHudRenderer.itemType(ApolloIcon.Item(name, 0, 0))

    @Test
    fun `material names and namespaced ids find the item`() {
        assertSame(Items.ENDER_PEARL, type("ENDER_PEARL"))
        assertSame(Items.ENDER_PEARL, type("minecraft:ender_pearl"))
    }

    @Test
    fun `unknown items and air have no type`() {
        assertNull(type("minecraft:not_an_item"))
        assertNull(type("AIR"))
    }
}
