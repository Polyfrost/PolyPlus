@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.packs

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
//? if resourcify {
import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.compat.resourcify.ResourcifyStore
//?}

internal enum class PackStorePage { Browse, Updates }

internal interface PackStoreSource {
    val name: String

    @Composable
    fun ColumnScope.Browse(tabs: @Composable RowScope.() -> Unit, back: () -> Unit)
}

internal class PackStore(private val session: PackSession) {
    val sources: List<PackStoreSource>
    val updates: (@Composable ColumnScope.(back: () -> Unit) -> Unit)?
    private var chosen by mutableIntStateOf(0)

    init {
        var found = emptyList<PackStoreSource>()
        var update: (@Composable ColumnScope.(() -> Unit) -> Unit)? = null
        //? if resourcify {
        if (session.resources && FabricLoader.getInstance().isModLoaded("resourcify")) {
            runCatching {
                val resourcify = ResourcifyStore(session)
                found = found + resourcify.sources
                update = { back -> with(resourcify) { Updates(back) } }
            }
        }
        //?}
        sources = found
        updates = update
    }

    val available: Boolean get() = sources.isNotEmpty()

    @Composable
    fun Content(modifier: Modifier = Modifier) {
        val back = { session.store = null }
        Column(modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (session.store == PackStorePage.Updates) {
                updates?.invoke(this, back)
                return@Column
            }
            val source = sources.getOrNull(chosen) ?: return@Column
            key(source) {
                with(source) {
                    Browse(
                        {
                            if (sources.size > 1) {
                                sources.forEachIndexed { index, entry ->
                                    Chip(entry.name, index == chosen, { chosen = index }, size = ControlSize.Compact)
                                }
                            }
                        },
                        back,
                    )
                }
            }
        }
    }
}

internal const val STORE_TITLE = "Get packs"
internal val MenuHeight = 220.dp

@Composable
internal fun PackStoreHeader(title: String, onBack: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(end = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        IconButton("left-arrow", "Back", onBack, style = IconButtonStyle.Framed)
        Text(title, Modifier.weight(1f).padding(start = 4.dp), style = PolyTheme.current.typography.title, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        actions()
    }
}

@Composable
internal fun ShortMenus(content: @Composable () -> Unit) {
    val window = LocalWindowInfo.current
    val height = with(LocalDensity.current) { (MenuHeight + 32.dp).roundToPx() }
    val short = object : WindowInfo by window {
        override val containerSize get() = IntSize(window.containerSize.width, minOf(window.containerSize.height, height))
    }
    CompositionLocalProvider(LocalWindowInfo provides short, content = content)
}

@Composable
internal fun PackStoreImage(bitmap: ImageBitmap?, size: Dp, modifier: Modifier = Modifier) {
    val theme = PolyTheme.current
    Box(modifier.size(size).clip(PolyTheme.shape(8.dp)).background(theme.componentBackground), contentAlignment = Alignment.Center) {
        if (bitmap != null) {
            Image(bitmap, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        } else {
            Icon("paintbrush", null, Modifier.size(size * 0.5f), theme.textColorSecondary)
        }
    }
}
