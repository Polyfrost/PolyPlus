package org.polyfrost.polyplus.server

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.apache.logging.log4j.LogManager
import org.apache.logging.log4j.Logger
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/** The API a server used for an override. One server can use both, and a reset from one keeps the other's overrides. */
enum class OverrideSource { ONECLIENT, APOLLO }

class OverrideManager(private val journalPath: Path, private val bindingsFor: (String) -> List<Binding>) {
    private data class Rule(val source: OverrideSource, val key: String)

    private val pending = LinkedHashMap<String, JsonElement>()

    /** Restores waiting for the game to start, null once it has started. */
    private var startupRestores: LinkedHashMap<String, (JsonElement) -> Unit>? = LinkedHashMap()
    private val originals = LinkedHashMap<String, JsonElement>()
    private val valuesByTarget = LinkedHashMap<String, LinkedHashMap<Rule, Pair<Binding, OptionValue>>>()
    private val heldByTarget = HashMap<String, JsonElement?>()
    private val bindingsByRule = LinkedHashMap<Rule, List<Binding>>()

    /** What the server wants while the user's values are in place, null when the overrides are active. */
    private var suspended: LinkedHashMap<Rule, OptionValue>? = null

    @Synchronized
    fun loadJournal() {
        if (!Files.exists(journalPath)) return
        val entries = runCatching { Json.parseToJsonElement(Files.readString(journalPath)) as JsonObject }
            .onFailure {
                LOGGER.error("Server override journal {} is unreadable; keeping it aside", journalPath, it)
                val _ = runCatching { Files.move(journalPath, journalPath.resolveSibling("${journalPath.fileName}.corrupt"), StandardCopyOption.REPLACE_EXISTING) }
            }
            .getOrNull() ?: return
        pending.putAll(entries)
        if (pending.isNotEmpty()) LOGGER.warn("Restoring {} setting(s) a server changed before the game last closed", pending.size)
    }

    @Synchronized
    fun pendingTargets(): Set<String> = pending.keys.toSet()

    @Synchronized
    fun replay(target: String, restore: (JsonElement) -> Unit) {
        val snapshot = pending[target] ?: return
        if (target in originals) return
        startupRestores?.let {
            it[target] = restore
            return
        }
        runCatching { restore(snapshot) }
            .onSuccess {
                pending.remove(target)
                writeJournal()
            }
            .onFailure { LOGGER.error("Could not restore {} from the server override journal", target, it) }
    }

    /**
     * Restores the journal's values. Mods like PolySprint keep a setting in the game's options too, which load after the
     * mods' configs, so an earlier restore would miss them.
     */
    @Synchronized
    fun onGameStarted() {
        val restores = startupRestores ?: return
        startupRestores = null
        restores.forEach(::replay)
    }

    @Synchronized
    fun isActive(): Boolean = bindingsByRule.isNotEmpty()

    @Synchronized
    fun isOverridden(key: String): Boolean = bindingsByRule.keys.any { it.key == key }

    /** The value servers set [key] to, for keys that share a target and have to respect each other. */
    @Synchronized
    fun value(key: String): OptionValue? = valuesByTarget.values.flatMap { it.entries }.lastOrNull { it.key.key == key }?.value?.second

    @Synchronized
    fun set(source: OverrideSource, key: String, value: OptionValue) = set(Rule(source, key), value)

    private fun set(rule: Rule, value: OptionValue) {
        suspended?.let {
            it.remove(rule)
            it[rule] = value
            return
        }
        bindingsFor(rule.key).forEach { override(rule, it, value) }
    }

    /** Applies the server's value to a [binding] that was registered after the server set its key. */
    @Synchronized
    fun onRegistered(binding: Binding) {
        val first = bindingsByRule.entries.firstOrNull { it.key.key == binding.key }?.value?.firstOrNull() ?: return
        val rules = valuesByTarget[first.target].orEmpty().filterKeys { it.key == binding.key }
        for ((rule, current) in rules) override(rule, binding, current.second)
    }

    /** Puts the server's values back where the player changed them, which a mod's own screens still allow. */
    @Synchronized
    fun enforce() {
        for ((target, values) in valuesByTarget) {
            if (read(values.values.last().first) != heldByTarget[target]) reapply(target)
        }
    }

    /** The player's own value of [target] while a server overrides it. */
    @Synchronized
    fun original(target: String): JsonElement? = originals[target]

    private fun override(rule: Rule, binding: Binding, value: OptionValue) {
        val key = rule.key
        val target = binding.target
        val fresh = target !in originals
        if (fresh) {
            val snapshot = pending[target] ?: read(binding)
            if (snapshot == null) {
                LOGGER.warn("Not overriding {}: could not read the user's value of {}", key, target)
                return
            }
            originals[target] = snapshot
            if (!writeJournal()) {
                originals.remove(target)
                LOGGER.warn("Not overriding {}: the restore journal could not be written", key)
                return
            }
            pending.remove(target)
        }
        unlock(target)
        val ok = runCatching { binding.apply(value) }
            .onFailure { LOGGER.error("Applying server value for {} to {} failed", key, target, it) }
            .getOrDefault(false)
        if (ok) {
            val values = valuesByTarget.getOrPut(target) { LinkedHashMap() }
            values.remove(rule)
            values[rule] = binding to value
            bindingsByRule[rule] = (bindingsByRule[rule].orEmpty() + binding).distinct()
            lock(target)
        } else if (fresh) {
            restoreTarget(binding)
        } else {
            reapply(target)
        }
    }

    private fun reapply(target: String) {
        val (binding, value) = valuesByTarget[target]?.values?.lastOrNull() ?: return
        unlock(target)
        runCatching { binding.apply(value) }.onFailure { LOGGER.error("Reapplying {} to {} failed", binding.key, target, it) }
        lock(target)
    }

    private fun read(binding: Binding): JsonElement? = runCatching { binding.snapshot() }.getOrNull()

    @Synchronized
    fun reset(source: OverrideSource, key: String) = reset(Rule(source, key))

    private fun reset(rule: Rule) {
        suspended?.let {
            it.remove(rule)
            return
        }
        val bindings = bindingsByRule.remove(rule) ?: return
        for (binding in bindings) {
            val values = valuesByTarget[binding.target] ?: continue
            unlock(binding.target)
            values.remove(rule)
            if (values.isEmpty()) restoreTarget(binding) else reapply(binding.target)
        }
    }

    /** Resets everything [source] set, or every override when it is null. */
    @Synchronized
    fun resetAll(source: OverrideSource? = null) {
        val rules = suspended?.keys ?: bindingsByRule.keys
        rules.filter { source == null || it.source == source }.forEach { reset(it) }
    }

    @Synchronized
    fun suspendAll() {
        if (suspended != null) return
        val values = LinkedHashMap<Rule, OptionValue>()
        for (byKey in valuesByTarget.values) byKey.mapValuesTo(values) { it.value.second }
        resetAll()
        suspended = values
    }

    @Synchronized
    fun resumeAll() {
        val values = suspended ?: return
        suspended = null
        for ((rule, value) in values) set(rule, value)
    }

    /** Runs a [change] that swaps the config behind some targets, so each config keeps its own values. */
    @Synchronized
    fun withUserValues(change: Runnable) {
        if (suspended != null) return change.run()
        suspendAll()
        try {
            change.run()
        } finally {
            resumeAll()
        }
    }

    private fun unlock(target: String) {
        valuesByTarget[target]?.values?.lastOrNull()?.let { (binding, _) -> val _ = runCatching { binding.setLocked(false) } }
    }

    // Only the binding whose value is in place holds the lock
    private fun lock(target: String) {
        val (binding, _) = valuesByTarget[target]?.values?.lastOrNull() ?: return
        val _ = runCatching { binding.setLocked(true) }
        heldByTarget[target] = read(binding)
    }

    private fun restoreTarget(binding: Binding) {
        val target = binding.target
        valuesByTarget.remove(target)
        heldByTarget.remove(target)
        val snapshot = originals[target] ?: return
        val restored = runCatching { binding.restore(snapshot) }
            .onFailure { LOGGER.error("Could not restore the user's value of {}; it stays in the journal for the next launch", target, it) }
            .isSuccess
        originals.remove(target)
        if (!restored) pending[target] = snapshot
        writeJournal()
    }

    private fun writeJournal(): Boolean = runCatching {
        val entries = JsonObject(pending + originals)
        if (entries.isEmpty()) {
            Files.deleteIfExists(journalPath)
            return@runCatching
        }
        Files.createDirectories(journalPath.parent)
        val temp = journalPath.resolveSibling("${journalPath.fileName}.tmp")
        Files.writeString(temp, entries.toString())
        try {
            Files.move(temp, journalPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: AtomicMoveNotSupportedException) {
            Files.move(temp, journalPath, StandardCopyOption.REPLACE_EXISTING)
        }
    }.onFailure { LOGGER.error("Could not write the server override journal {}", journalPath, it) }.isSuccess

    private companion object {
        val LOGGER: Logger = LogManager.getLogger("PolyPlus/ServerOverrides")
    }
}
