package org.polyfrost.polyplus.client.gui.preview

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.polyfrost.compose.backend.drawPoly
import org.polyfrost.compose.host.controller.controllerPan
import org.polyfrost.polyplus.client.gui.focusableOnController
import org.polyfrost.polyplus.client.cosmetics.MojangSkinService
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinLibrary
import org.polyfrost.polyplus.client.utils.ClientPlatform

@Composable
fun PlayerPreview(
    modifier: Modifier = Modifier,
    source: PlayerPreviewSource = PlayerPreviewSource.LocalLive,
    autoSpin: Boolean = true,
    allowDrag: Boolean = true,
    modelScale: Float = 0.5f,
    verticalAnchor: Float = 0.5f,
    initialYaw: Float = 0f,
    previewKey: Any = source,
    live: Boolean = false,
    bottomFadeFraction: Float = 0f,
    rotation: PreviewRotation? = null,
    fadeEdges: Boolean = true,
    maxTextureSize: Int = PlayerPreviewOffscreen.MAX_DIM,
    cameraTiltDeg: Float = 0f,
    lights: PreviewLights? = null,
    tryOn: PreviewTryOn? = null,
) {
    if (live) {
        PlayerPreviewLive(modifier, source, autoSpin, allowDrag, modelScale, verticalAnchor, initialYaw, previewKey, bottomFadeFraction, rotation, fadeEdges, maxTextureSize, cameraTiltDeg, lights, tryOn)
        return
    }
    PlayerPreviewBitmap(modifier, source, autoSpin, allowDrag, modelScale, verticalAnchor, initialYaw, previewKey)
}

@Composable
private fun PlayerPreviewLive(
    modifier: Modifier,
    source: PlayerPreviewSource,
    autoSpin: Boolean,
    allowDrag: Boolean,
    modelScale: Float,
    verticalAnchor: Float,
    initialYaw: Float,
    previewKey: Any,
    bottomFadeFraction: Float,
    rotation: PreviewRotation?,
    fadeEdges: Boolean,
    maxTextureSize: Int,
    cameraTiltDeg: Float,
    lights: PreviewLights?,
    tryOn: PreviewTryOn?,
) {
    val entry = remember { PlayerPreviewOffscreen.register() }
    DisposableEffect(entry) {
        onDispose { PlayerPreviewOffscreen.unregister(entry) }
    }

    if (rotation == null) {
        remember(previewKey, initialYaw) {
            entry.dragYaw = 0f; entry.dragPitch = 0f
            entry.spinAccum = 0f; entry.lastSpinNanos = 0L
        }
    }

    val sharedYaw = rotation?.yaw
    val sharedPitch = rotation?.pitch
    SideEffect {
        entry.source = source
        entry.modelScale = modelScale
        entry.verticalAnchor = verticalAnchor
        entry.bottomFade = bottomFadeFraction
        entry.autoSpin = autoSpin
        entry.maxTextureSize = maxTextureSize
        entry.cameraTiltDeg = cameraTiltDeg
        entry.lights = lights
        entry.tryOn = tryOn
        entry.initialYaw = sharedYaw ?: initialYaw
        if (sharedPitch != null) {
            entry.dragYaw = 0f
            entry.dragPitch = sharedPitch
        }
    }

    val frameNanos by produceState(0L) { while (true) withFrameNanos { value = it } }
    val edgeFade = remember { edgeFadeBrush() }
    val bottomFade = remember(bottomFadeFraction) { bottomFadeBrush(bottomFadeFraction) }

    fun turn(drag: Offset) {
        if (rotation != null) {
            rotation.yaw -= drag.x * DRAG_YAW_SENSITIVITY
            rotation.pitch = (rotation.pitch + drag.y * DRAG_PITCH_SENSITIVITY)
                .coerceIn(-MAX_PITCH, MAX_PITCH)
            rotation.userRotated = true
            entry.initialYaw = rotation.yaw
            entry.dragPitch = rotation.pitch
        } else {
            entry.dragYaw -= drag.x * DRAG_YAW_SENSITIVITY
            entry.dragPitch = (entry.dragPitch + drag.y * DRAG_PITCH_SENSITIVITY)
                .coerceIn(-MAX_PITCH, MAX_PITCH)
        }
    }

    val hold = rememberDragHold { entry.dragging = it }

    val dragModifier: Modifier =
        if (allowDrag) {
            Modifier
                .pointerInput(entry, rotation) {
                    detectDragGestures(
                        onDragStart = { hold.mouse(true) },
                        onDragEnd = { hold.mouse(false) },
                        onDragCancel = { hold.mouse(false) },
                    ) { change, drag ->
                        turn(drag)
                        change.consume()
                    }
                }
                .controllerPan {
                    hold.pan()
                    turn(it * PAN_SCALE)
                }
                .focusableOnController()
        } else {
            Modifier
        }

    Box(
        modifier.then(dragModifier)
            .onGloballyPositioned { coords ->
                var root = coords
                while (true) { root = root.parentLayoutCoordinates ?: break }
                val rw = root.size.width.toFloat()
                val rh = root.size.height.toFloat()
                if (rw > 0f && rh > 0f) {
                    entry.fw = coords.size.width / rw
                    entry.fh = coords.size.height / rh
                }
            }
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawBehind {
                // reading frameNanos invalidates this draw every frame so the newest offscreen render shows
                if (frameNanos == 0L) return@drawBehind
                val w = size.width
                val h = size.height
                drawPoly { PlayerPreviewOffscreen.draw(entry, it, w, h) }
                if (fadeEdges) drawRect(edgeFade, blendMode = BlendMode.DstIn)
                bottomFade?.let { drawRect(it, blendMode = BlendMode.DstIn) }
            },
    )
}

private const val FADE_STOPS = 12

private fun fadeStop(position: Float, t: Float): Pair<Float, Color> =
    position to Color.White.copy(alpha = PlayerPreviewRenderer.smooth(t))

internal fun edgeFadeBrush(): Brush {
    val edge = PlayerPreviewRenderer.EDGE_FADE_FRACTION
    val left = (0..FADE_STOPS).map { i -> (i / FADE_STOPS.toFloat()).let { fadeStop(it * edge, it) } }
    val right = left.asReversed().map { (x, c) -> 1f - x to c }
    return Brush.horizontalGradient(*(left + right).toTypedArray())
}

internal fun bottomFadeBrush(fraction: Float): Brush? {
    if (fraction <= 0f) return null
    val f = fraction.coerceAtMost(1f)
    val stops = (FADE_STOPS downTo 0).map { i -> (i / FADE_STOPS.toFloat()).let { fadeStop(1f - it * f, it) } }
    return Brush.verticalGradient(*stops.toTypedArray())
}

@Composable
private fun PlayerPreviewBitmap(
    modifier: Modifier = Modifier,
    source: PlayerPreviewSource = PlayerPreviewSource.LocalLive,
    autoSpin: Boolean = true,
    allowDrag: Boolean = true,
    modelScale: Float = 0.5f,
    verticalAnchor: Float = 0.5f,
    initialYaw: Float = 0f,
    previewKey: Any = source,
) {
    var yaw by remember(previewKey, initialYaw) { mutableFloatStateOf(initialYaw) }
    var pitch by remember(previewKey) { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var sizePx by remember { mutableStateOf(IntSize.Zero) }
    val hold = rememberDragHold { dragging = it }

    val displaySkin = if ((source as? PlayerPreviewSource.Override)?.skin == null) ClientPlatform.displaySkin(ClientPlatform.localPlayerUuid()) else null
    // a late readback of the real skin must not land in the entry shown while another mod hides it
    val captureKey = previewKey to displaySkin

    DisposableEffect(captureKey) {
        PlayerPreviewRenderer.retain(captureKey)
        onDispose { PlayerPreviewRenderer.release(captureKey) }
    }

    LaunchedEffect(autoSpin) {
        if (autoSpin) {
            while (true) {
                if (!dragging) yaw += AUTO_SPIN_DEG_PER_TICK
                delay(16L)
            }
        }
    }

    val skinRevision = MojangSkinService.changedSkinVersion + SkinLibrary.textureVersion
    val bitmap: ImageBitmap? by key(displaySkin) {
        produceState(null, source, yaw, pitch, sizePx, modelScale, verticalAnchor, captureKey, skinRevision) {
            if (sizePx.width > 0 && sizePx.height > 0) {
                withContext(Dispatchers.Default) {
                    repeat(CAPTURE_RENDERS) { attempt ->
                        if (attempt > 0) delay(CAPTURE_RETRY_DELAY_MS)
                        val previous = PlayerPreviewRenderer.cached(captureKey)
                        PlayerPreviewRenderer.capture(source, yaw, pitch, sizePx.width, sizePx.height, modelScale, verticalAnchor, captureKey)
                        if (previous != null) value = previous
                        withTimeoutOrNull(CAPTURE_TIMEOUT_MS) {
                            while (true) {
                                delay(CAPTURE_POLL_INTERVAL_MS)
                                val bmp = PlayerPreviewRenderer.cached(captureKey)
                                if (bmp != null && bmp !== previous) {
                                    value = bmp
                                    break
                                }
                            }
                        }
                    }
                }
            } else {
                value = null
            }
        }
    }

    Box(
        modifier
            .onSizeChanged { sizePx = it }
            .then(
                if (allowDrag) {
                    Modifier
                        .pointerInput(Unit) {
                            detectDragGestures(
                                onDragStart = { hold.mouse(true) },
                                onDragEnd = { hold.mouse(false) },
                                onDragCancel = { hold.mouse(false) },
                            ) { change, drag ->
                                yaw -= drag.x * DRAG_YAW_SENSITIVITY
                                pitch = (pitch + drag.y * DRAG_PITCH_SENSITIVITY).coerceIn(-MAX_PITCH, MAX_PITCH)
                                change.consume()
                            }
                        }
                        .controllerPan { delta ->
                            hold.pan()
                            yaw -= delta.x * PAN_SCALE * DRAG_YAW_SENSITIVITY
                            pitch = (pitch + delta.y * PAN_SCALE * DRAG_PITCH_SENSITIVITY).coerceIn(-MAX_PITCH, MAX_PITCH)
                        }
                        .focusableOnController()
                } else {
                    Modifier
                },
            ),
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        }
    }
}

private class DragHold(private val scope: CoroutineScope, private val apply: (Boolean) -> Unit) {
    private var mouse = false
    private var panning = false
    private var release: Job? = null

    fun mouse(down: Boolean) {
        mouse = down
        sync()
    }

    fun pan() {
        panning = true
        sync()
        release?.cancel()
        release = scope.launch {
            delay(PAN_RELEASE_MS)
            panning = false
            sync()
        }
    }

    private fun sync() = apply(mouse || panning)
}

@Composable
private fun rememberDragHold(onHold: (Boolean) -> Unit): DragHold {
    val scope = rememberCoroutineScope()
    val hold by rememberUpdatedState(onHold)
    return remember(scope) { DragHold(scope) { hold(it) } }
}

private const val PAN_RELEASE_MS = 300L

private const val CAPTURE_RENDERS = 3
private const val CAPTURE_RETRY_DELAY_MS = 250L
private const val CAPTURE_TIMEOUT_MS = 1_000L
private const val CAPTURE_POLL_INTERVAL_MS = 16L

private const val AUTO_SPIN_DEG_PER_TICK = 0.6f
private const val DRAG_YAW_SENSITIVITY = 0.5f
private const val PAN_SCALE = 0.25f
private const val DRAG_PITCH_SENSITIVITY = 0.5f
private const val MAX_PITCH = 45f
