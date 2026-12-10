@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.compat.resourcify

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.dediamondpro.resourcify.services.IProject
import dev.dediamondpro.resourcify.services.IService
import dev.dediamondpro.resourcify.services.IVersion
import dev.dediamondpro.resourcify.services.ProjectType
import dev.dediamondpro.resourcify.services.ServiceRegistry
import dev.dediamondpro.resourcify.services.ads.IAdProvider
import dev.dediamondpro.resourcify.services.modrinth.ModrinthAnalytics
import dev.dediamondpro.resourcify.util.DownloadManager
import dev.dediamondpro.resourcify.util.PackUtils
import java.io.File
import java.net.URI
import java.util.Base64
import java.util.concurrent.CompletableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.client.resources.language.I18n
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.MenuAction
import org.polyfrost.design.ui.components.MenuEntry
import org.polyfrost.design.ui.components.MenuHeading
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.SegmentedChips
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipBox
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.rememberFavicon
import org.polyfrost.polyplus.client.gui.rememberRemoteImage
import org.polyfrost.polyplus.client.gui.screens.packs.MenuHeight
import org.polyfrost.polyplus.client.gui.screens.packs.PackSession
import org.polyfrost.polyplus.client.gui.screens.packs.PackStoreHeader
import org.polyfrost.polyplus.client.gui.screens.packs.PackStoreImage
import org.polyfrost.polyplus.client.gui.screens.packs.PackStoreSource
import org.polyfrost.polyplus.client.gui.screens.packs.STORE_TITLE
import org.polyfrost.polyplus.client.gui.screens.packs.ShortMenus
import org.polyfrost.polyplus.client.utils.ClientPlatform

private val TYPE = ProjectType.RESOURCE_PACK
private const val SEARCH_DEBOUNCE_MILLIS = 400L
private const val PROGRESS_MILLIS = 100L
private val SidebarFrom = 480.dp
private val SidebarWidth = 144.dp
private val Gutter = 10.dp
private val RowIcon = 72.dp
private const val ROW_TAGS = 3
private const val DOWNLOAD_ICON = "assets/polyplus/ico/download.svg"
private val GameVersion: String by lazy {
    FabricLoader.getInstance().getModContainer("minecraft").map { it.metadata.version.friendlyString }.orElse("")
}

private suspend fun <T> CompletableFuture<T>.load(): Result<T> = withContext(Dispatchers.IO) { runCatching { get() } }

internal class ResourcifyStore(private val session: PackSession) {
    private val folder: File get() = session.packDir.toFile()
    private val downloads = mutableStateMapOf<URI, File>()
    private val progress = mutableStateMapOf<URI, Float>()
    private val failed = mutableStateListOf<URI>()
    private var hashes by mutableStateOf(emptySet<String>())
    private val outdated = mutableStateListOf<Update>()
    private var checking by mutableStateOf(false)
    private var checked = false

    val sources: List<PackStoreSource> = ServiceRegistry.getServices(TYPE).map(::Source)

    private class Update(val file: File, val version: IVersion, val project: IProject?)

    private inner class Source(private val service: IService) : PackStoreSource {
        override val name: String = service.getName()

        private var query by mutableStateOf("")
        private var sort by mutableStateOf(service.getSortOptions().keys.first())
        private var version by mutableStateOf("")
        private val categories = mutableStateListOf<String>()
        private val toggled = mutableStateListOf<String>()
        private val results = mutableStateListOf<IProject>()
        private var total by mutableStateOf(0)
        private var loading by mutableStateOf(false)
        private var error by mutableStateOf(false)
        private var searched: List<Any>? = null
        private var open by mutableStateOf<IProject?>(null)
        private val fetched = mutableStateMapOf<String, IVersion>()

        private val request: List<Any> get() = listOf(query.trim(), sort, version, categories.toList())

        private suspend fun search(offset: Int) {
            val wanted = request
            loading = true
            error = false
            val found = withContext(Dispatchers.IO) {
                runCatching {
                    val data = service.search(query.trim(), sort, listOfNotNull(version.ifEmpty { null }), categories.toList(), offset, TYPE)!!
                    data.projects to data.totalCount
                }
            }
            if (wanted != request) return
            found.onSuccess { (projects, count) ->
                if (offset == 0) results.clear()
                results.addAll(projects)
                total = count
                searched = wanted
            }.onFailure { error = true }
            loading = false
        }

        @Composable
        override fun ColumnScope.Browse(tabs: @Composable RowScope.() -> Unit, back: () -> Unit) {
            Watch()
            val project = open
            if (project != null) {
                Project(project) { open = null }
                return
            }
            PackStoreHeader(STORE_TITLE, back, tabs)
            val versions by produceState(emptyMap<String, String>(), service) {
                value = service.getMinecraftVersions().load().getOrDefault(emptyMap())
            }
            val groups by produceState(emptyMap<String, Map<String, String>>(), service) {
                value = service.getCategories(TYPE).load().getOrDefault(emptyMap())
            }
            val wanted = request
            val scope = rememberCoroutineScope()
            LaunchedEffect(wanted) {
                if (wanted == searched) return@LaunchedEffect
                if (searched != null) delay(SEARCH_DEBOUNCE_MILLIS)
                search(0)
            }
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
                val wide = maxWidth >= SidebarFrom
                Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (wide) Sidebar(versions, groups)
                    Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SearchRow(versions, groups, wide)
                        Ad(service)
                        Results { scope.launch { search(it) } }
                    }
                }
            }
        }

        @Composable
        private fun ColumnScope.Results(load: (Int) -> Unit) {
            val theme = PolyTheme.current
            when {
                error && results.isEmpty() -> Message("Couldn't reach $name.") { TextButton("Try again", { load(0) }) }
                results.isEmpty() -> Message(if (loading || searched == null) "Searching $name..." else "No packs match. Try fewer filters.")
                else -> {
                    val scroll = rememberScrollState()
                    ScrollContainer(scroll, Modifier.weight(1f).fillMaxWidth(), gutter = Gutter, fadingEdges = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            results.forEach { item -> key(item.getId()) { ProjectRow(item, { open = item }) { InstallTile(item, null, RowIcon) } } }
                            if (results.size < total) {
                                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    TextButton(if (loading) "Loading..." else "Show more", { load(results.size) }, enabled = !loading)
                                }
                            }
                            if (error) Text("Couldn't load more from $name.", color = theme.mutedText, style = theme.typography.small)
                        }
                    }
                }
            }
        }

        @Composable
        private fun Sidebar(versions: Map<String, String>, groups: Map<String, Map<String, String>>) {
            Column(Modifier.width(SidebarWidth).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                VersionSelect(versions, Modifier.fillMaxWidth().padding(end = Gutter))
                val scroll = rememberScrollState()
                ScrollContainer(scroll, Modifier.weight(1f).fillMaxWidth(), gutter = Gutter, fadingEdges = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (categories.isNotEmpty()) TextButton("Clear filters", { categories.clear() }, Modifier.fillMaxWidth(), size = ControlSize.Compact)
                        groups.entries.forEachIndexed { index, (group, options) -> FilterGroup(group, options, (index == 0) != (group in toggled)) }
                    }
                }
            }
        }

        @Composable
        private fun FilterGroup(group: String, options: Map<String, String>, expanded: Boolean) {
            val theme = PolyTheme.current
            Column(Modifier.fillMaxWidth().card(8.dp).padding(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(PolyTheme.shape(6.dp)).clickable { if (!toggled.remove(group)) toggled.add(group) }.padding(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(I18n.get(group), Modifier.weight(1f), style = theme.typography.small, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val picked = options.keys.count { it in categories }
                    if (!expanded && picked > 0) Text("$picked", color = PolyTheme.accent, style = theme.typography.small)
                    Icon(if (expanded) "up" else "down", null, Modifier.size(10.dp), theme.mutedText)
                }
                if (!expanded) return@Column
                options.forEach { (id, label) ->
                    val on = id in categories
                    Text(
                        I18n.get(label),
                        Modifier.fillMaxWidth().clip(PolyTheme.shape(6.dp))
                            .background(if (on) PolyTheme.accent.copy(alpha = 0.16f) else Color.Transparent)
                            .selectable(selected = on, role = Role.Checkbox) { if (!categories.remove(id)) categories.add(id) }
                            .padding(horizontal = 6.dp, vertical = 4.dp),
                        color = if (on) PolyTheme.accent else theme.mutedText,
                        style = theme.typography.small,
                    )
                }
            }
        }

        @Composable
        private fun VersionSelect(versions: Map<String, String>, modifier: Modifier) {
            ShortMenus {
                Select(version, listOf("") + versions.keys, { version = it }, modifier, label = { if (it.isEmpty()) "Any version" else versions[it] ?: it }, size = ControlSize.Regular)
            }
        }

        @Composable
        private fun SearchRow(versions: Map<String, String>, groups: Map<String, Map<String, String>>, wide: Boolean) {
            val sorts = service.getSortOptions()
            var menu by remember { mutableStateOf(false) }
            Row(Modifier.fillMaxWidth().padding(end = Gutter), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                SearchField(query, { query = it }, Modifier.weight(1f), placeholder = "Search $name resource packs", size = ControlSize.Regular)
                Select(sort, sorts.keys.toList(), { sort = it }, Modifier.widthIn(min = 110.dp, max = 140.dp), label = { I18n.get(sorts[it] ?: it) }, size = ControlSize.Regular)
                if (wide) return@Row
                VersionSelect(versions, Modifier.widthIn(min = 100.dp, max = 120.dp))
                Box {
                    TextButton(if (categories.isEmpty()) "Filters" else "Filters ${categories.size}", { menu = !menu })
                    val entries = if (!menu) emptyList() else buildList<MenuEntry> {
                        if (categories.isNotEmpty()) add(MenuAction("Clear filters", { categories.clear() }))
                        groups.forEach { (group, options) ->
                            add(MenuHeading(I18n.get(group)))
                            options.forEach { (id, label) ->
                                add(MenuAction(I18n.get(label), { if (!categories.remove(id)) categories.add(id) }, checked = id in categories))
                            }
                        }
                    }
                    DropdownMenu(menu, { menu = false }, entries, placement = Placement.BelowEnd, maxHeight = MenuHeight)
                }
            }
        }

        @Composable
        private fun InstallTile(project: IProject, known: IVersion?, side: Dp) {
            val theme = PolyTheme.current
            val scope = rememberCoroutineScope()
            var fetching by remember(project) { mutableStateOf(false) }
            val version = known ?: fetched[project.getBrowserUrl()]
            val url = version?.getDownloadUrl()
            val website = when {
                !project.canBeInstalled() -> project.getBrowserUrl()
                version != null && url == null -> version.getViewUrl().toString()
                else -> null
            }
            val running = url?.let { progress[it] } ?: if (fetching) 0f else null
            val installed = version != null && version.getSha1() in hashes
            val (icon, label) = when {
                website != null -> "external-link" to "Get it on the website"
                installed -> "tick" to "Installed"
                url != null && url in failed -> "refresh" to "Retry"
                else -> DOWNLOAD_ICON to "Install"
            }
            ActionTile(side, icon, label, running, !installed, if (installed) PolyTheme.accent else theme.textColor) {
                when {
                    website != null -> ClientPlatform.openUri(website)
                    version != null -> install(version)
                    else -> {
                        fetching = true
                        scope.launch {
                            project.getVersions().load().getOrNull()?.let(::best)?.let {
                                fetched[project.getBrowserUrl()] = it
                                install(it)
                            }
                            fetching = false
                        }
                    }
                }
            }
        }

        @Composable
        private fun ColumnScope.Project(project: IProject, back: () -> Unit) {
            val theme = PolyTheme.current
            var tab by remember(project) { mutableStateOf("About") }
            val versions by produceState<Result<List<IVersion>>?>(null, project) { value = project.getVersions().load() }
            val description by produceState<String?>(null, project) { value = project.getDescription().load().map(::readable).getOrDefault("") }
            val gallery by produceState(emptyList<String>(), project) {
                value = project.getGalleryImages().load().map { images -> images.mapNotNull { it.thumbnailUrl } }.getOrDefault(emptyList())
            }
            PackStoreHeader(project.getName(), back) {
                TextButton("Open page", "external-link", { ClientPlatform.openUri(project.getBrowserUrl()) }, contentDescription = "Open this pack on $name")
            }
            Row(Modifier.fillMaxWidth().padding(end = Gutter), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                PackStoreImage(rememberRemoteImage(project.getIconUrl()?.toString()), RowIcon)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(project.getSummary(), style = theme.typography.body)
                    Text("by ${project.getAuthor()}", color = theme.mutedText, style = theme.typography.small)
                }
                versions?.getOrNull()?.let(::best)?.let { InstallTile(project, it, RowIcon) }
            }
            SegmentedChips(listOf("About", "Versions"), tab, { tab = it })
            val scroll = rememberScrollState()
            ScrollContainer(scroll, Modifier.weight(1f).fillMaxWidth(), gutter = Gutter, fadingEdges = true) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (tab == "About") {
                        if (gallery.isNotEmpty()) {
                            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                gallery.forEach { url -> Picture(url) }
                            }
                        }
                        Text(description ?: "Loading...", color = theme.textColorSecondary, style = theme.typography.small)
                    } else {
                        val loaded = versions
                        when {
                            loaded == null -> Text("Loading...", color = theme.mutedText, style = theme.typography.small)
                            loaded.isFailure -> Text("Couldn't load versions from $name.", color = theme.mutedText, style = theme.typography.small)
                            else -> loaded.getOrThrow().forEach { VersionRow(it) }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun Picture(url: String) {
        val bitmap = rememberRemoteImage(url) ?: return
        androidx.compose.foundation.Image(bitmap, null, Modifier.height(120.dp).width(120.dp * bitmap.width / bitmap.height.coerceAtLeast(1)).clip(PolyTheme.shape(8.dp)))
    }

    @Composable
    private fun ProjectRow(project: IProject, onOpen: (() -> Unit)?, update: String? = null, tile: @Composable () -> Unit) {
        val theme = PolyTheme.current
        val tags by produceState(emptyList<String>(), project) {
            value = project.getCategories().load().getOrDefault(emptyList())
        }
        val author by produceState(project.getAuthor(), project) {
            value = project.getAuthor().ifEmpty {
                project.getMembers().load()
                project.getAuthor()
            }
        }
        Row(
            Modifier.fillMaxWidth().card(10.dp).clip(PolyTheme.shape(10.dp)).clickable(enabled = onOpen != null) { onOpen?.invoke() }.padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PackStoreImage(rememberRemoteImage(project.getIconUrl()?.toString()), RowIcon)
            Column(Modifier.weight(1f).height(RowIcon), verticalArrangement = Arrangement.SpaceBetween) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(project.getName(), Modifier.weight(1f, fill = false).alignByBaseline(), style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (author.isNotEmpty()) Text("by $author", Modifier.alignByBaseline(), color = theme.mutedText, style = theme.typography.caption, maxLines = 1)
                }
                Summary(project.getSummary())
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (update != null) Tag("New: $update")
                    tags.take(ROW_TAGS).forEach { Tag(I18n.get(it)) }
                    if (tags.size > ROW_TAGS) Tag("+${tags.size - ROW_TAGS}")
                }
            }
            tile()
        }
    }

    @Composable
    private fun Summary(text: String) {
        var cut by remember(text) { mutableStateOf(false) }
        Text(
            text,
            Modifier.fillMaxWidth().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }.drawWithContent {
                drawContent()
                if (cut) {
                    val fade = Brush.horizontalGradient(listOf(Color.Black, Color.Black.copy(alpha = 0.25f)), startX = size.width * 0.6f, endX = size.width)
                    drawRect(fade, topLeft = Offset(0f, size.height / 2), blendMode = BlendMode.DstIn)
                }
            },
            color = PolyTheme.current.textColorSecondary,
            style = PolyTheme.current.typography.small,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { cut = it.hasVisualOverflow },
        )
    }

    @Composable
    private fun Tag(text: String) {
        val theme = PolyTheme.current
        Text(
            text,
            Modifier.clip(PolyTheme.shape(8.dp)).background(theme.textColor.copy(alpha = 0.1f)).padding(horizontal = 6.dp, vertical = 1.dp),
            color = theme.textColorSecondary,
            style = theme.typography.caption,
            maxLines = 1,
        )
    }

    @Composable
    private fun ActionTile(side: Dp, icon: String, label: String, running: Float?, enabled: Boolean, tint: Color, onClick: () -> Unit) {
        val theme = PolyTheme.current
        val fill by animateFloatAsState(running ?: 0f, tween(PROGRESS_MILLIS.toInt(), easing = LinearEasing))
        TooltipBox(label.takeIf { running == null }) {
            Box(
                Modifier.size(side).clip(PolyTheme.shape(8.dp)).background(theme.textColor.copy(alpha = 0.1f))
                    .clickable(enabled = running == null && enabled, onClickLabel = label, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                if (running == null) {
                    Icon(icon, null, Modifier.size(side * 0.4f), tint)
                } else {
                    val percent = "${(running * 100).toInt()}%"
                    Text(percent, style = theme.typography.body)
                    Box(
                        Modifier.matchParentSize()
                            .drawWithContent { clipRect(top = size.height * (1f - fill)) { this@drawWithContent.drawContent() } }
                            .background(PolyTheme.accent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(percent, color = Color.White, style = theme.typography.body)
                    }
                }
            }
        }
    }

    @Composable
    private fun VersionRow(version: IVersion) {
        val theme = PolyTheme.current
        Row(Modifier.fillMaxWidth().card(8.dp).padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(version.getName(), style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val games = version.getMinecraftVersions()
                val range = if (GameVersion in games) "Made for $GameVersion" else "Not made for $GameVersion, latest listed is ${games.lastOrNull().orEmpty()}"
                Text("$range · ${size(version.getFileSize())}", color = theme.mutedText, style = theme.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Install(version, Modifier.width(96.dp))
        }
    }

    @Composable
    private fun Install(version: IVersion, modifier: Modifier) {
        val url = version.getDownloadUrl()
        val running = url?.let { progress[it] }
        when {
            url == null -> TextButton("On website", { ClientPlatform.openUri(version.getViewUrl()) }, modifier, size = ControlSize.Compact)
            running != null -> Box(modifier.height(ControlSize.Compact.height), contentAlignment = Alignment.Center) { ProgressBar(running, Modifier.fillMaxWidth()) }
            version.getSha1() in hashes -> TextButton("Installed", {}, modifier, enabled = false, size = ControlSize.Compact)
            else -> TextButton(if (url in failed) "Retry" else "Install", { install(version) }, modifier, style = ControlStyle.Primary, size = ControlSize.Compact)
        }
    }

    @Composable
    private fun Ad(service: IService) {
        val provider: IAdProvider = remember(service) { service.getAdProvider() } ?: return
        val ad by produceState<IAdProvider.IAd?>(null, service) {
            value = if (provider.isAdAvailable()) provider.get().load().getOrNull() else null
        }
        val shown = ad ?: return
        val theme = PolyTheme.current
        val image = rememberFavicon(remember(shown) { runCatching { Base64.getDecoder().decode(shown.getImageBase64().orEmpty().substringAfter("base64,")) }.getOrNull() })
        Row(
            Modifier.fillMaxWidth().padding(end = Gutter).card(8.dp).clip(PolyTheme.shape(8.dp)).clickable { ClientPlatform.openUri(shown.getUrl()) }.padding(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PackStoreImage(image, 28.dp)
            Text(shown.getText(), Modifier.weight(1f), style = theme.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("Ad", color = theme.mutedText, style = theme.typography.caption)
        }
    }

    @Composable
    private fun Watch() {
        LaunchedEffect(this) {
            hashes = readHashes()
            while (true) {
                delay(PROGRESS_MILLIS)
                var finished = false
                downloads.keys.toList().forEach { url ->
                    val value = DownloadManager.getProgress(url)
                    if (value != null) {
                        progress[url] = value
                    } else {
                        if (downloads.remove(url)?.exists() != true) failed.add(url)
                        progress.remove(url)
                        finished = true
                    }
                }
                if (finished) hashes = readHashes()
            }
        }
    }

    private suspend fun readHashes(): Set<String> = withContext(Dispatchers.IO) {
        runCatching { PackUtils.getPackHashes(folder).toSet() }.getOrDefault(emptySet())
    }

    private fun best(versions: List<IVersion>): IVersion? =
        versions.firstOrNull { GameVersion in it.getMinecraftVersions() } ?: versions.firstOrNull()

    private fun target(version: IVersion): File {
        val named = File(folder, File(version.getFileName()).name)
        if (!named.exists()) return named
        return generateSequence(2) { it + 1 }
            .map { File(folder, "${named.nameWithoutExtension} ($it).${named.extension}") }
            .first { !it.exists() }
    }

    private fun install(version: IVersion, reason: ModrinthAnalytics.DownloadReason = ModrinthAnalytics.DownloadReason.STANDALONE, done: (File) -> Unit = {}) {
        val url = version.getDownloadUrl() ?: return
        if (url in downloads) return
        val file = target(version)
        failed.remove(url)
        downloads[url] = file
        progress[url] = 0f
        DownloadManager.download(file, version.getSha1(), url, TYPE.shouldExtract, reason) {
            Minecraft.getInstance().execute { done(file) }
        }
    }

    private suspend fun check() {
        checking = true
        val found = withContext(Dispatchers.IO) {
            val files = runCatching { PackUtils.getPackFiles(folder) }.getOrDefault(emptyList())
            val current = runCatching { PackUtils.getPackHashes(folder).toSet() }.getOrDefault(emptySet())
            ServiceRegistry.getServices(TYPE).flatMap { service ->
                runCatching {
                    val newer = service.getUpdates(files, TYPE).get().entries
                        .mapNotNull { (file, version) -> if (version == null || version.getSha1() in current) null else file to version }
                    val projects = runCatching { service.getProjectsFromIds(newer.map { it.second.getProjectId() }) }.getOrDefault(emptyMap())
                    newer.map { (file, version) -> Update(file, version, projects[version.getProjectId()]) }
                }.getOrDefault(emptyList())
            }.distinctBy { it.file }
        }
        outdated.clear()
        outdated.addAll(found)
        checking = false
        checked = true
    }

    private fun update(update: Update) {
        install(update.version, ModrinthAnalytics.DownloadReason.UPDATE) { replacement ->
            if (!replacement.exists()) return@install
            session.replacePack(update.file.toPath(), replacement.toPath())
            outdated.remove(update)
        }
    }

    @Composable
    fun ColumnScope.Updates(back: () -> Unit) {
        Watch()
        val theme = PolyTheme.current
        LaunchedEffect(this@ResourcifyStore) { if (!checked && !checking) check() }
        PackStoreHeader("Update packs", back) {
            TextButton("Update all", { outdated.toList().forEach(::update) }, enabled = outdated.isNotEmpty() && downloads.isEmpty(), style = ControlStyle.Primary)
        }
        when {
            checking -> Message("Looking for updates...")
            outdated.isEmpty() -> Message("Your packs from Modrinth and CurseForge are up to date.")
            else -> {
                val scroll = rememberScrollState()
                ScrollContainer(scroll, Modifier.weight(1f).fillMaxWidth(), gutter = Gutter, fadingEdges = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        outdated.forEach { entry ->
                            val url = entry.version.getDownloadUrl()
                            val running = url?.let { progress[it] }
                            val tile = @Composable {
                                val failure = url != null && url in failed
                                ActionTile(RowIcon, if (failure) "refresh" else DOWNLOAD_ICON, if (failure) "Retry" else "Update", running, true, theme.textColor) { update(entry) }
                            }
                            val project = entry.project
                            if (project != null) {
                                ProjectRow(project, null, entry.version.getVersionNumber(), tile)
                            } else {
                                Row(Modifier.fillMaxWidth().card(10.dp).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(entry.file.name, Modifier.weight(1f), style = theme.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    tile()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun ColumnScope.Message(text: String, action: @Composable () -> Unit = {}) {
        Column(Modifier.weight(1f).fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically)) {
            Text(text, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.body, textAlign = TextAlign.Center)
            action()
        }
    }

    private fun size(bytes: Long): String =
        if (bytes >= 1_000_000) "%.1f MB".format(bytes / 1_000_000.0) else "${bytes / 1000} KB"

    private fun readable(markdown: String): String = markdown
        .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
        .replace(Regex("!\\[[^\\]]*]\\([^)]*\\)"), "")
        .replace(Regex("\\[([^\\]]*)]\\([^)]*\\)"), "$1")
        .replace(Regex("<(br|/p|/h\\d|/li|/div)[^>]*>", RegexOption.IGNORE_CASE), "\n")
        .replace(Regex("<[^>]+>"), "")
        .replace(Regex("(?m)^\\s{0,3}(#{1,6}|>)\\s*"), "")
        .replace(Regex("(?m)^\\s*([-*_]\\s*){3,}$"), "")
        .replace("**", "")
        .replace("__", "")
        .replace("`", "")
        .replace("&nbsp;", " ")
        .replace("&amp;", "&")
        .replace(Regex("[ \\t]+\n"), "\n")
        .replace(Regex("\n{3,}"), "\n\n")
        .trim()
}
