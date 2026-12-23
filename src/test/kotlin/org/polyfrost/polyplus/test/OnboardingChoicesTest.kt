package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.MainMenuChoice
import org.polyfrost.polyplus.client.features.ClientImport
import org.polyfrost.polyplus.client.gui.onboarding.flow.ModReads
import org.polyfrost.polyplus.client.gui.onboarding.flow.OnboardingChoices
import org.polyfrost.polyplus.client.gui.onboarding.flow.ScreenPart
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTuning
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveTweak

class OnboardingChoicesTest {
    @Test
    fun `an import made after going back wins over the cards it answers`() {
        val choices = OnboardingChoices()
        choices.pick(LiveTweak.CAPES, false)
        choices.pick(LiveTweak.SPRINT, false)
        choices.pick(LiveTweak.FIRE, false)

        choices.startFrom(ClientImport.CardHints(toggleSprint = true, wavingCapes = true), reads(capes = true))

        assertTrue(choices.ours(LiveTweak.CAPES))
        assertFalse(choices.answered(LiveTweak.CAPES), "nothing left to write over the import")
        assertTrue(choices.ours(LiveTweak.SPRINT))
        assertFalse(choices.ours(LiveTweak.FIRE), "a card the import says nothing about keeps its answer")
    }

    @Test
    fun `an imported main menu replaces the one picked before`() {
        val choices = OnboardingChoices()
        val saved = choices.mainMenu()
        choices.pickMainMenu(MainMenuChoice.entries.first { it != saved })
        choices.answerFrom(ClientImport.CardHints(mainMenu = true))
        assertEquals(saved, choices.mainMenu())
    }

    @Test
    fun `an import that brings no answer keeps the ones given`() {
        val choices = OnboardingChoices()
        val picked = MainMenuChoice.entries.first { it != choices.mainMenu() }
        choices.pickMainMenu(picked)
        choices.pick(LiveTweak.CAPES, false)
        choices.pick(LiveTweak.SKIN_LAYERS, false)
        choices.startFrom(ClientImport.CardHints(toggleSprint = true), reads(capes = true))
        assertEquals(picked, choices.mainMenu())
        assertFalse(choices.ours(LiveTweak.CAPES))
        assertFalse(choices.ours(LiveTweak.SKIN_LAYERS))
    }

    @Test
    fun `going to vanilla and back keeps the menu picked`() {
        val choices = OnboardingChoices()
        MainMenuChoice.entries.filter { it != MainMenuChoice.VANILLA }.forEach { menu ->
            choices.pickMainMenu(menu)
            choices.pick(ScreenPart.MAIN_MENU, false)
            assertEquals(MainMenuChoice.VANILLA, choices.mainMenu())
            choices.pick(ScreenPart.MAIN_MENU, true)
            assertEquals(menu, choices.mainMenu())
        }
    }

    @Test
    fun `imported fullbright leaves dynamic lights alone without the mod for it`() {
        val choices = OnboardingChoices()
        choices.answerFrom(ClientImport.CardHints(fullbright = true))
        assertFalse(choices.skipped(LiveTweak.DYNAMIC_LIGHTS))
    }

    @Test
    fun `sliders stay with the cards answered before an import`() {
        val before = LiveTuning().apply {
            horseOpacity = 70f
            shieldHeight = -0.1f
        }
        val after = LiveTuning().also { it.keepFrom(before) { tweak -> tweak == LiveTweak.MOUNT } }
        assertEquals(70f, after.horseOpacity)
        assertEquals(LiveTuning().shieldHeight, after.shieldHeight)
    }

    private fun reads(capes: Boolean) = ModReads(null, null, null, null, capes, null, null, null)
}
