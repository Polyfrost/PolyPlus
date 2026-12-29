package org.polyfrost.polyplus.test

import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.int
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.polyfrost.polyplus.server.Binding
import org.polyfrost.polyplus.server.OptionValue
import org.polyfrost.polyplus.server.OverrideManager
import org.polyfrost.polyplus.server.OverrideSource
import java.nio.file.Files
import java.nio.file.Path

class OverrideManagerTest {
    private class FakeBinding(override val key: String, override val target: String, var value: Int) : Binding {
        override val mod = "test"
        override val type = "number"
        var lockState = false
        var journalSeenOnApply: String? = null
        var journal: Path? = null

        override fun snapshot(): JsonElement = JsonPrimitive(value)
        override fun apply(value: OptionValue): Boolean {
            journalSeenOnApply = journal?.let { if (Files.exists(it)) Files.readString(it) else null }
            this.value = (value as? OptionValue.IntV)?.value ?: return false
            return true
        }
        override fun restore(snapshot: JsonElement) {
            value = (snapshot as JsonPrimitive).int
        }
        override fun setLocked(locked: Boolean) {
            lockState = locked
        }
    }

    @Test
    fun `journal is written before the first override and cleared on reset`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        val binding = FakeBinding("fov.default-fov", "t:fov", 70).also { it.journal = journal }
        val manager = OverrideManager(journal) { if (it == binding.key) listOf(binding) else emptyList() }

        manager.set(OverrideSource.ONECLIENT, binding.key, OptionValue.IntV(90))
        assertTrue(binding.journalSeenOnApply!!.contains("70"))
        assertEquals(90, binding.value)
        assertTrue(binding.lockState)

        manager.set(OverrideSource.ONECLIENT, binding.key, OptionValue.IntV(100))
        assertEquals(100, binding.value)
        assertTrue(Files.readString(journal).contains("70"))

        manager.reset(OverrideSource.ONECLIENT, binding.key)
        assertEquals(70, binding.value)
        assertFalse(binding.lockState)
        assertFalse(Files.exists(journal))
    }

    @Test
    fun `crash leaves the journal and the next launch restores the user's value`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        val before = FakeBinding("fov.default-fov", "t:fov", 70)
        OverrideManager(journal) { listOf(before) }.set(OverrideSource.ONECLIENT, before.key, OptionValue.IntV(90))
        assertEquals(90, before.value)

        val afterCrash = FakeBinding("fov.default-fov", "t:fov", 90)
        val manager = OverrideManager(journal) { listOf(afterCrash) }
        manager.loadJournal()
        assertEquals(setOf("t:fov"), manager.pendingTargets())
        manager.replay("t:fov", afterCrash::restore)
        assertEquals(90, afterCrash.value)
        manager.onGameStarted()
        assertEquals(70, afterCrash.value)
        assertTrue(manager.pendingTargets().isEmpty())
        assertFalse(Files.exists(journal))
    }

    @Test
    fun `override before replay keeps the journaled value as the original`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        OverrideManager(journal) { listOf(FakeBinding("k", "t", 70)) }.set(OverrideSource.ONECLIENT, "k", OptionValue.IntV(90))

        val binding = FakeBinding("k", "t", 90)
        val manager = OverrideManager(journal) { listOf(binding) }
        manager.loadJournal()
        manager.set(OverrideSource.ONECLIENT, "k", OptionValue.IntV(120))
        manager.resetAll()
        assertEquals(70, binding.value)
        assertFalse(Files.exists(journal))
    }

    @Test
    fun `shared target is restored only after its last key resets`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        val a = FakeBinding("a", "shared", 1)
        val b = FakeBinding("b", "shared", 1)
        val manager = OverrideManager(journal) { key -> listOf(if (key == "a") a else b) }
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        b.value = a.value
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(6))
        manager.reset(OverrideSource.ONECLIENT, "a")
        assertEquals(6, b.value)
        manager.reset(OverrideSource.ONECLIENT, "b")
        assertEquals(1, b.value)
    }

    @Test
    fun `the value a server set is known until its key resets`(@TempDir dir: Path) {
        val a = FakeBinding("a", "shared", 1)
        val b = FakeBinding("b", "shared", 1)
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { key -> listOf(if (key == "a") a else b) }
        assertEquals(null, manager.value("a"))
        manager.set(OverrideSource.APOLLO, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.APOLLO, "b", OptionValue.IntV(6))
        assertEquals(OptionValue.IntV(5), manager.value("a"))
        manager.reset(OverrideSource.APOLLO, "a")
        assertEquals(null, manager.value("a"))
        assertEquals(OptionValue.IntV(6), manager.value("b"))
    }

    @Test
    fun `resetting one key of a shared target reapplies the other`(@TempDir dir: Path) {
        val a = FakeBinding("a", "shared", 1)
        val b = FakeBinding("b", "shared", 1)
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { key -> listOf(if (key == "a") a else b) }
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(6))
        a.value = b.value
        manager.reset(OverrideSource.ONECLIENT, "b")
        assertEquals(5, a.value)
    }

    @Test
    fun `failed journal write keeps the crash snapshot`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        val binding = FakeBinding("k", "t", 90)
        Files.writeString(journal, """{"t":70}""")
        val manager = OverrideManager(journal) { listOf(binding) }
        manager.loadJournal()
        val blocker = Files.createDirectory(dir.resolve("server-overrides.json.tmp"))
        manager.set(OverrideSource.ONECLIENT, "k", OptionValue.IntV(120))
        assertEquals(90, binding.value)
        assertEquals(setOf("t"), manager.pendingTargets())
        Files.delete(blocker)
        manager.replay("t", binding::restore)
        manager.onGameStarted()
        assertEquals(70, binding.value)
    }

    @Test
    fun `binding is unlocked before its value is restored`(@TempDir dir: Path) {
        val inner = FakeBinding("k", "t", 1)
        val binding = object : Binding by inner {
            override fun restore(snapshot: JsonElement) {
                check(!inner.lockState)
                inner.restore(snapshot)
            }
        }
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { listOf(binding) }
        manager.set(OverrideSource.ONECLIENT, "k", OptionValue.IntV(5))
        manager.resetAll()
        assertEquals(1, inner.value)
    }

    @Test
    fun `suspended overrides return on top of the new profile's value`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        val binding = FakeBinding("k", "t", 1)
        val manager = OverrideManager(journal) { listOf(binding) }
        manager.set(OverrideSource.ONECLIENT, "k", OptionValue.IntV(5))
        manager.suspendAll()
        manager.suspendAll()
        assertEquals(1, binding.value)
        assertFalse(Files.exists(journal))
        binding.value = 2
        manager.resumeAll()
        assertEquals(5, binding.value)
        manager.resetAll()
        assertEquals(2, binding.value)
        manager.resumeAll()
        assertEquals(2, binding.value)
    }

    @Test
    fun `rejected value leaves nothing behind`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        val binding = FakeBinding("k", "t", 3)
        val manager = OverrideManager(journal) { listOf(binding) }
        manager.set(OverrideSource.ONECLIENT, "k", OptionValue.Str("nope"))
        assertEquals(3, binding.value)
        assertFalse(binding.lockState)
        assertFalse(manager.isOverridden("k"))
        assertFalse(Files.exists(journal))
    }

    @Test
    fun `rejected update doesn't accept the player's change`(@TempDir dir: Path) {
        val scale = FakeBinding("scale", "t", 1)
        val manager = OverrideManager(dir.resolve("journal.json")) { listOf(scale) }
        manager.set(OverrideSource.ONECLIENT, "scale", OptionValue.IntV(5))
        scale.value = 2
        manager.set(OverrideSource.ONECLIENT, "scale", OptionValue.Str("rejected"))
        assertEquals(5, scale.value)
        manager.resetAll()
        assertEquals(1, scale.value)
    }

    @Test
    fun `corrupt journal is kept aside`(@TempDir dir: Path) {
        val journal = dir.resolve("server-overrides.json")
        Files.writeString(journal, "{not json")
        val manager = OverrideManager(journal) { emptyList() }
        manager.loadJournal()
        assertTrue(manager.pendingTargets().isEmpty())
        assertTrue(Files.exists(dir.resolve("server-overrides.json.corrupt")))
    }

    @Test
    fun `only the binding whose value is in place holds the lock`(@TempDir dir: Path) {
        val a = FakeBinding("a", "shared", 1)
        val b = FakeBinding("b", "shared", 1)
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { key -> listOf(if (key == "a") a else b) }
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(6))
        assertEquals(false to true, a.lockState to b.lockState)
        manager.reset(OverrideSource.ONECLIENT, "b")
        assertEquals(true to false, a.lockState to b.lockState)
        manager.reset(OverrideSource.ONECLIENT, "a")
        assertEquals(false to false, a.lockState to b.lockState)
    }

    @Test
    fun `server commands during a suspension take effect after it`(@TempDir dir: Path) {
        val bindings = listOf("a", "b", "c").associateWith { FakeBinding(it, it, 1) }
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { listOf(bindings.getValue(it)) }
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(5))
        manager.suspendAll()
        manager.reset(OverrideSource.ONECLIENT, "a")
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(6))
        manager.set(OverrideSource.ONECLIENT, "c", OptionValue.IntV(7))
        assertEquals(listOf(1, 1, 1), bindings.values.map { it.value })
        manager.resumeAll()
        assertEquals(listOf(1, 6, 7), bindings.values.map { it.value })
        manager.suspendAll()
        manager.resetAll()
        manager.resumeAll()
        assertEquals(listOf(1, 1, 1), bindings.values.map { it.value })
    }

    @Test
    fun `player's change is put back and a late binding joins the override`(@TempDir dir: Path) {
        val first = FakeBinding("k", "first", 1)
        val late = FakeBinding("k", "late", 2)
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { listOf(first) }
        manager.onRegistered(late)
        assertEquals(2, late.value)
        manager.set(OverrideSource.ONECLIENT, "k", OptionValue.IntV(5))
        first.value = 9
        manager.enforce()
        assertEquals(5, first.value)
        manager.onRegistered(late)
        assertEquals(5, late.value)
        manager.resetAll()
        assertEquals(1 to 2, first.value to late.value)
        manager.enforce()
        assertEquals(1 to 2, first.value to late.value)
    }

    @Test
    fun `repeated command during a suspension keeps the latest order`(@TempDir dir: Path) {
        val a = FakeBinding("a", "shared", 1)
        val b = FakeBinding("b", "shared", 1)
        val order = ArrayList<String>()
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { key -> order += key; listOf(if (key == "a") a else b) }
        manager.suspendAll()
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(6))
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        manager.resumeAll()
        assertEquals(listOf("b", "a"), order)
    }

    @Test
    fun `a reset from one protocol keeps the other's overrides`(@TempDir dir: Path) {
        val bindings = listOf("a", "b").associateWith { FakeBinding(it, it, 1) }
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { listOf(bindings.getValue(it)) }
        fun values() = bindings.values.map { it.value }
        manager.set(OverrideSource.APOLLO, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(6))
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(7))
        assertEquals(listOf(6, 7), values())
        manager.reset(OverrideSource.APOLLO, "b")
        assertEquals(listOf(6, 7), values())
        manager.suspendAll()
        manager.resumeAll()
        assertEquals(listOf(6, 7), values())
        manager.resetAll(OverrideSource.ONECLIENT)
        assertEquals(listOf(5, 1), values())
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.Str("rejected"))
        manager.reset(OverrideSource.APOLLO, "a")
        assertEquals(listOf(1, 1), values())
        assertFalse(manager.isOverridden("a"))
    }

    @Test
    fun `a reset brings back the newest remaining override of a shared target`(@TempDir dir: Path) {
        val a = FakeBinding("a", "shared", 1)
        val b = FakeBinding("b", "shared", 1)
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { key -> listOf(if (key == "a") a else b) }
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(5))
        manager.set(OverrideSource.ONECLIENT, "b", OptionValue.IntV(6))
        manager.set(OverrideSource.APOLLO, "a", OptionValue.IntV(7))
        b.value = 0
        manager.reset(OverrideSource.APOLLO, "a")
        assertEquals(6, b.value)
    }

    @Test
    fun `switching the config behind a target keeps both configs' own values`(@TempDir dir: Path) {
        val profiles = intArrayOf(1, 2)
        var active = 0
        val binding = object : Binding {
            override val key = "a"
            override val target = "a"
            override val mod = "test"
            override val type = "number"
            override fun snapshot(): JsonElement = JsonPrimitive(profiles[active])
            override fun apply(value: OptionValue): Boolean {
                profiles[active] = (value as OptionValue.IntV).value
                return true
            }
            override fun restore(snapshot: JsonElement) {
                profiles[active] = (snapshot as JsonPrimitive).int
            }
        }
        val manager = OverrideManager(dir.resolve("server-overrides.json")) { listOf(binding) }
        manager.set(OverrideSource.ONECLIENT, "a", OptionValue.IntV(9))
        manager.withUserValues { manager.withUserValues { active = 1 } }
        assertEquals(listOf(1, 9), profiles.toList())
        manager.resetAll()
        assertEquals(listOf(1, 2), profiles.toList())
    }
}
