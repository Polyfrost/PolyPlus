@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.minecraft.client.gui.screens.Screen
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.config.v1.ConfigManager
import org.polyfrost.oneconfig.api.config.v1.Property
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.oneconfig.api.ui.v1.OneConfigUI
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.oneconfig.api.ui.v1.page.OneConfigPages
import org.polyfrost.oneconfig.internal.ui.api.ConfigRegistry
import org.polyfrost.oneconfig.internal.ui.components.localizedString
import org.polyfrost.oneconfig.internal.ui.screens.ConfigScreen
import org.polyfrost.oneconfig.internal.ui.shell.LocalShell
import org.polyfrost.oneconfig.internal.ui.shell.ShellController
import org.polyfrost.polyplus.client.gui.OneClientSettingsLayout
import org.polyfrost.polyplus.client.gui.PolyPlusOneConfigIntegration
import java.util.concurrent.Executors

private val OneClientGutter = 25.dp
private val OneClientSearchWidth = 200.dp
private const val ONECLIENT_ENTRY_PREFIX = "oneclient:settings:"
private const val ONECLIENT_FOCUS = "oneclient:option:"

internal object OneClientSettingsPages : SettingsEntryProvider {
    private val logger = LogManager.getLogger("PolyPlus/OneClientSettings")
    private val shell = ShellController()
    private val saver = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "PolyPlus-OneClientSettingsSave").apply { isDaemon = true }
    }

    fun register() = SettingsPages.register(this)

    override fun entries(): List<SettingsEntry> {
        var previous = "oneclient:mods"
        return PolyPlusOneConfigIntegration.shownSettingsPages().map { page ->
            val placement = SettingsPlacement.After(previous)
            previous = ONECLIENT_ENTRY_PREFIX + page.slug
            SettingsEntry(previous, page.name, page.icon, SettingsOwner.OneClient, SettingsGroup.OneClient, placement)
        }
    }

    override fun search(entry: SettingsEntry, parent: () -> Screen?): List<SettingsSearchItem> {
        val out = mutableListOf<SettingsSearchItem>()
        val options = OneClientSettingsLayout.options(entry.id.removePrefix(ONECLIENT_ENTRY_PREFIX))
        options.filterIsInstance<Property<*>>().forEach { prop ->
            if (prop.display == Property.Display.HIDDEN || prop.getMetadata<Any?>("keybindsPageOnly") == true) return@forEach
            if (prop.title == null && prop.getMetadata<String>("titleKey").isNullOrBlank()) return@forEach
            val title = localizedString(prop.getMetadata("titleKey"), prop.title).trim()
            if (title.isEmpty()) return@forEach
            val description = if (prop.description == null && prop.getMetadata<String>("descriptionKey").isNullOrBlank()) {
                null
            } else {
                localizedString(prop.getMetadata("descriptionKey"), prop.description)
            }
            out += SettingsSearchItem(title, description, null, ONECLIENT_FOCUS + prop.id, title)
        }
        return out
    }

    @Composable
    override fun Page(entry: SettingsEntry, parent: () -> Screen?) {
        val slug = entry.id.removePrefix(ONECLIENT_ENTRY_PREFIX)
        val revision = ConfigRegistry.revision
        val tree = remember(slug, revision) { OneClientSettingsLayout.tree(slug) }
        val focus = LocalSettingsFocus.current
        DisposableEffect(slug) {
            shell.search.clear()
            onDispose {
                shell.search.clear()
                OneClientSettingsLayout.configIds(slug).forEach(::save)
            }
        }
        LaunchedEffect(focus) {
            snapshotFlow { focus.key }.collect { focus.take(ONECLIENT_FOCUS)?.let { shell.search.update(it) } }
        }
        CompositionLocalProvider(LocalShell provides shell, LocalSettingsOwner provides SettingsOwner.OneClient) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                OneClientHeader(entry.label, searchable = tree != null)
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    if (tree == null) {
                        OneClientMissing(slug)
                    } else {
                        key(revision, tree) { ConfigScreen(tree, pageKey = "polyplus-settings/$slug") }
                    }
                }
            }
        }
    }

    @Composable
    private fun OneClientHeader(title: String, searchable: Boolean) {
        SettingsPageHeader(
            title,
            "Changes apply as you make them.",
            Modifier.padding(horizontal = OneClientGutter),
            owner = SettingsOwner.OneClient,
        ) {
            if (searchable) {
                SearchField(
                    shell.search.query,
                    { shell.search.update(it) },
                    Modifier.width(OneClientSearchWidth),
                    placeholder = "Search",
                    size = ControlSize.Regular,
                )
            }
        }
    }

    @Composable
    private fun OneClientMissing(slug: String) {
        EmptyState(
            "These settings are not loaded",
            Modifier.fillMaxSize(),
            icon = "settings",
            text = "They may still be loading, or open in OneConfig instead.",
            action = {
                TextButton(
                    "Open in OneConfig",
                    { OneConfigPages.byId(PolyPlusOneConfigIntegration.settingsPageId(slug))?.let(OneConfigUI::open) },
                    style = ControlStyle.Primary,
                    size = ControlSize.Large,
                )
            },
        )
    }

    private fun save(id: String) {
        saver.execute {
            runCatching {
                val manager = ConfigManager.active()
                val tree = manager.trees().firstOrNull { it.id == id }
                if (tree != null) manager.save(tree) else manager.save(id)
            }.onFailure { logger.error("Failed to save {}", id, it) }
        }
    }
}
