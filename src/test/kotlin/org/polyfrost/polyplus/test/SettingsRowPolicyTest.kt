package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.gui.screens.settings.SectionsPolicy
import org.polyfrost.polyplus.client.gui.screens.settings.SettingKind
import org.polyfrost.polyplus.client.gui.screens.settings.SettingReset
import org.polyfrost.polyplus.client.gui.screens.settings.SettingRow
import org.polyfrost.polyplus.client.gui.screens.settings.SettingSection

class SettingsRowPolicyTest {
    private val calls = mutableListOf<String>()

    private fun sections(option: String, on: Boolean = true) = listOf(
        SettingSection(
            "Display",
            listOf(
                SettingRow("vsync", "VSync", null, SettingKind.Toggle(on) { calls += "$option set $it" }, reset = SettingReset(false) { calls += "$option reset" }),
                SettingRow("quality", "Quality", null, SettingKind.Choice(listOf("Low", "High"), 0) { calls += "$option select $it" }),
            ),
        ),
    )

    private fun use(sections: List<SettingSection>) {
        val (toggle, choice) = sections.single().rows
        (toggle.kind as SettingKind.Toggle).set(false)
        toggle.reset?.apply()
        (choice.kind as SettingKind.Choice).select(1)
    }

    @Test
    fun `a shown row acts on the newest option that looks the same`() {
        val shown = sections("old")
        val redrawn = sections("redrawn")
        val polled = sections("polled")
        assertTrue(SectionsPolicy.equivalent(shown, redrawn))
        SectionsPolicy.follow(shown, redrawn)
        SectionsPolicy.follow(redrawn, polled)
        use(shown)
        assertEquals(listOf("polled set false", "polled reset", "polled select 1"), calls)
    }

    @Test
    fun `a row whose value changed is not the same`() {
        assertFalse(SectionsPolicy.equivalent(sections("a"), sections("a", on = false)))
    }
}
