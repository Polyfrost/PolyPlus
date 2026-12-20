package org.polyfrost.polyplus.test

//? if >= 26.1 {
import net.minecraft.SharedConstants
import net.minecraft.core.Holder
import net.minecraft.core.RegistryAccess
import net.minecraft.core.component.DataComponentInitializers
import net.minecraft.core.component.DataComponentMap
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.server.Bootstrap
import net.minecraft.world.item.Items
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.lobby.LobbyRegistries

class LobbyComponentBindingTest {
    companion object {
        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    private val context = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)

    private fun initializers() = DataComponentInitializers().apply {
        add(Items.STONE.builtInRegistryHolder().key()) { _, _, _ -> throw IllegalStateException("missing mod data") }
        add(Items.DIRT.builtInRegistryHolder().key()) { components, _, _ -> components.set(DataComponents.MAX_STACK_SIZE, 7) }
    }

    @Test
    fun `the lobby still binds every item when one initializer fails`() {
        val bound = HashMap<Holder<*>, DataComponentMap>()
        LobbyRegistries.toleratingComponentFailures { initializers().build(context) }.forEach { pending ->
            pending.forEach { holder, components -> bound[holder] = components }
        }
        assertTrue(Items.STONE.builtInRegistryHolder() in bound)
        assertEquals(7, bound[Items.DIRT.builtInRegistryHolder()]?.get(DataComponents.MAX_STACK_SIZE))
    }

    @Test
    fun `initializer failures outside the lobby still propagate`() {
        assertThrows(IllegalStateException::class.java) { initializers().build(context) }
    }
}
//?}
