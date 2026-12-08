@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.settings

//? if > 1.8.9 {
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.polyplus.client.gui.lobbyshell.DrillRow
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.compat.Mods
//?}
import org.polyfrost.design.ui.ExperimentalDesignUiApi

//? if > 1.8.9 {
private val SodiumTwoColumnWidth = 620.dp
private val SodiumSectionGap = 20.dp
private const val SODIUM_REFRESH_MILLIS = 500L
private const val SODIUM_PAGE_PREFIX = "sodium:sodium/"
private val GENERIC_LABELS = setOf("settings", "options", "config", "configuration", "general", "main", "mod settings")

internal object SodiumSettingsPages : SettingsEntryProvider {
    @Volatile
    private var pages: Map<String, SodiumPageRef> = emptyMap()

    @Volatile
    var firstPageId: String? = null
        private set

    fun register() {
        if (Mods.loaded("sodium")) SettingsPages.register(this)
    }

    override fun entries(): List<SettingsEntry> = SodiumBridge.guard(emptyList()) { bridge ->
        if (!bridge.usable()) return@guard emptyList()
        val refs = bridge.pages()
        pages = refs.associateBy { it.id }
        firstPageId = refs.firstOrNull { it.external == null }?.id
        val video = SettingsCategory.Video.entryId
        var previous: String? = null
        refs.map { ref ->
            val placement = SettingsPlacement.TabIn(video, previous?.let { SettingsPlacement.After(it) } ?: SettingsPlacement.Replace(video))
            previous = ref.id
            val external = ref.external?.let { consumer -> { host: Screen? -> host?.let(consumer::accept); Unit } }
            SettingsEntry(ref.id, ref.label, ref.icon, ref.owner, SettingsGroup.Game, placement, external, tabLabel = tabLabel(ref))
        }
    }

    override fun opened(categoryId: String) {
        SodiumBridge.guard(Unit) { it.begin() }
    }

    override fun closed(categoryId: String) {
        val mc = Minecraft.getInstance()
        val apply = Runnable { SodiumBridge.guard(Unit) { it.apply() } }
        if (!mc.isRunning) return apply.run()
        //? if >= 1.21.4 {
        mc.schedule(apply)
        //?} else {
        /*mc.tell(apply)
        *///?}
    }

    private fun tabLabel(ref: SodiumPageRef): String {
        val label = ref.label.trim()
        val lower = label.lowercase()
        return when {
            "shader" in lower -> "Shaders"
            ref.id.startsWith(SODIUM_PAGE_PREFIX) -> label
            lower in GENERIC_LABELS || label.equals(ref.owner.name, ignoreCase = true) -> ref.owner.name
            else -> label
        }
    }

    override fun search(entry: SettingsEntry, parent: () -> Screen?): List<SettingsSearchItem> {
        val ref = pages[entry.id] ?: return emptyList()
        val groups = SodiumBridge.guard(null) { it.groups(ref.page, parent) } ?: return emptyList()
        val all = if (ref.id == firstPageId) listOf(fovGroup()) + groups else groups
        return all.flatMap { group ->
            group.rows.map { SettingsSearchItem(SettingsLabels.label(it.key, it.label), it.hint, group.title, it.key) } +
                group.actions.map { SettingsSearchItem(it.label, it.hint, group.title, actionFocusKey(it.key)) }
        }
    }

    @Composable
    override fun Page(entry: SettingsEntry, parent: () -> Screen?) {
        val ref = pages[entry.id]
        if (ref == null || SodiumBridge.get() == null) {
            SodiumFallback(parent)
            return
        }
        SodiumPage(ref, entry.tabLabel ?: ref.label, parent)
    }
}

@Composable
private fun SodiumPage(ref: SodiumPageRef, title: String, parent: () -> Screen?) {
    var revision by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(SODIUM_REFRESH_MILLIS)
            revision++
        }
    }
    val groups = remember(revision) {
        SodiumBridge.guard(null) { it.groups(ref.page, parent) }?.let { if (ref.id == SodiumSettingsPages.firstPageId) listOf(fovGroup()) + it else it }
    }
    if (groups == null) {
        SodiumFallback(parent)
        return
    }
    val dirty = remember(revision) { SodiumBridge.guard(false) { it.dirty() } }
    val changed: () -> Unit = { revision++ }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val columns = if (maxWidth >= SodiumTwoColumnWidth) 2 else 1
        ScrollContainer(rememberScrollState(), Modifier.fillMaxSize(), fadingEdges = true) {
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(SodiumSectionGap)) {
                SodiumHeader(ref, title, dirty, changed)
                groups.forEachIndexed { index, group -> key(index) { SodiumGroupBlock(group, columns, parent, changed) } }
            }
        }
    }
}

// Sodium replaces the vanilla video page, and vanilla keeps FOV on its main options screen, which PolyPlus has no equivalent of
private fun fovGroup(): SodiumGroup = SodiumGroup(null, listOfNotNull(SettingsOptionRows.row(Minecraft.getInstance().options.fov(), wide = true, hint = SettingsLabels.own("polyplus.settings.appliesImmediately", "Applies immediately, without Apply."))), emptyList())

@Composable
private fun SodiumHeader(ref: SodiumPageRef, title: String, dirty: Boolean, changed: () -> Unit) {
    val subtitle = if (dirty) SettingsLabels.own("polyplus.settings.pendingChanges", "You have changes that are not applied yet.") else SettingsLabels.own("polyplus.settings.applyOnLeave", "Changes apply when you press Apply or leave %s.", SettingsCategory.Video.label)
    SettingsPageHeader(title, subtitle, owner = ref.owner) {
        if (SodiumBridge.restartPending) Badge(SettingsPlatform.restartNotice(), tone = BadgeTone.Warning)
        if (dirty) {
            TextButton(SettingsLabels.own("polyplus.settings.undo", "Undo"), {
                SodiumBridge.guard(Unit) { it.undo() }
                changed()
            }, style = ControlStyle.Ghost, size = ControlSize.Regular)
        }
        TextButton(SettingsLabels.own("polyplus.settings.apply", "Apply"), {
            SodiumBridge.guard(Unit) { it.apply() }
            changed()
        }, style = ControlStyle.Primary, size = ControlSize.Regular, enabled = dirty)
    }
}

@Composable
private fun SodiumGroupBlock(group: SodiumGroup, columns: Int, parent: () -> Screen?, changed: () -> Unit) {
    if (group.rows.isEmpty() && group.actions.isEmpty()) return
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        group.title?.let { SectionHeader(it, Modifier.padding(start = 4.dp), contentPadding = PaddingValues(0.dp)) }
        Column(
            Modifier.fillMaxWidth().card(14.dp).padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            lines(group.rows, columns).forEach { line ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    line.forEach { row ->
                        Box(Modifier.weight(1f)) { key(row.key) { SettingControl(row, changed) } }
                    }
                    if (!line.first().wide) repeat(columns - line.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            group.actions.forEach { action ->
                key(action.key) {
                    SettingsFocusTarget(actionFocusKey(action.key)) {
                        TooltipBox(action.hint, placement = TooltipPlacement.AboveCenter, maxWidth = 320.dp) {
                            DrillRow(null, action.label, null, {
                                action.run(parent())
                                changed()
                            }, enabled = action.enabled)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SodiumFallback(parent: () -> Screen?) {
    val name = SettingsPlatform.videoModName ?: "Sodium"
    EmptyState(
        SettingsLabels.own("polyplus.settings.video.external", "%s handles video settings", name),
        Modifier.fillMaxSize(),
        icon = SettingsCategory.Video.icon,
        text = SettingsLabels.own("polyplus.settings.video.external.description", "Video settings open in %s's own screen.", name),
        action = {
            TextButton(
                SettingsLabels.own("polyplus.settings.video.open", "Open video settings"),
                { parent()?.let { SettingsPlatform.open(SettingsCategory.Video, it) } },
                style = ControlStyle.Primary,
                size = ControlSize.Large,
            )
        },
    )
}
//?} else {
/*internal object SodiumSettingsPages {
    fun register() {}
}
*///?}
