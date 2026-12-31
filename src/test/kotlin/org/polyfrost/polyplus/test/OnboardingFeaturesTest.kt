package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.polyfrost.polyplus.client.features.OnboardingFeatures
import org.polyfrost.polyplus.client.features.OnboardingFeatures.id
import org.polyfrost.polyplus.client.gui.betterGrassPreviewPath
import org.polyfrost.polyplus.client.gui.gammaPreviewPaths
import org.polyfrost.polyplus.client.gui.modGuidePaths

class OnboardingFeaturesTest {
    private val everyCard = OnboardingFeatures.ModCard.entries.toList()

    private fun ids(cards: Collection<OnboardingFeatures.ModCard>) = cards.map { it.id }.toSet()

    private fun newModCards(available: List<OnboardingFeatures.ModCard>, answered: Set<String>) =
        OnboardingFeatures.newModCards(available, answered)

    private fun afterRun(available: List<OnboardingFeatures.ModCard>, before: Set<String> = emptySet()) =
        OnboardingFeatures.answeredAfterRun(before, available)

    @Test
    fun `an existing user keeps exactly the cards they were still owed`() {
        assertEquals(
            listOf(
                OnboardingFeatures.ModCard.GRASS,
                OnboardingFeatures.ModCard.CAPES,
                OnboardingFeatures.ModCard.SKIN_LAYERS,
                OnboardingFeatures.ModCard.GAMMA,
                OnboardingFeatures.ModCard.BLOCK_HIGHLIGHT,
                OnboardingFeatures.ModCard.DYNAMIC_LIGHTS,
            ),
            newModCards(everyCard, OnboardingFeatures.answered(emptyList(), legacyVersion = 1)),
        )
        assertEquals(
            listOf(OnboardingFeatures.ModCard.GAMMA),
            newModCards(everyCard, OnboardingFeatures.answered(emptyList(), legacyVersion = 6)),
        )
    }

    @Test
    fun `a new user has answered nothing`() {
        assertTrue(OnboardingFeatures.answered(emptyList(), legacyVersion = 0).isEmpty())
    }

    @Test
    fun `saved answers add to the legacy ones`() {
        assertEquals(
            listOf(OnboardingFeatures.ModCard.GAMMA),
            newModCards(everyCard, OnboardingFeatures.answered(ids(everyCard - OnboardingFeatures.ModCard.GAMMA), legacyVersion = 0)),
        )
        assertEquals(
            emptyList<OnboardingFeatures.ModCard>(),
            newModCards(everyCard, OnboardingFeatures.answered(listOf(OnboardingFeatures.ModCard.GAMMA.id), legacyVersion = 6)),
        )
    }

    @Test
    fun `a run only answers the cards whose mods were there`() {
        val missing = listOf(OnboardingFeatures.ModCard.MOUNT, OnboardingFeatures.ModCard.GAMMA)

        val answered = afterRun(available = everyCard - missing.toSet())

        assertEquals(missing, newModCards(everyCard, answered))
        assertTrue(newModCards(everyCard, afterRun(everyCard, answered)).isEmpty())
    }

    @Test
    fun `a card answered at an older revision is offered again`() {
        val card = OnboardingFeatures.ModCard.BLOCK_HIGHLIGHT
        val answered = ids(everyCard - card) + "${card.name}@${card.introducedIn - 1}"

        assertEquals(listOf(card), newModCards(everyCard, answered))
    }

    @Test
    fun `an offered card settles unless the user moved it`() {
        val card = OnboardingFeatures.ModCard.CAPES

        assertFalse(settledAfterRun(card, offered = everyCard, available = everyCard, touched = setOf(card)))
        assertTrue(settledAfterRun(card, offered = everyCard, available = everyCard, touched = emptySet()))
    }

    @Test
    fun `a card whose mod is absent was never asked`() {
        val card = OnboardingFeatures.ModCard.CAPES

        listOf(false, true).forEach { current ->
            assertTrue(
                settledAfterRun(card, offered = emptyList(), available = everyCard - card, current = current),
                "current=$current",
            )
        }
    }

    @Test
    fun `a present card this run did not offer keeps its outstanding choice`() {
        val card = OnboardingFeatures.ModCard.CAPES

        assertFalse(settledAfterRun(card, offered = everyCard - card, available = everyCard, current = false))
        assertTrue(settledAfterRun(card, offered = everyCard - card, available = everyCard, current = true))
    }

    @Test
    fun `a card too broken to render on the run that introduces it is not left armed`() {
        val card = OnboardingFeatures.ModCard.CAPES

        assertTrue(
            settledAfterRun(
                card,
                offered = everyCard - card,
                available = everyCard,
                current = false,
                answered = false,
            ),
        )
    }

    private fun settledAfterRun(
        card: OnboardingFeatures.ModCard,
        offered: List<OnboardingFeatures.ModCard>,
        available: List<OnboardingFeatures.ModCard>,
        touched: Set<OnboardingFeatures.ModCard> = emptySet(),
        current: Boolean = false,
        answered: Boolean = true,
    ) = OnboardingFeatures.settledAfterRun(card, offered, available, touched, current, answered)

    @Test
    fun `every better grass preview path resolves`() {
        OnboardingFeatures.BETTER_GRASS_MODES.forEach { mode ->
            val path = betterGrassPreviewPath(mode)
            assertNotNull(javaClass.classLoader.getResource(path), path)
        }
    }

    @Test
    fun `every mod guide screenshot resolves`() {
        modGuidePaths.forEach { path ->
            assertNotNull(javaClass.classLoader.getResource(path), path)
        }
    }

    @Test
    fun `a guide is owed once, for a mod that is off its default and already onboarded`() {
        val card = OnboardingFeatures.ModCard.MOUNT

        assertTrue(guideNeeded(card))
        assertFalse(guideNeeded(card, movedFromDefault = false), "nothing was changed")
        assertFalse(guideNeeded(card, shown = OnboardingFeatures.guideFlag(card)), "shown twice")
        assertFalse(guideNeeded(card, available = false), "the mod is gone")
        assertFalse(guideNeeded(card, answered = false), "the card is still ahead of them")
    }

    @Test
    fun `every guided card claims its own bit and no other`() {
        val flags = OnboardingFeatures.guidedCards.map(OnboardingFeatures::guideFlag)

        assertEquals(flags.distinct(), flags)
        assertTrue(flags.all { it != 0 && it and (it - 1) == 0 }, "flags are $flags")
        (OnboardingFeatures.ModCard.entries - OnboardingFeatures.guidedCards.toSet()).forEach { card ->
            assertEquals(0, OnboardingFeatures.guideFlag(card), card.name)
        }
    }

    private fun guideNeeded(
        card: OnboardingFeatures.ModCard,
        shown: Int = 0,
        answered: Boolean = true,
        available: Boolean = true,
        movedFromDefault: Boolean = true,
    ) = OnboardingFeatures.guideNeeded(card, shown, answered, available, movedFromDefault)

    @Test
    fun `both fullbright preview frames resolve`() {
        gammaPreviewPaths.forEach { path ->
            assertNotNull(javaClass.classLoader.getResource(path), path)
        }
    }

    @Test
    fun `an option is only offered when it is there and writable`() {
        val config = ModernOverlayConfig::class.java.name
        assertTrue(OnboardingFeatures.hasFloatingField(config, "fireOverlayHeight"))
        assertFalse(OnboardingFeatures.hasFloatingField(config, "saved"))
        assertFalse(OnboardingFeatures.hasFloatingField(config, "noSuchOption"))
        assertFalse(OnboardingFeatures.hasFloatingField("no.such.Config", "fireOverlayHeight"))
    }

    @Test
    fun `the wavey capes toggle only writes what on and off actually mean`() {
        assertEquals("VANILLA", OnboardingFeatures.waveyCapeMovementWrite(false, "DUNGEONS"))
        assertEquals("VANILLA", OnboardingFeatures.waveyCapeMovementWrite(false, "VANILLA"))

        assertEquals("BASIC_SIMULATION_3D", OnboardingFeatures.waveyCapeMovementWrite(true, "VANILLA"))
        assertNull(OnboardingFeatures.waveyCapeMovementWrite(true, "DUNGEONS"))
        assertNull(OnboardingFeatures.waveyCapeMovementWrite(true, "BASIC_SIMULATION"))
    }

    @Test
    fun `overlay tweaks legacy config handler remains supported`() {
        LegacyOverlayHandler.saved = false

        val (instance, save) = OnboardingFeatures.configAccess(LegacyOverlayConfig::class.java)

        assertSame(LegacyOverlayHandler.instance, instance)
        save()
        assertTrue(LegacyOverlayHandler.saved)
    }

    @Test
    fun `overlay tweaks modern static instance and float fields are supported`() {
        ModernOverlayConfig.saved = false
        ModernOverlayConfig.fireOverlayHeight = 0f

        val (instance, save) = OnboardingFeatures.configAccess(ModernOverlayConfig::class.java)
        OnboardingFeatures.writeFloatingField(instance, "fireOverlayHeight", -0.25)

        assertSame(ModernOverlayConfig.INSTANCE, instance)
        assertEquals(-0.25, OnboardingFeatures.readFloatingField(instance, "fireOverlayHeight"), 0.0001)
        save()
        assertTrue(ModernOverlayConfig.saved)
    }

    @Test
    fun `skipped motion blur choice counts as applied without touching PolyBlur`() {
        assertTrue(OnboardingFeatures.applyMotionBlur(OnboardingFeatures.MOTION_BLUR_KEEP, 3))
        assertFalse(OnboardingFeatures.applyMotionBlur(OnboardingFeatures.MOTION_BLUR_UNSET, 3))
    }
}

class LegacyOverlayConfig {
    companion object {
        @JvmField
        val CONFIG = LegacyOverlayHandler
    }
}

object LegacyOverlayHandler {
    @JvmField
    val instance = LegacyOverlayConfig()

    @JvmField
    var saved = false

    @JvmStatic
    fun instance(): LegacyOverlayConfig = instance

    @JvmStatic
    fun save() {
        saved = true
    }
}

class ModernOverlayConfig {
    fun save() {
        saved = true
    }

    companion object {
        @JvmField
        val INSTANCE = ModernOverlayConfig()

        @JvmField
        var fireOverlayHeight = 0f

        @JvmField
        var saved = false
    }
}
