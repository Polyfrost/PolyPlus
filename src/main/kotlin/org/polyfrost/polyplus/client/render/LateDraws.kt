package org.polyfrost.polyplus.client.render

/** Reusable entries recorded while a pass is open and handed back in order once it ends. */
internal class LateDraws<T>(private val create: () -> T) {
    private val entries = ArrayList<T>()
    private var size = 0
    var isOpen = false
        private set

    /** Entries left over from a pass that never ended are dropped. */
    fun open() {
        size = 0
        isOpen = true
    }

    fun next(): T {
        check(isOpen) { "No pass is open" }
        if (size == entries.size) entries += create()
        return entries[size++]
    }

    fun discard() {
        size = 0
        isOpen = false
    }

    fun close(draw: (T) -> Unit) {
        isOpen = false
        val count = size
        size = 0
        for (i in 0 until count) draw(entries[i])
    }
}
