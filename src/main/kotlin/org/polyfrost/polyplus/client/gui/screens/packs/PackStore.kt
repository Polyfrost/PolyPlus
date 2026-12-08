@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.screens.packs

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.IconButtonStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.PolyPlusConfig
//? if resourcify || vtd
import net.fabricmc.loader.api.FabricLoader
//? if resourcify
import org.polyfrost.polyplus.compat.resourcify.ResourcifyStore
//? if vtd
/*import org.polyfrost.polyplus.compat.vtd.VanillaTweaksStore*/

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
        //? if vtd {
        /*if (session.resources && FabricLoader.getInstance().isModLoaded("vt_downloader")) {
            runCatching { found = found + VanillaTweaksStore(session) }
        }
        *///?}
        sources = found
        updates = update
    }

    val available: Boolean get() = sources.isNotEmpty()
    val vanillaTweaks: Boolean get() = sources.any { it.name == VANILLA_TWEAKS }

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
internal const val VANILLA_TWEAKS = "Vanilla Tweaks"

internal fun dismissVanillaTweaksHint() {
    if (PolyPlusConfig.vanillaTweaksSeen) return
    PolyPlusConfig.vanillaTweaksSeen = true
    PolyPlusConfig.save()
}

private class AboveArrow(private val inset: Int) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset((anchorBounds.center.x + inset - popupContentSize.width).coerceAtLeast(0), (anchorBounds.top - popupContentSize.height).coerceAtLeast(0))
}

@Composable
internal fun VanillaTweaksHint() {
    var shown by remember { mutableStateOf(!PolyPlusConfig.vanillaTweaksSeen) }
    if (!shown) return
    val theme = PolyTheme.current
    val bob by rememberInfiniteTransition().animateFloat(0f, 4f, infiniteRepeatable(tween(500), RepeatMode.Reverse))
    val inset = with(LocalDensity.current) { 14.dp.roundToPx() }
    Popup(AboveArrow(inset), properties = PopupProperties(focusable = false)) {
        Column(horizontalAlignment = Alignment.End) {
            Column(
                Modifier.clip(PolyTheme.shape(8.dp)).background(theme.componentBackground).border(1.dp, PolyTheme.accent, PolyTheme.shape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text("$VANILLA_TWEAKS is in here", style = theme.typography.small, maxLines = 1, softWrap = false)
                Text(
                    "Don't show again",
                    Modifier.clickable(role = Role.Button) { dismissVanillaTweaksHint(); shown = false },
                    color = theme.mutedText,
                    style = theme.typography.caption.copy(textDecoration = TextDecoration.Underline),
                )
            }
            Icon("left-arrow", null, Modifier.padding(end = 4.dp).offset { IntOffset(0, bob.dp.roundToPx()) }.size(20.dp).rotate(-90f), PolyTheme.accent)
        }
    }
}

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
