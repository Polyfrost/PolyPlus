@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.EscapeCloses
import org.polyfrost.design.ui.components.control
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.ThemedIcon

/**
 * A pictured screen shown nearly as big as the game's window over a dimmed page, closed with its button,
 * a click outside or Escape. [content] gets the width the picture may take and lays out the picture and
 * anything under it; [extraHeight] is the room it needs below the picture.
 */
@Composable
internal fun ZoomedPreview(
    aspect: Float,
    close: () -> Unit,
    extraWidth: Float = 0f,
    extraHeight: Float = 0f,
    onKey: ((Key) -> Boolean)? = null,
    content: @Composable (width: Float) -> Unit,
) {
    EscapeCloses(close)
    val focus = remember { FocusRequester() }
    Popup(
        popupPositionProvider = WholeWindow,
        onDismissRequest = close,
        properties = PopupProperties(focusable = true),
    ) {
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = ZOOM_DIM))
                .clickable(onClick = close)
                .focusRequester(focus)
                .onPreviewKeyEvent { event -> onKey != null && event.type == KeyEventType.KeyDown && onKey(event.key) }
                .focusable(),
            contentAlignment = Alignment.Center,
        ) {
            // Asked from inside the popup, once its box is placed, so the arrow keys reach it
            LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
            // Worked out at the current scale: maxWidth keeps the one from before a window resize
            val scale = LocalDensity.current.density
            val width = minOf(constraints.maxWidth / scale * ZOOM_FILL - extraWidth, (constraints.maxHeight / scale * ZOOM_FILL - extraHeight) / aspect)
            content(width)
        }
    }
}

private object WholeWindow : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize) =
        IntOffset.Zero
}

/** A small round button over a pictured screen's corner */
@Composable
internal fun PreviewCornerButton(icon: String, label: String, modifier: Modifier, size: Float = PREVIEW_BUTTON, onClick: () -> Unit) {
    val shape = RoundedCornerShape(size / 2f)
    Box(
        modifier
            .size(size.dp)
            .clip(shape)
            .background(Color.Black.copy(alpha = BUTTON_DIM))
            .control(label, onClick, shape = shape),
        contentAlignment = Alignment.Center,
    ) {
        ThemedIcon(SOCIAL_ASSETS + "$icon.svg", Color.White, (size * ICON_SHARE).dp)
    }
}

/** Where a corner button sits: its size plus this inset from the picture's top right */
internal const val PREVIEW_BUTTON = 26f
internal const val PREVIEW_BUTTON_INSET = 8f

/** How much of the window the zoomed screen fills */
private const val ZOOM_FILL = 0.92f
private const val ZOOM_DIM = 0.6f
private const val BUTTON_DIM = 0.55f
private const val ICON_SHARE = 0.54f
