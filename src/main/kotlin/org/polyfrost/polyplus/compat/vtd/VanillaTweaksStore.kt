@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.compat.vtd

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.future.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import me.bymartrixx.vtd.VTDMod
import me.bymartrixx.vtd.data.Category
import me.bymartrixx.vtd.data.DownloadPackRequestData
import me.bymartrixx.vtd.data.RpCategories
import me.bymartrixx.vtd.data.SharePackRequestData
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SearchField
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.RemoteImageCache
import org.polyfrost.polyplus.client.gui.lobbyshell.card
import org.polyfrost.polyplus.client.gui.screens.packs.PackItem
import org.polyfrost.polyplus.client.gui.screens.packs.PackSession
import org.polyfrost.polyplus.client.gui.screens.packs.PackStoreHeader
import org.polyfrost.polyplus.client.gui.screens.packs.PackStoreSource
import org.polyfrost.polyplus.client.gui.screens.packs.STORE_TITLE
import org.polyfrost.polyplus.client.gui.screens.packs.ShortMenus
import org.polyfrost.polyplus.client.gui.screens.packs.VANILLA_TWEAKS
import org.polyfrost.polyplus.client.gui.screens.packs.dismissVanillaTweaksHint
import me.bymartrixx.vtd.data.Pack as Tweak

private const val MAX_COLUMNS = 6
private const val PREVIEW_WAIT_MILLIS = 1000L
private val TileMinWidth = 72.dp
private val Gap = 6.dp
private val PanelFrom = 600.dp
private val WidePanel = 200.dp
private val NarrowPanel = 150.dp
private val Tag = Regex("<(/?)([a-z]+)([^>]*)>")
private val HexColor = Regex("#([0-9a-fA-F]{6})")

private class Pick(val category: Category, val tweak: Tweak)

internal class VanillaTweaksStore(private val session: PackSession) : PackStoreSource {
    override val name = VANILLA_TWEAKS

    private var catalog by mutableStateOf<RpCategories?>(VTDMod.rpCategories)
    private var failed by mutableStateOf(false)
    private var query by mutableStateOf("")
    private val open = mutableStateListOf<String>()
    private val picks = mutableStateListOf<Pick>()
    private val icons = mutableMapOf<String, ImageBitmap>()
    private var preview by mutableStateOf<Tweak?>(null)
    private var packName by mutableStateOf("")
    private var busy by mutableStateOf(false)
    private var status by mutableStateOf("")

    init {
        catalog?.categories?.firstOrNull()?.let { open.add(it.name) }
    }

    @Composable
    override fun ColumnScope.Browse(tabs: @Composable RowScope.() -> Unit, back: () -> Unit) {
        LaunchedEffect(Unit) { dismissVanillaTweaksHint() }
        PackStoreHeader(STORE_TITLE, back, tabs)
        val scope = rememberCoroutineScope()
        val data = catalog
        if (data == null) {
            LaunchedEffect(Unit) { load() }
            Column(Modifier.weight(1f).fillMaxWidth(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(if (failed) "Couldn't reach Vanilla Tweaks." else "Loading Vanilla Tweaks...", color = PolyTheme.current.mutedText)
                if (failed) TextButton("Try again", { scope.launch { load() } })
            }
            return
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth()) {
            val panel = if (maxWidth >= PanelFrom) WidePanel else NarrowPanel
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchField(query, { query = it }, Modifier.fillMaxWidth().padding(end = 10.dp), placeholder = "Search Vanilla Tweaks packs", size = ControlSize.Regular)
                    Sections(data)
                }
                Panel(data, Modifier.width(panel).fillMaxHeight().padding(end = 10.dp))
            }
        }
    }

    private suspend fun load() {
        failed = false
        withContext(Dispatchers.IO) { runCatching { VTDMod.loadRpCategories() } }
        catalog = VTDMod.rpCategories
        catalog?.categories?.firstOrNull()?.let { open.add(it.name) }
        failed = catalog == null
    }

    private fun matching(category: Category): List<Tweak> = category.packs.orEmpty().filter {
        query.isBlank() || it.name.contains(query.trim(), true) || it.description.replace(Tag, " ").contains(query.trim(), true)
    }

    @Composable
    private fun ColumnScope.Sections(data: RpCategories) {
        val shown = data.categories.filter { category ->
            matching(category).isNotEmpty() || category.subCategories.orEmpty().any { matching(it).isNotEmpty() }
        }
        if (shown.isEmpty()) {
            Text("No packs match your search.", color = PolyTheme.current.mutedText)
            return
        }
        ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth(), gutter = 10.dp, fadingEdges = true) {
            Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                shown.forEach { category -> key(category.name) { Section(category) } }
            }
        }
    }

    @Composable
    private fun Section(category: Category) {
        val theme = PolyTheme.current
        val expanded = query.isNotBlank() || category.name in open
        val count = picks.count { it.category === category || (it.category as? Category.SubCategory)?.parent === category }
        Row(
            Modifier.fillMaxWidth().card(8.dp).clip(PolyTheme.shape(8.dp))
                .clickable { if (!open.remove(category.name)) open.add(category.name) }
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(category.name, Modifier.weight(1f), style = theme.typography.body)
            if (count > 0) Text("$count picked", color = PolyTheme.accent, style = theme.typography.small)
            Icon(if (expanded) "up" else "down", if (expanded) "Collapse" else "Expand", Modifier.size(10.dp), theme.mutedText)
        }
        if (!expanded) return
        Packs(category)
        category.subCategories.orEmpty().filter { matching(it).isNotEmpty() }.forEach { sub ->
            Text(sub.name, Modifier.padding(top = 4.dp), color = theme.mutedText, style = theme.typography.small)
            Packs(sub)
        }
    }

    @Composable
    private fun Packs(category: Category) {
        val tweaks = matching(category)
        if (tweaks.isEmpty()) return
        category.warning?.let {
            Markup(it.text, Modifier.fillMaxWidth().clip(PolyTheme.shape(8.dp)).background(PolyTheme.accent.copy(alpha = 0.14f)).padding(10.dp))
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val columns = ((maxWidth + Gap) / (TileMinWidth + Gap)).toInt().coerceIn(2, MAX_COLUMNS)
            Column(verticalArrangement = Arrangement.spacedBy(Gap)) {
                tweaks.chunked(columns).forEach { row ->
                    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Gap)) {
                        row.forEach { tweak -> key(tweak.id) { Tile(category, tweak, Modifier.weight(1f).fillMaxHeight()) } }
                        repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    @Composable
    private fun Tile(category: Category, tweak: Tweak, modifier: Modifier) {
        val theme = PolyTheme.current
        val selected = picks.any { it.tweak.id == tweak.id }
        val interaction = remember { MutableInteractionSource() }
        val hovered by interaction.collectIsHoveredAsState()
        LaunchedEffect(hovered) {
            if (hovered) {
                delay(150)
                preview = tweak
            }
        }
        Column(
            modifier.card(8.dp).clip(PolyTheme.shape(8.dp))
                .background(if (selected) PolyTheme.accent.copy(alpha = 0.22f) else theme.componentBackground)
                .border(
                    if (selected) 2.dp else 0.dp,
                    when {
                        !selected -> theme.componentBackground
                        overlaps(tweak) -> theme.warning
                        else -> PolyTheme.accent
                    },
                    PolyTheme.shape(8.dp),
                )
                .hoverable(interaction)
                .selectable(selected = selected, role = Role.Checkbox) { toggle(category, tweak) }
                .padding(horizontal = 3.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Picture(rememberIcon(iconUrl(tweak)), Modifier.size(52.dp))
            Text(tweak.name, Modifier.fillMaxWidth(), style = theme.typography.caption, textAlign = TextAlign.Center)
        }
    }

    @Composable
    private fun Markup(html: String, modifier: Modifier = Modifier) {
        val theme = PolyTheme.current
        val text = buildAnnotatedString {
            var from = 0
            var styles = 0
            Tag.findAll(html).forEach { tag ->
                append(html.substring(from, tag.range.first))
                from = tag.range.last + 1
                val (closing, name, attributes) = tag.destructured
                if (name == "br") {
                    append('\n')
                } else if (closing.isEmpty()) {
                    pushStyle(
                        when (name) {
                            "b" -> SpanStyle(fontWeight = FontWeight.Bold)
                            "i" -> SpanStyle(fontStyle = FontStyle.Italic)
                            "u" -> SpanStyle(textDecoration = TextDecoration.Underline)
                            else -> HexColor.find(attributes)?.let {
                                SpanStyle(color = lerp(Color(0xFF000000 or it.groupValues[1].toLong(16)), theme.textColor, 0.3f))
                            } ?: SpanStyle()
                        },
                    )
                    styles++
                } else if (styles > 0) {
                    pop()
                    styles--
                }
            }
            append(html.substring(from))
        }
        BasicText(text, modifier, theme.typography.caption.copy(color = theme.textColor, fontFamily = theme.fontFamily))
    }

    @Composable
    private fun rememberIcon(url: String): ImageBitmap? =
        produceState(icons[url], url) {
            value = icons[url] ?: RemoteImageCache.get(url)?.also { icons[url] = it }
        }.value

    @Composable
    private fun Picture(bitmap: ImageBitmap?, modifier: Modifier, placeholder: Boolean = true) {
        Box(modifier, contentAlignment = Alignment.Center) {
            if (bitmap != null) {
                Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
            } else if (placeholder) {
                Icon("paintbrush", null, Modifier.size(20.dp), PolyTheme.current.textColorSecondary)
            }
        }
    }

    @Composable
    private fun Preview(tweak: Tweak?, modifier: Modifier) {
        val base = tweak?.let { "${VTDMod.BASE_URL}/assets/resources/previews/resourcepacks/${VTDMod.VT_VERSION}/${it.id}" }
        val frames by produceState(base?.let(VanillaTweaksPreviews::cached), base) {
            value = base?.let(VanillaTweaksPreviews::cached)
            if (base == null || value != null) return@produceState
            val loading = async { VanillaTweaksPreviews.load(base) }
            value = withTimeoutOrNull(PREVIEW_WAIT_MILLIS) { loading.await() } ?: emptyList()
            value = loading.await()
        }
        var index by remember(frames) { mutableIntStateOf(0) }
        LaunchedEffect(frames) {
            val animation = frames?.takeIf { it.size > 1 } ?: return@LaunchedEffect
            while (true) {
                delay(animation[index].millis)
                index = (index + 1) % animation.size
            }
        }
        val icon = tweak?.let { rememberIcon(iconUrl(it)) }
        val shown = frames
        Picture(
            if (shown?.isEmpty() == true) icon else shown?.getOrNull(index)?.bitmap,
            modifier.clip(PolyTheme.shape(4.dp)).background(PolyTheme.current.componentBackground),
            placeholder = shown?.isEmpty() == true || tweak == null,
        )
    }

    @Composable
    private fun Panel(data: RpCategories, modifier: Modifier) {
        val theme = PolyTheme.current
        val scope = rememberCoroutineScope()
        BoxWithConstraints(modifier.card(10.dp).padding(8.dp)) {
            val compact = maxHeight < 400.dp
            val pictureHeight = min(maxWidth / 1.8f, maxHeight * if (compact) 0.13f else 0.22f)
            val descriptionHeight = maxHeight * if (compact) 0.13f else 0.3f
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 6.dp)) {
                val shown = preview
                if (shown == null && picks.isEmpty()) {
                    Column(
                        Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon("paintbrush", null, Modifier.size(28.dp), theme.textColorSecondary)
                        Text("Hover a pack to preview it", Modifier.fillMaxWidth(), style = theme.typography.small, textAlign = TextAlign.Center)
                        Text("Pick packs to build your own.", Modifier.fillMaxWidth(), color = theme.mutedText, style = theme.typography.caption, textAlign = TextAlign.Center)
                        if (status.isNotEmpty()) Text(status, Modifier.fillMaxWidth(), color = theme.mutedText, style = theme.typography.caption, textAlign = TextAlign.Center)
                    }
                } else {
                    Preview(shown, Modifier.fillMaxWidth().height(pictureHeight))
                    Text(shown?.name ?: "Hover a pack to preview it", style = theme.typography.small)
                    if (shown != null) {
                        val scroll = key(shown.id) { rememberScrollState() }
                        ScrollContainer(scroll, Modifier.fillMaxWidth().heightIn(max = descriptionHeight), gutter = 6.dp, fadingEdges = true) {
                            Markup(shown.description)
                        }
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 2.dp).height(1.dp).background(theme.mutedText.copy(alpha = 0.4f)))
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Your pack", Modifier.weight(1f), style = theme.typography.small)
                        Text("${picks.size} picked", color = theme.mutedText, style = theme.typography.caption)
                    }
                    if (picks.any { overlaps(it.tweak) }) Text("Highlighted picks overlap.", color = theme.warning, style = theme.typography.caption)
                    ScrollContainer(rememberScrollState(), Modifier.weight(1f).fillMaxWidth(), gutter = 6.dp, fadingEdges = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (status.isNotEmpty()) Text(status, color = theme.mutedText, style = theme.typography.caption)
                            if (picks.isEmpty()) Text("Pick packs to build your own.", color = theme.mutedText, style = theme.typography.caption)
                            picks.toList().forEach { pick ->
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Text(pick.tweak.name, Modifier.weight(1f), color = if (overlaps(pick.tweak)) theme.warning else theme.textColor, style = theme.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    IconButton("close", "Remove ${pick.tweak.name}", { picks.remove(pick) })
                                }
                            }
                        }
                    }
                }
                val editable = (session.selected() + session.available()).filter { it.file != null && "vanillatweaks.net" in it.description }
                if (editable.isNotEmpty()) {
                    ShortMenus {
                        Select<PackItem?>(null, editable, { item -> if (item != null) scope.launch { edit(data, item) } }, Modifier.fillMaxWidth(), label = { it?.title?.removeSuffix(".zip").orEmpty() }, placeholder = "Edit a pack", size = ControlSize.Compact)
                    }
                }
                TextField(packName, { packName = it }, Modifier.fillMaxWidth(), placeholder = "Pack name", maxLength = 64, size = ControlSize.Regular)
                TextButton(
                    when {
                        busy -> "Working..."
                        picks.isEmpty() -> "Download"
                        picks.size == 1 -> "Download 1 pack"
                        else -> "Download ${picks.size} packs"
                    },
                    ::download,
                    Modifier.fillMaxWidth(),
                    style = ControlStyle.Primary,
                    enabled = !busy && picks.isNotEmpty(),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton("Share", ::share, Modifier.weight(1f), enabled = !busy && picks.isNotEmpty(), size = ControlSize.Compact)
                    TextButton("Clear", { picks.clear() }, Modifier.weight(1f), enabled = picks.isNotEmpty(), size = ControlSize.Compact)
                }
            }
        }
    }

    private fun iconUrl(tweak: Tweak) = "${VTDMod.BASE_URL}/assets/resources/icons/resourcepacks/${VTDMod.VT_VERSION}/${tweak.icon}.png"

    private fun overlaps(tweak: Tweak) = picks.any {
        it.tweak.id != tweak.id && (!tweak.isCompatible(it.tweak) || !it.tweak.isCompatible(tweak))
    }

    private fun toggle(category: Category, tweak: Tweak) {
        preview = tweak
        status = ""
        if (!picks.removeAll { it.tweak.id == tweak.id }) picks.add(Pick(category, tweak))
    }

    private suspend fun edit(data: RpCategories, item: PackItem) {
        val ids = runCatching { VTDMod.readResourcePackData(item.pack).await() }.getOrDefault(emptyList())
        if (ids.isEmpty()) {
            status = "Couldn't read the picks in that pack."
            return
        }
        picks.clear()
        ids.mapNotNull(data::findPack).forEach { tweak -> data.getCategory(tweak)?.let { picks.add(Pick(it, tweak)) } }
        packName = item.file?.fileName?.toString()?.removeSuffix(".zip").orEmpty()
        status = "Download to update $packName."
    }

    private fun download() {
        val fileName = packName.trim().replace(Regex("""[\\/:*?"<>|]"""), "").removeSuffix(".zip").ifEmpty { null }
        val request = DownloadPackRequestData.create(picks.groupBy({ it.category }, { it.tweak }))
        busy = true
        status = ""
        VTDMod.executePackDownload(request, {}, session.packDir, fileName).whenCompleteAsync({ done, error ->
            busy = false
            status = if (error == null && done == true) "Added to your resource packs." else "Download failed. Try again."
            session.refresh()
        }, Minecraft.getInstance())
    }

    private fun share() {
        val ids = picks.groupBy({ it.category.id }, { it.tweak.id })
        busy = true
        status = ""
        VTDMod.executeShare(SharePackRequestData("resourcepacks", VTDMod.VT_VERSION, ids)).whenCompleteAsync({ code, error ->
            busy = false
            status = if (error == null && code != null) {
                Minecraft.getInstance().keyboardHandler.clipboard = "${VTDMod.BASE_URL}/share#$code"
                "Share link copied."
            } else {
                "Couldn't make a share link."
            }
        }, Minecraft.getInstance())
    }
}
