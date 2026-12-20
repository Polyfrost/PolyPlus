package org.polyfrost.polyplus.server

/**
 * Remembers which protocol asked for each override. A server can use the OneClient API and Apollo at once (or one on
 * the proxy and one behind it), so a reset from one of them must leave the other's options in place.
 */
class OverrideSources(private val overrides: OverrideManager, private val isSupported: (String) -> Boolean) {
    enum class Source { ONECLIENT, APOLLO }

    /** The values wanted for each key, the one in place last. */
    private val wanted = LinkedHashMap<String, LinkedHashMap<Source, OptionValue>>()

    @Synchronized
    fun set(source: Source, key: String, value: OptionValue) {
        if (!isSupported(key)) return
        val values = wanted.getOrPut(key) { LinkedHashMap() }
        values.remove(source)
        values[source] = value
        overrides.set(key, value)
    }

    @Synchronized
    fun reset(source: Source, key: String) {
        val values = wanted[key] ?: return
        val inPlace = values.keys.last() == source
        values.remove(source) ?: return
        if (values.isEmpty()) wanted.remove(key)
        if (!inPlace) return
        val remaining = values.values.lastOrNull()
        if (remaining == null) overrides.reset(key) else overrides.set(key, remaining)
    }

    @Synchronized
    fun resetAll(source: Source) = wanted.keys.toList().forEach { reset(source, it) }

    /** Ends the session: every override goes, whoever set it. */
    @Synchronized
    fun clear() {
        wanted.clear()
        overrides.resetAll()
    }
}
