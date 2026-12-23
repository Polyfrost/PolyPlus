@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.animation.core.tween
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.minecraft.client.Minecraft
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.TabItem
import org.polyfrost.design.ui.components.TabRow
import org.polyfrost.design.ui.components.TabStyle
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.MainMenuChoice
import org.polyfrost.polyplus.client.gui.pausescreen.PauseScreenStyle
import org.polyfrost.polyplus.client.gui.lobbyshell.PlayButton
import org.polyfrost.polyplus.client.gui.lobbyshell.cardFrame
//? if > 1.8.9
import org.polyfrost.polyplus.client.gui.onboarding.live.RenderScreenVanilla

/**
 * One tile. Its picture is [part] (the watermark when null) as vanilla or ours, and ours may come in
 * [variants] (the lobby or the v1 menu, the pause screen's styles) with [variant] the one pictured.
 */
private class ScreenTile(
    val label: String,
    val part: ScreenPart?,
    val ours: Boolean,
    val onOurs: (Boolean) -> Unit,
    val look: ScreenLook = ScreenLook(),
    val variants: List<String> = emptyList(),
    val variant: Int = 0,
    val onVariant: (Int) -> Unit = {},
    /** Whether the variants fit beside the tile's title, not only in the zoomed view */
    val variantsOnTile: Boolean = false,
)

/** The main menu's and pause screen's own answers, in the order their tiles list them */
private val MENUS = listOf(MainMenuChoice.LOBBY, MainMenuChoice.POLYPLUS)
private val PAUSE_STYLES = listOf(PauseScreenStyle.STEP_BACK_FLAT, PauseScreenStyle.STEP_BACK, PauseScreenStyle.COMPACT, PauseScreenStyle.CLASSIC)

/** The names the settings use for the pause styles, so the two places agree */
private val PAUSE_STYLE_NAMES = listOf("Full", "Spotlight", "Compact", "Classic")

private fun tilesFor(topic: CardTopic.Screens, choices: OnboardingChoices): List<ScreenTile> = topic.parts.map { part ->
    val ours = choices.ours(part)
    val onOurs = { picked: Boolean -> choices.pick(part, picked) }
    when (part) {
        ScreenPart.MAIN_MENU -> {
            val shown = choices.ourMenu()
            ScreenTile(
                part.label, part, ours, onOurs,
                look = ScreenLook(menu = shown),
                variants = listOf(LOBBY_NAME, "v1"),
                variant = MENUS.indexOf(shown),
                onVariant = { choices.pickMainMenu(MENUS[it]) },
                variantsOnTile = true,
            )
        }
        ScreenPart.PAUSE -> {
            val style = choices.pauseStyle()
            ScreenTile(
                part.label, part, ours, onOurs,
                look = ScreenLook(pause = style),
                variants = PAUSE_STYLE_NAMES,
                variant = PAUSE_STYLES.indexOf(style).coerceAtLeast(0),
                onVariant = { choices.pickPauseStyle(PAUSE_STYLES[it]) },
            )
        }
        else -> ScreenTile(part.label, part, ours, onOurs, look = ScreenLook(menu = choices.mainMenu()))
    }
} + if (topic.watermark) {
    listOf(ScreenTile(WATERMARK_LABEL, null, choices.watermark, { choices.watermark = it }))
} else {
    emptyList()
}

@Composable
internal fun ScreensCard(
    topic: CardTopic.Screens,
    choices: OnboardingChoices,
    frame: CardFlowFrame,
    motion: CardMotion,
    onContinue: () -> Unit,
) {
    val tiles = tilesFor(topic, choices)
    val gridWidth = frame.width - CARD_INSET * 2f
    val tileWidth = (gridWidth - TILE_GAP * (COLUMNS - 1)) / COLUMNS
    val aspect = windowAspect()
    var zoomed by remember { mutableStateOf<Int?>(null) }
    // Every picture is a whole screen, so they're built one after another instead of all holding up the card's first one
    var built by remember { mutableIntStateOf(0) }
    LaunchedEffect(tiles.size) {
        while (built < tiles.size) {
            val frames = when (tiles[built].part) {
                ScreenPart.MAIN_MENU -> LOBBY_FRAMES
                ScreenPart.SETTINGS -> SETTINGS_FRAMES
                else -> 1
            }
            built++
            repeat(frames) { withFrameNanos {} }
        }
        //? if > 1.8.9 {
        if (ScreenPart.WORLDS in topic.parts) RenderScreenVanilla.prepareWorlds(Minecraft.getInstance())
        //?}
    }
    Column(
        Modifier
            .offset(CARD_INSET.dp, CARD_TOP.dp)
            .width(gridWidth.dp)
            .graphicsLayer { alpha = (motion.shown() * (1f - motion.gone())).coerceIn(0f, 1f) },
        verticalArrangement = Arrangement.spacedBy(TILE_GAP.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SetAllRow(choices.allScreens(topic.parts, topic.watermark)) { choices.pickAllScreens(topic.parts, topic.watermark, it) }
        tiles.chunked(COLUMNS).forEachIndexed { rowIndex, row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TILE_GAP.dp)) {
                row.forEachIndexed { column, tile ->
                    val index = rowIndex * COLUMNS + column
                    ScreenTileView(tile, tileWidth, aspect, index < built) { zoomed = index }
                }
            }
        }
    }
    Box(
        Modifier
            .offset(0.dp, (frame.height - CARD_INSET - CONTINUE_HEIGHT).dp)
            .width(frame.width.dp)
            .graphicsLayer { alpha = (motion.shown() * (1f - motion.gone())).coerceIn(0f, 1f) },
        contentAlignment = Alignment.Center,
    ) {
        PlayButton(Modifier.width(CONTINUE_WIDTH.dp), "Continue", null, zoom = false, onClick = onContinue)
    }
    // Looked up again each time, so a pick made while zoomed shows straight away
    zoomed?.let { index ->
        val tile = tiles.getOrNull(index) ?: return@let
        val step = { by: Int -> zoomed = Math.floorMod(index + by, tiles.size) }
        ZoomedTile(tile, aspect, onStep = step) { zoomed = null }
    }
}

@Composable
private fun SetAllRow(all: Boolean?, onPick: (Boolean) -> Unit) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(SET_ALL_GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Chip("$VANILLA_NAME for all", all == false, { onPick(false) }, Modifier.width(SET_ALL_WIDTH.dp), role = A11yRole.Option)
        Chip("$BRAND_NAME for all", all == true, { onPick(true) }, Modifier.width(SET_ALL_WIDTH.dp), role = A11yRole.Option)
    }
}

@Composable
private fun ScreenTileView(tile: ScreenTile, width: Float, aspect: Float, built: Boolean, onZoom: () -> Unit) {
    val previewHeight = width * aspect
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Column(Modifier.width(width.dp)) {
        Box(Modifier.size(width.dp, previewHeight.dp)) {
            val shown by Motion.animateFloatAsState(if (built) 1f else 0f, tween(PICTURE_FADE_MS), label = "picture")
            Box(Modifier.matchParentSize().cardFrame(selected = false, hovered = hovered)) {
                if (built) ScreenMiniature(tile.part, tile.ours, tile.look, Modifier.matchParentSize().graphicsLayer { alpha = shown })
            }
            // On top of the picture, which swallows its own clicks
            Box(Modifier.matchParentSize().hoverable(hover).control("See ${tile.label} full size", onZoom))
            if (hovered) {
                PreviewCornerButton(
                    "maximize-02",
                    "See ${tile.label} full size",
                    Modifier.offset((width - PREVIEW_BUTTON - PREVIEW_BUTTON_INSET).dp, PREVIEW_BUTTON_INSET.dp).hoverable(hover),
                    onClick = onZoom,
                )
            }
        }
        Spacer(Modifier.height(LABEL_GAP.dp))
        Row(Modifier.fillMaxWidth().height(VARIANT_ROW.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                tile.label,
                Modifier.weight(1f),
                style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                softWrap = false,
            )
            if (tile.variantsOnTile) VariantPicker(tile, fill = false)
        }
        Spacer(Modifier.height(LABEL_GAP.dp))
        OursPicker(tile, Modifier.fillMaxWidth())
    }
}

@Composable
private fun OursPicker(tile: ScreenTile, modifier: Modifier, size: ControlSize = ControlSize.Compact) {
    TabRow(
        listOf(TabItem(false, VANILLA_NAME), TabItem(true, BRAND_NAME)),
        tile.ours,
        { if (it != tile.ours) tile.onOurs(it) },
        modifier,
        style = TabStyle.Segmented,
        size = size,
    )
}

@Composable
private fun VariantPicker(tile: ScreenTile, fill: Boolean, modifier: Modifier = Modifier, size: ControlSize = ControlSize.Compact) {
    // Kept in place but locked while vanilla is picked, so the row doesn't jump when switching
    val locked = !tile.ours
    Box(modifier.graphicsLayer { alpha = if (locked) LOCKED_ALPHA else 1f }) {
        TabRow(
            tile.variants.mapIndexed { index, name -> TabItem(index, name) },
            tile.variant,
            { if (!locked && it != tile.variant) tile.onVariant(it) },
            if (fill) Modifier.fillMaxWidth() else Modifier,
            style = TabStyle.Segmented,
            size = size,
            fill = fill,
        )
        if (locked) Box(Modifier.matchParentSize().swallowPointer().focusProperties { canFocus = false }.semantics { disabled() })
    }
}

private fun Modifier.swallowPointer(): Modifier = pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
    }
}

/**
 * One tile's picture nearly window-sized, with everything on the picture itself: its pickers across the top,
 * tall arrow strips (and the arrow keys) at its sides to step to the other tiles, its name in the bottom-left corner
 */
@Composable
private fun ZoomedTile(tile: ScreenTile, aspect: Float, onStep: (Int) -> Unit, close: () -> Unit) = ZoomedPreview(
    aspect,
    close,
    onKey = { key ->
        when (key) {
            Key.DirectionLeft -> onStep(-1).let { true }
            Key.DirectionRight -> onStep(1).let { true }
            else -> false
        }
    },
) { width ->
    val height = width * aspect
    // A click on the picture that misses a control lands here instead of on the backdrop, so it doesn't close the preview
    Box(Modifier.size(width.dp, height.dp).clickable(remember { MutableInteractionSource() }, indication = null, onClick = {})) {
        ScreenMiniature(tile.part, tile.ours, tile.look, Modifier.matchParentSize().cardFrame(selected = false, hovered = false))
        StepStrip("chevron-left", "Previous screen", height, Modifier.align(Alignment.CenterStart)) { onStep(-1) }
        StepStrip("chevron-right", "Next screen", height, Modifier.align(Alignment.CenterEnd)) { onStep(1) }
        Row(
            Modifier
                .align(Alignment.TopCenter)
                .padding(top = ZOOM_BAR_INSET.dp)
                .clip(RoundedCornerShape(ZOOM_BAR_RADIUS.dp))
                .background(Color.Black.copy(alpha = NOTCH_DIM))
                .padding(ZOOM_BAR_PAD.dp),
            horizontalArrangement = Arrangement.spacedBy(ZOOM_BAR_GAP.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OursPicker(tile, Modifier.width((ZOOM_OPTION_WIDTH * 2f).dp), ControlSize.Regular)
            if (tile.variants.isNotEmpty()) {
                VariantPicker(tile, fill = true, Modifier.width((ZOOM_OPTION_WIDTH * tile.variants.size).dp), ControlSize.Regular)
            }
        }
        NameNotch(tile, Modifier.align(Alignment.BottomStart))
        PreviewCornerButton(
            "x-close",
            "Close",
            Modifier.align(Alignment.TopEnd).padding(top = ZOOM_CLOSE_INSET.dp, end = ZOOM_CLOSE_INSET.dp),
            size = ZOOM_CLOSE,
            onClick = close,
        )
    }
}

/** A tall strip down one side of the zoomed picture: the whole strip steps, not just its round button */
@Composable
private fun StepStrip(icon: String, label: String, pictureHeight: Float, modifier: Modifier, onClick: () -> Unit) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        modifier
            .width(STEP_STRIP_WIDTH.dp)
            .height((pictureHeight * STEP_STRIP_SHARE).dp)
            .hoverable(hover)
            .clip(RoundedCornerShape(STEP_STRIP_RADIUS.dp))
            .background(Color.Black.copy(alpha = if (hovered) STEP_STRIP_HOVER else 0f))
            .clickable(remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PreviewCornerButton(icon, label, Modifier, size = ARROW_SIZE, onClick = onClick)
    }
}

/** The pictured screen's name, in a tab cut into the picture's bottom-left corner */
@Composable
private fun NameNotch(tile: ScreenTile, modifier: Modifier) {
    val which = when {
        !tile.ours -> VANILLA_NAME
        tile.variants.isNotEmpty() -> tile.variants[tile.variant].let { if (it == "v1") "$BRAND_NAME v1" else it }
        else -> BRAND_NAME
    }
    val shape = RoundedCornerShape(topEnd = NOTCH_RADIUS.dp, bottomStart = NOTCH_CORNER.dp)
    Row(
        modifier
            .clip(shape)
            .background(Color.Black.copy(alpha = NOTCH_DIM))
            .padding(horizontal = NOTCH_PAD_X.dp, vertical = NOTCH_PAD_Y.dp),
        horizontalArrangement = Arrangement.spacedBy(NOTCH_GAP.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(tile.label, color = Color.White, style = PolyTheme.current.typography.body.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, softWrap = false)
        Text(which, color = Color.White.copy(alpha = NOTCH_MUTED), style = PolyTheme.current.typography.body, maxLines = 1, softWrap = false)
    }
}

private fun windowAspect(): Float {
    val window = Minecraft.getInstance().window
    val aspect = if (window.width > 0) window.height.toFloat() / window.width else DEFAULT_ASPECT
    return aspect.coerceIn(MIN_ASPECT, MAX_ASPECT)
}

private const val WATERMARK_LABEL = "Watermark"
private const val PICTURE_FADE_MS = 160
// The two heaviest pictures fill in over several frames, so the next one waits for them
private const val LOBBY_FRAMES = 6
private const val SETTINGS_FRAMES = 3
private const val LOBBY_NAME = "Lobby"
private const val VARIANT_ROW = 28f
private const val ZOOM_OPTION_WIDTH = 100f
private const val ZOOM_BAR_GAP = 8f
private const val ZOOM_BAR_INSET = 10f
private const val ZOOM_BAR_PAD = 4f
private const val ZOOM_BAR_RADIUS = 10f
private const val ZOOM_CLOSE = 28f
private const val ZOOM_CLOSE_INSET = 10f
private const val ARROW_SIZE = 34f
private const val STEP_STRIP_WIDTH = 56f
private const val STEP_STRIP_SHARE = 0.4f
private const val STEP_STRIP_RADIUS = 12f
private const val STEP_STRIP_HOVER = 0.15f
private const val NOTCH_RADIUS = 12f
private const val NOTCH_CORNER = 16f
private const val NOTCH_PAD_X = 14f
private const val NOTCH_PAD_Y = 8f
private const val NOTCH_GAP = 8f
private const val NOTCH_DIM = 0.72f
private const val NOTCH_MUTED = 0.7f
private const val SET_ALL_WIDTH = 180f
private const val SET_ALL_GAP = 10f
private const val COLUMNS = 4
private const val TILE_GAP = 12f
private const val LABEL_GAP = 8f
private const val CONTINUE_HEIGHT = 60f
private const val CONTINUE_WIDTH = 240f
private const val DEFAULT_ASPECT = 9f / 16f
private const val MIN_ASPECT = 0.5f
private const val MAX_ASPECT = 0.6f
private const val LOCKED_ALPHA = 0.4f
