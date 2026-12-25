package org.polyfrost.polyplus.test

//? if >= 26.1 {
import net.minecraft.core.Holder
import net.minecraft.core.RegistryAccess
import net.minecraft.core.component.DataComponentInitializers
import net.minecraft.core.component.DataComponentMap
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.Items
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.polyfrost.gradle.test.TestBootstrap
import org.polyfrost.polyplus.client.lobby.LobbyRegistries

class LobbyComponentBindingTest {
    companion object {
        @JvmStatic
        @BeforeAll
        fun setupEnvironment() {
            TestBootstrap.run()
        }
    }

    private val context = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY)

    private fun initializers() = DataComponentInitializers().apply {
        add(BuiltInRegistries.ITEM.getResourceKey(Items.STONE).orElseThrow()) { _, _, _ -> throw IllegalStateException("missing mod data") }
        add(BuiltInRegistries.ITEM.getResourceKey(Items.DIRT).orElseThrow()) { components, _, _ -> components.set(DataComponents.MAX_STACK_SIZE, 7) }
    }

    @Test
    fun `the lobby still binds every item when one initializer fails`() {
        val bound = HashMap<Holder<*>, DataComponentMap>()
        LobbyRegistries.toleratingComponentFailures { initializers().build(context) }.forEach { pending ->
            pending.forEach { holder, components -> bound[holder] = components }
        }
        assertTrue(BuiltInRegistries.ITEM.wrapAsHolder(Items.STONE) in bound)
        assertEquals(7, bound[BuiltInRegistries.ITEM.wrapAsHolder(Items.DIRT)]?.get(DataComponents.MAX_STACK_SIZE))
    }

    @Test
    fun `initializer failures outside the lobby still propagate`() {
        assertThrows(IllegalStateException::class.java) { initializers().build(context) }
    }
}
//?}
