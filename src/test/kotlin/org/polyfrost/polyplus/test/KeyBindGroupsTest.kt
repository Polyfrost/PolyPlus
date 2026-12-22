package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.settings.KeyBindRow
import org.polyfrost.polyplus.client.gui.screens.settings.groupKeyBinds
import org.polyfrost.polyplus.client.gui.screens.settings.matches

class KeyBindGroupsTest {
    private fun row(name: String, category: String, owner: String, vanilla: Boolean = false, key: String = "K") =
        KeyBindRow(
            id = name,
            name = name,
            key = key,
            keyId = "key.keyboard." + key.lowercase(),
            category = category,
            categoryId = category.lowercase(),
            owner = owner,
            vanilla = vanilla,
            order = 0,
            isDefault = true,
            unbound = false,
            conflicts = emptyList(),
            conflictText = null,
        )

    @Test
    fun `vanilla groups come first in a fixed order, then one group per mod`() {
        val groups = groupKeyBinds(
            listOf(
                row("Cull", "key.category.culling.main", "EntityCulling"),
                row("Waypoint", "Waypoints", "wWaypoints (Fabric)"),
                row("Misc", "Misc", "Minecraft", vanilla = true),
                row("Strange", "Strange", "Minecraft", vanilla = true),
                row("Zoom", "PolyZoom (OneConfig)", "OneConfig"),
                row("Beam", "Beams", "wWaypoints (Fabric)"),
                row("Jump", "Movement", "Minecraft", vanilla = true),
                row("Stray", "Misc", "Minecraft"),
            ),
        )
        assertEquals(
            listOf("Movement", "Misc", "Strange", "EntityCulling", "PolyZoom", "wWaypoints", "Other mods"),
            groups.map { it.title },
        )
        assertEquals(listOf("Waypoint", "Beam"), groups.single { it.title == "wWaypoints" }.rows.map { it.name })
    }

    @Test
    fun `search covers names, keys and mods`() {
        val zoom = row("Zoom in", "PolyZoom (OneConfig)", "OneConfig", key = "Left Control")
        assertTrue(listOf("", "zoom", "control", "polyzoom", "key: left", "category:poly").all(zoom::matches))
        assertFalse(listOf("sprint", "key:zoom", "name:control").any(zoom::matches))
        assertTrue(row("Stray", "Misc", "Minecraft").matches("other mods"))
        assertFalse(row("Jump", "Movement", "Minecraft", vanilla = true).matches("other mods"))
    }

    @Test
    fun `one letter finds the key and not words that contain it`() {
        assertTrue(row("Inventory", "Inventory", "Minecraft", key = "E").matches("e"))
        assertFalse(row("Sneak", "Movement", "Minecraft", key = "C").matches("e"))
        assertFalse(row("Sneak", "Movement", "Minecraft", key = "Left Shift").matches("key:s"))
    }

    @Test
    fun `one letter finds chords that use the key`() {
        val socials = row("Socials", "PolyPlus (OneConfig)", "OneConfig", key = "Shift + K")
        assertTrue(socials.matches("key:k"))
        assertTrue(socials.matches("k"))
        assertFalse(socials.matches("key:j"))
        // AZERTY: the physical Q key prints A, and search goes by what is printed.
        val strafe = row("Strafe Left", "Movement", "Minecraft", key = "A").let {
            KeyBindRow(it.id, it.name, it.key, "key.keyboard.q", it.category, it.categoryId, it.owner, it.vanilla, it.order, it.isDefault, it.unbound, it.conflicts, it.conflictText)
        }
        assertTrue(strafe.matches("key:a"))
        assertFalse(strafe.matches("key:q"))
    }
}
