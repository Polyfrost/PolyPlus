package org.polyfrost.polyplus.test

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.polyfrost.gradle.test.TestBootstrap
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.polyplus.client.apollo.ApolloHud
import org.polyfrost.polyplus.client.apollo.ApolloHudElements
import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloIcon
import org.polyfrost.polyplus.server.apollo.Cooldown
import org.polyfrost.polyplus.server.apollo.Stopwatch

//? if >= 26.1 {
import net.minecraft.core.component.DataComponentMap
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.world.item.Items
//?}

@OptIn(ExperimentalOneConfigUiApi::class)
class ApolloHudTest {
    companion object {
        init {
            TestBootstrap.run()
            // item stacks need bound components, which the game only binds when a world loads
            //? if >= 26.1 {
            BuiltInRegistries.ITEM.listElements()
                .filter { it.value() == Items.ENDER_PEARL || it.value() == Items.GOLDEN_APPLE }
                .forEach { it.bindComponents(DataComponentMap.EMPTY) }
            //?}
            ApolloHud.initialize()
        }
    }

    private var now = 0L

    @BeforeEach
    fun reset() {
        now = 0L
        ApolloHud.clock = { now }
        ApolloFeatures.reset()
    }

    private fun stopwatch(id: String, name: String = id) = Stopwatch.AddStopwatch(id, name, false, false, false, null, null, null)

    private fun timer(id: String, ms: Long, loop: Boolean = false) =
        Stopwatch.AddTimer(id, id, ms, loop, false, false, false, null, null, null, null)

    private fun clock(timer: Boolean, id: String) = ApolloHud.clocks().single { it.timer == timer && it.id == id }

    private fun control(timer: Boolean, id: String, op: Stopwatch.Op) =
        ApolloFeatures.handle(Stopwatch.Control(if (timer) Stopwatch.Target.TIMER else Stopwatch.Target.STOPWATCH, id, op))

    @Test
    fun `cooldown text matches Lunar Client`() {
        assertEquals("9.5s", ApolloHud.cooldownText(9_499))
        assertEquals("10.0s", ApolloHud.cooldownText(10_000))
        assertEquals("60.0s", ApolloHud.cooldownText(59_960))
        assertEquals("1m59s", ApolloHud.cooldownText(119_999))
        assertEquals("2h5m", ApolloHud.cooldownText(7_500_000))
        assertEquals("1d3h", ApolloHud.cooldownText(97_200_000))
    }

    @Test
    fun `cooldowns need an icon with a valid location`() {
        ApolloFeatures.handle(Cooldown.Display("none", 5000, null, null))
        ApolloFeatures.handle(Cooldown.Display("bad", 5000, ApolloIcon.Resource("Bad Path!", 0f, 0f), null))
        ApolloFeatures.handle(Cooldown.Display("ok", 5000, ApolloIcon.Resource("lunar:icons/pearl.png", 0f, 0f), null))
        assertEquals(setOf("ok"), ApolloHud.cooldowns().map { it.name }.toSet())
    }

    @Test
    fun `timer length is whole seconds from 1 second to 23 59 59`() {
        assertEquals(1000, ApolloHud.timerMs(0))
        assertEquals(1000, ApolloHud.timerMs(1_999))
        assertEquals(86_399_000, ApolloHud.timerMs(86_399_999))
        assertEquals(82_861_000, ApolloHud.timerMs(90_061_000))
    }

    @Test
    fun `clock text matches Lunar Client`() {
        assertEquals("1:02:03", ApolloHud.format(3_723_000, null))
        assertEquals("0:00:05", ApolloHud.format(5_000, null))
        assertEquals("1:00:00", ApolloHud.format(90_000_000, null))
        assertEquals("02:05", ApolloHud.format(125_000, "mm:ss"))
        assertEquals("Format Error", ApolloHud.format(1_000, "'ss"))
    }

    @Test
    fun `adding an existing id keeps the first one`() {
        ApolloFeatures.handle(stopwatch("a", "First"))
        ApolloFeatures.handle(stopwatch("a", "Second"))
        assertEquals("First", clock(false, "a").name)
    }

    @Test
    fun `reset stops a stopwatch at zero and a timer at its full length`() {
        ApolloFeatures.handle(stopwatch("s"))
        ApolloFeatures.handle(timer("t", 10_000))
        control(false, "s", Stopwatch.Op.START)
        control(true, "t", Stopwatch.Op.START)
        now = 4_000
        control(false, "s", Stopwatch.Op.RESET)
        control(true, "t", Stopwatch.Op.RESET)
        now = 6_000
        assertEquals(false, clock(false, "s").running)
        assertEquals(0, clock(false, "s").shown(now))
        assertEquals(false, clock(true, "t").running)
        assertEquals(10_000, clock(true, "t").shown(now))
    }

    @Test
    fun `an empty id controls Lunar's server stopwatch`() {
        control(false, "", Stopwatch.Op.START)
        val legacy = clock(false, "STOPWATCH_APOLLO")
        assertEquals("Server Stopwatch", legacy.name)
        assertEquals(true, legacy.resetOnStart)
        assertEquals(true, legacy.running)
    }

    @Test
    fun `an ended timer stops at full length or starts over when looping`() {
        val ended = ArrayList<String>()
        ApolloHud.onTimerEnd = { ended += it.id }
        ApolloFeatures.handle(timer("once", 2_000))
        ApolloFeatures.handle(timer("loop", 2_000, loop = true))
        control(true, "once", Stopwatch.Op.START)
        control(true, "loop", Stopwatch.Op.START)
        now = 2_500
        ApolloHud.tick()
        assertEquals(setOf("once", "loop"), ended.toSet())
        assertEquals(false, clock(true, "once").running)
        assertEquals(2_000, clock(true, "once").shown(now))
        assertEquals(true, clock(true, "loop").running)
        assertEquals(2_000, clock(true, "loop").shown(now))
        ApolloHud.onTimerEnd = {}
    }

    @Test
    fun `cooldown bar fades from the start to the end colour`() {
        val style = Cooldown.Style(0xFF0000, 0x00FF00, null, null)
        assertEquals(0xFFFF0000.toInt(), ApolloHud.barColor(style, 1f))
        assertEquals(0xFF00FF00.toInt(), ApolloHud.barColor(style, 0f))
        assertEquals(0xFFFF0000.toInt(), ApolloHud.barColor(Cooldown.Style(0xFF0000, null, null, null), 0f))
        assertEquals(-1, ApolloHud.barColor(null, 0.5f))
    }

    @Test
    fun `formatting codes split into coloured runs`() {
        val runs = ApolloHudElements.legacyRuns("§cRed §lbold§rplain")
        assertEquals(listOf("Red ", "bold", "plain"), runs.map { it.text })
        assertEquals(listOf(false, true, false), runs.map { it.bold })
        assertEquals(0xFFFF5555.toInt(), runs[0].color?.argb)
        assertEquals(0xFFFF5555.toInt(), runs[1].color?.argb)
        assertEquals(null, runs[2].color)
        assertEquals(listOf("no codes"), ApolloHudElements.legacyRuns("no codes").map { it.text })
    }

    @Test
    fun `cooldown time in ticks is a whole number`() {
        assertEquals("9.0s", ApolloHud.cooldownText(9_000))
        assertEquals("180t", ApolloHud.cooldownText(9_000, ticks = true))
        assertEquals("1t", ApolloHud.cooldownText(1, ticks = true))
        assertEquals("0t", ApolloHud.cooldownText(0, ticks = true))
        assertEquals("2400t", ApolloHud.cooldownText(120_000, ticks = true))
    }

    @Test
    fun `cooldowns keep the registry id of their item`() {
        ApolloFeatures.handle(Cooldown.Display("material", 5000, ApolloIcon.Item("ENDER_PEARL", 0, 0), null))
        ApolloFeatures.handle(Cooldown.Display("id", 5000, ApolloIcon.Item("minecraft:golden_apple", 0, 0), null))
        ApolloFeatures.handle(Cooldown.Display("texture", 5000, ApolloIcon.Resource("lunar:icons/pearl.png", 0f, 0f), null))
        ApolloFeatures.handle(Cooldown.Display("unknown", 5000, ApolloIcon.Item("minecraft:not_an_item", 0, 0), null))
        assertEquals(
            mapOf("material" to "minecraft:ender_pearl", "id" to "minecraft:golden_apple", "texture" to null),
            ApolloHud.cooldowns().associate { it.name to it.itemId },
        )
    }
}
