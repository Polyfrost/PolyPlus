package org.polyfrost.polyplus.client.gui.screens.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

private const val ONECONFIG_SUFFIX = " (OneConfig)"
private const val OTHER_MODS = "Other mods"
private val VanillaOrder = listOf("movement", "gameplay", "inventory", "multiplayer", "misc", "creative", "spectator", "debug")
private val TrailingNote = Regex("\\s*\\([^)]*\\)$")

internal enum class KeyBindFilter(val label: String) {
    All("All"),
    Clashing("Clashing"),
    Changed("Changed"),
    Unbound("Not bound"),
    ;

    fun accepts(row: KeyBindRow): Boolean = when (this) {
        All -> true
        Clashing -> row.conflicts.isNotEmpty()
        Changed -> !row.isDefault
        Unbound -> row.unbound
    }

    fun label(rows: List<KeyBindRow>): String = if (this == All) label else "$label (${rows.count(::accepts)})"
}

internal class KeyBindGroup(val id: String, val title: String, val vanilla: Boolean, val rows: List<KeyBindRow>)

internal object KeyBindFolds {
    private var open by mutableStateOf(setOf("movement", "gameplay"))

    fun isOpen(id: String): Boolean = id in open

    fun toggle(id: String) {
        open = if (id in open) open - id else open + id
    }
}

internal fun groupKeyBinds(rows: List<KeyBindRow>): List<KeyBindGroup> {
    val (vanilla, modded) = rows.partition { it.vanilla }
    val base = vanilla.groupBy { it.categoryId }
        .map { (id, binds) -> KeyBindGroup(id, binds.first().category, true, binds) }
        .sortedBy { group -> VanillaOrder.indexOf(group.id).takeIf { it >= 0 } ?: VanillaOrder.size }
    val mods = modded.groupBy { modTitle(it).lowercase() }
        .map { (id, binds) -> KeyBindGroup("mod:$id", modTitle(binds.first()), false, binds) }
        .sortedWith(compareBy({ it.title == OTHER_MODS }, { it.title.lowercase() }))
    return base + mods
}

private fun modTitle(row: KeyBindRow): String = when {
    row.category.endsWith(ONECONFIG_SUFFIX) -> row.category.removeSuffix(ONECONFIG_SUFFIX)
    row.owner == "Minecraft" -> OTHER_MODS
    else -> row.owner.replace(TrailingNote, "").ifEmpty { row.owner }
}

internal fun KeyBindRow.matches(query: String): Boolean {
    val needle = query.trim().lowercase()
    if (needle.isEmpty()) return true
    val byName = name.lowercase()
    val byKey = key.lowercase()
    needle.after("name:")?.let { return it in byName }
    needle.after("key:")?.let { return if (it.length == 1) usesKey(it) else it in byKey }
    val byGroup = listOfNotNull(category.lowercase(), owner.lowercase(), if (vanilla) null else modTitle(this).lowercase())
    (needle.after("category:") ?: needle.after("cat:"))?.let { text -> return byGroup.any { text in it } }
    // One letter is nearly always someone asking what that key does, so don't match it inside words.
    if (needle.length == 1) return usesKey(needle) || byName.startsWith(needle)
    return needle in byName || needle in byKey || byGroup.any { needle in it }
}

/** Matches the printed label, so a chord such as Shift + K counts as using K. */
private fun KeyBindRow.usesKey(letter: String): Boolean = key.split(" + ").any { it.equals(letter, ignoreCase = true) }

private fun String.after(prefix: String): String? = if (startsWith(prefix)) removePrefix(prefix).trim() else null
