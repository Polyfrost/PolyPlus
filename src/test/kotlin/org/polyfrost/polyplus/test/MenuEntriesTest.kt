package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.MenuEntrySpec
import org.polyfrost.polyplus.client.gui.parseMenuEntries

class MenuEntriesTest {

    private val full = mapOf(
        "id" to "demo:bundles",
        "tooltip" to "Bundles",
        "icon" to "assets/demo/icon.svg",
        "screen" to "demo.Screens",
        "badge" to "demo.Badge",
    )

    @Test
    fun `a full entry is read with its optional hooks`() {
        assertEquals(
            listOf(MenuEntrySpec("demo", "demo:bundles", "Bundles", "assets/demo/icon.svg", "demo.Screens", "demo.Badge", null)),
            parseMenuEntries("demo", listOf(full), HashSet()),
        )
    }

    @Test
    fun `entries missing a required field are dropped`() {
        val reasons = ArrayList<String>()
        val parsed = parseMenuEntries("demo", listOf(full - "icon", full - "screen", full + ("tooltip" to " ")), HashSet(), reasons::add)
        assertEquals(emptyList<MenuEntrySpec>(), parsed)
        assertEquals(3, reasons.size)
    }

    @Test
    fun `ids must sit in the declaring mod's namespace`() {
        val ids = listOf("other:bundles", "bundles", "demo:", "demo:ok").map { full + ("id" to it) }
        assertEquals(listOf("demo:ok"), parseMenuEntries("demo", ids, HashSet()).map { it.id })
    }

    @Test
    fun `a taken id is dropped`() {
        val taken = HashSet<String>()
        assertEquals(1, parseMenuEntries("demo", listOf(full), taken).size)
        assertEquals(0, parseMenuEntries("demo", listOf(full + ("tooltip" to "Again")), taken).size)
    }
}
