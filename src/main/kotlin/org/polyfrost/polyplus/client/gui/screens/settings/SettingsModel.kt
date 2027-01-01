package org.polyfrost.polyplus.client.gui.screens.settings

import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS

internal enum class SettingsCategory(val english: String, val icon: String) {
    Video("Video", "hud"),
    Sound("Sound", SOCIAL_ASSETS + "volume-max.svg"),
    Controls("Controls", "keyboard"),
    Mouse("Mouse", "move"),
    Skin("Skin", SOCIAL_ASSETS + "user-01.svg"),
    Accessibility("Accessibility", "eye"),
    Language("Language", SOCIAL_ASSETS + "globe-01.svg"),
    Chat("Chat", SOCIAL_ASSETS + "message-chat-circle.svg"),
    Online("Online", "cloud"),
    Packs("Resource packs", SOCIAL_ASSETS + "package-01.svg"),
    Mods("More from mods", "spanner");

    val label: String get() = SettingsLabels.category(this)
}

internal val SettingsCategory.entryId: String get() = "minecraft:" + name.lowercase()

internal sealed interface SettingKind {
    class Toggle(val on: Boolean, set: (Boolean) -> Unit) : SettingKind {
        val set = LiveCallback(set)
    }

    class Choice(val options: List<String>, val selected: Int, select: (Int) -> Unit) : SettingKind {
        val select = LiveCallback(select)
    }

    class Range(
        val value: Float,
        val range: ClosedFloatingPointRange<Float>,
        val step: Float,
        val live: Boolean,
        val text: (Float) -> String,
        set: (Float) -> Unit,
    ) : SettingKind {
        val set = LiveCallback(set)
    }
}

internal class SettingRow(
    val key: String,
    val label: String,
    val hint: String?,
    val kind: SettingKind,
    val enabled: Boolean = true,
    val wide: Boolean = false,
    val reset: SettingReset? = null,
)

internal class SettingReset(val atDefault: Boolean, apply: () -> Unit) {
    private val callback = LiveCallback<Unit> { apply() }

    fun apply() = callback(Unit)

    fun follow(newest: SettingReset) = callback.follow(newest.callback)
}

internal class SettingSection(val title: String, val rows: List<SettingRow>)

internal object SectionsPolicy : RowPolicy<List<SettingSection>> {
    override fun equivalent(a: List<SettingSection>, b: List<SettingSection>): Boolean = sameItems(a, b, ::sameSection)

    override fun follow(shown: List<SettingSection>, newest: List<SettingSection>) =
        shown.forEachIndexed { i, section -> followRows(section.rows, newest[i].rows) }
}

internal object SectionPolicy : RowPolicy<SettingSection> {
    override fun equivalent(a: SettingSection, b: SettingSection): Boolean = sameSection(a, b)

    override fun follow(shown: SettingSection, newest: SettingSection) = followRows(shown.rows, newest.rows)
}

internal fun sameSection(a: SettingSection, b: SettingSection): Boolean = a.title == b.title && sameRows(a.rows, b.rows)

internal fun sameRows(a: List<SettingRow>, b: List<SettingRow>): Boolean = sameItems(a, b, ::sameRow)

internal inline fun <T> sameItems(a: List<T>, b: List<T>, same: (T, T) -> Boolean): Boolean =
    a.size == b.size && a.indices.all { same(a[it], b[it]) }

internal fun sameRow(a: SettingRow, b: SettingRow): Boolean =
    a.key == b.key && a.label == b.label && a.hint == b.hint && a.enabled == b.enabled && a.wide == b.wide &&
        a.reset?.atDefault == b.reset?.atDefault && sameKind(a.kind, b.kind)

private fun sameKind(a: SettingKind, b: SettingKind): Boolean = when (a) {
    is SettingKind.Toggle -> b is SettingKind.Toggle && a.on == b.on

    is SettingKind.Choice -> b is SettingKind.Choice && a.options == b.options && a.selected == b.selected

    is SettingKind.Range ->
        b is SettingKind.Range && a.value == b.value && a.range == b.range && a.step == b.step && a.live == b.live &&
            a.text(a.value) == b.text(b.value)
}

internal fun followRows(shown: List<SettingRow>, newest: List<SettingRow>) = shown.forEachIndexed { i, row -> followRow(row, newest[i]) }

internal fun followRow(shown: SettingRow, newest: SettingRow) {
    newest.reset?.let { shown.reset?.follow(it) }
    val kind = shown.kind
    val newestKind = newest.kind
    when {
        kind is SettingKind.Toggle && newestKind is SettingKind.Toggle -> kind.set.follow(newestKind.set)
        kind is SettingKind.Choice && newestKind is SettingKind.Choice -> kind.select.follow(newestKind.select)
        kind is SettingKind.Range && newestKind is SettingKind.Range -> kind.set.follow(newestKind.set)
    }
}
