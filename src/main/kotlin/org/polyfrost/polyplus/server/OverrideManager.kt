package org.polyfrost.polyplus.server

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.apache.logging.log4j.LogManager
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

class OverrideManager(private val journalPath: Path, private val bindingsFor: (String) -> List<Binding>) {
    private val pending = LinkedHashMap<String, JsonElement>()
    private val originals = LinkedHashMap<String, JsonElement>()
    private val valuesByTarget = LinkedHashMap<String, LinkedHashMap<String, Pair<Binding, OptionValue>>>()
    private val heldByTarget = HashMap<String, JsonElement?>()
    private val bindingsByKey = LinkedHashMap<String, List<Binding>>()
    /** What the server wants while the user's values are in place, null when the overrides are active. */
    private var suspended: LinkedHashMap<String, OptionValue>? = null

    @Synchronized
    fun loadJournal() {
        if (!Files.exists(journalPath)) return
        val entries = runCatching { Json.parseToJsonElement(Files.readString(journalPath)) as JsonObject }
            .onFailure {
                LOGGER.error("Server override journal {} is unreadable; keeping it aside", journalPath, it)
                runCatching { Files.move(journalPath, journalPath.resolveSibling("${journalPath.fileName}.corrupt"), StandardCopyOption.REPLACE_EXISTING) }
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
        runCatching { restore(snapshot) }
            .onSuccess {
                pending.remove(target)
                writeJournal()
            }
            .onFailure { LOGGER.error("Could not restore {} from the server override journal", target, it) }
    }

    @Synchronized
    fun isActive(): Boolean = bindingsByKey.isNotEmpty()

    @Synchronized
    fun isOverridden(key: String): Boolean = key in bindingsByKey

    @Synchronized
    fun set(key: String, value: OptionValue) {
        suspended?.let {
            it.remove(key)
            it[key] = value
            return
        }
        bindingsFor(key).forEach { override(it, value) }
    }

    /** Applies the server's value to a [binding] that was registered after the server set its key. */
    @Synchronized
    fun onRegistered(binding: Binding) {
        val first = bindingsByKey[binding.key]?.firstOrNull() ?: return
        valuesByTarget[first.target]?.get(binding.key)?.let { (_, value) -> override(binding, value) }
    }

    /** Puts the server's values back where the player changed them, which a mod's own screens still allow. */
    @Synchronized
    fun enforce() {
        for ((target, values) in valuesByTarget) {
            val (binding, value) = values.values.last()
            if (read(binding) == heldByTarget[target]) continue
            unlock(target)
            runCatching { binding.apply(value) }.onFailure { LOGGER.error("Reapplying {} to {} failed", binding.key, target, it) }
            lock(target)
        }
    }

    /** The player's own value of [target] while a server overrides it. */
    @Synchronized
    fun original(target: String): JsonElement? = originals[target]

    private fun override(binding: Binding, value: OptionValue) {
        val key = binding.key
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
            values.remove(key)
            values[key] = binding to value
            bindingsByKey[key] = (bindingsByKey[key].orEmpty() + binding).distinct()
        } else if (fresh) {
            restoreTarget(binding)
        }
        lock(target)
    }

    private fun read(binding: Binding): JsonElement? = runCatching { binding.snapshot() }.getOrNull()

    @Synchronized
    fun reset(key: String) {
        suspended?.let {
            it.remove(key)
            return
        }
        val bindings = bindingsByKey.remove(key) ?: return
        for (binding in bindings) {
            val values = valuesByTarget[binding.target] ?: continue
            unlock(binding.target)
            values.remove(key)
            val remaining = values.values.lastOrNull()
            if (remaining == null) {
                restoreTarget(binding)
            } else {
                val (other, value) = remaining
                runCatching { other.apply(value) }.onFailure { LOGGER.error("Reapplying {} to {} failed", other.key, other.target, it) }
                lock(binding.target)
            }
        }
    }

    @Synchronized
    fun resetAll() {
        suspended?.clear()
        bindingsByKey.keys.toList().forEach(::reset)
    }

    @Synchronized
    fun suspendAll() {
        if (suspended != null) return
        val values = LinkedHashMap<String, OptionValue>()
        for (byKey in valuesByTarget.values) byKey.mapValuesTo(values) { it.value.second }
        resetAll()
        suspended = values
    }

    @Synchronized
    fun resumeAll() {
        val values = suspended ?: return
        suspended = null
        values.forEach(::set)
    }

    private fun unlock(target: String) {
        valuesByTarget[target]?.values?.lastOrNull()?.let { (binding, _) -> runCatching { binding.setLocked(false) } }
    }

    // Only the binding whose value is in place holds the lock
    private fun lock(target: String) {
        val (binding, _) = valuesByTarget[target]?.values?.lastOrNull() ?: return
        runCatching { binding.setLocked(true) }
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
        val LOGGER = LogManager.getLogger("PolyPlus/ServerOverrides")
    }
}
