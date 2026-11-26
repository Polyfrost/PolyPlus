@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.a11y.Motion
import org.polyfrost.oneconfig.api.ui.v1.components.Badge
import org.polyfrost.oneconfig.api.ui.v1.components.Checkbox
import org.polyfrost.oneconfig.api.ui.v1.components.ScrollContainer
import org.polyfrost.oneconfig.api.ui.v1.components.SectionHeader
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.features.ClientImport

/**
 * "Bring your setup from Lunar Client": the client's HUD laid out on a screen, element by
 * element, beside its settings profiles. Every profile ticked becomes a OneConfig profile with
 * the same name; the one that opened first in the client opens first here too
 */
@Composable
internal fun ClientImportPage(
    handoff: ClientImport.Handoff,
    state: ClientImportState,
    width: Float,
) {
    val theme = OneConfigTheme.current
    Text(
        "Bring your setup from",
        modifier = Modifier.offset(0.dp, 35.dp).width(width.dp),
        style = theme.typography.heading.copy(fontWeight = FontWeight.Normal),
        textAlign = TextAlign.Center,
    )
    Text(
        handoff.source,
        modifier = Modifier.offset(0.dp, 66.dp).width(width.dp),
        style = theme.typography.body.copy(fontSize = 32.sp),
        textAlign = TextAlign.Center,
    )

    val focused = handoff.profiles.firstOrNull { it.name == state.focused } ?: handoff.profiles.first()
    val opensFirst = handoff.opensFirst(state.chosen)

    // The HUD, on a screen of its own
    Column(Modifier.offset(SCREEN_X.dp, CONTENT_Y.dp).width(SCREEN_W.dp)) {
        key(focused.name) { HudScreen(focused, state.done) }
        Spacer(Modifier.height(10.dp))
        Text(
            if (state.done) {
                "Your HUD is in. Press F1 in game if you want it out of the way."
            } else {
                hudCaption(handoff.source, focused)
            },
            modifier = Modifier.width(SCREEN_W.dp),
            color = theme.mutedText,
            style = theme.typography.small,
        )
    }

    // The client's settings profiles
    val listX = SCREEN_X + SCREEN_W + LIST_GAP
    val listWidth = width - listX - SCREEN_X
    Column(Modifier.offset(listX.dp, CONTENT_Y.dp).width(listWidth.dp)) {
        SectionHeader("Settings profiles", Modifier.width(listWidth.dp), eyebrow = false)
        Spacer(Modifier.height(6.dp))
        ScrollContainer(modifier = Modifier.width(listWidth.dp).height(LIST_HEIGHT.dp), state = rememberScrollState()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                handoff.profiles.forEach { profile ->
                    ProfileRow(
                        profile = profile,
                        checked = profile.name in state.chosen,
                        focused = profile.name == focused.name,
                        opensFirst = profile.name == opensFirst,
                        enabled = !state.done,
                        width = listWidth - 8f,
                        onCheck = { state.toggle(profile.name) },
                        onFocus = { state.focused = profile.name },
                    )
                }
            }
        }
    }

    // What happens, and what can't come
    val notes = buildList {
        add("Each profile you tick becomes a OneConfig profile with the same name. A few settings outside OneConfig apply the next time you start the game.")
        if (handoff.unmatched.isNotEmpty()) {
            add("No OneClient match yet: " + handoff.unmatched.joinToString(", ") + ".")
        }
    }
    Column(
        Modifier.offset(SCREEN_X.dp, NOTES_Y.dp).width((width - SCREEN_X * 2f).dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        notes.forEach { note ->
            Text(note, color = theme.mutedText, style = theme.typography.small, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun hudCaption(source: String, profile: ClientImport.Profile): String {
    val count = profile.preview.size
    val elements = if (count == 1) "1 element" else "$count elements"
    return when {
        count == 0 -> "\"${profile.sourceName}\" keeps OneClient's own HUD."
        else -> "\"${profile.sourceName}\" as you had it in $source: $elements."
    }
}

/** Which profiles come in, which is pictured, and whether they are in yet */
internal class ClientImportState(handoff: ClientImport.Handoff) {
    val chosen = mutableStateListOf<String>().apply { addAll(handoff.profiles.map { it.name }) }
    var focused by mutableStateOf(handoff.opensFirst(handoff.profiles.map { it.name }) ?: handoff.profiles.first().name)
    var done by mutableStateOf(false)

    fun toggle(name: String) {
        if (done) return
        if (!chosen.remove(name)) chosen.add(name)
        focused = name
    }
}

/** The pictured screen: each element drops into place one after another */
@Composable
private fun HudScreen(profile: ClientImport.Profile, done: Boolean) {
    val theme = OneConfigTheme.current
    val accent = theme.accentTextColor
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier
            .size(SCREEN_W.dp, SCREEN_H.dp)
            .clip(shape)
            .background(Brush.verticalGradient(listOf(Color(0xFF6FA9E8), Color(0xFF9CC8F0), Color(0xFF5C8A3A), Color(0xFF3E6328)), startY = 0f, endY = Float.POSITIVE_INFINITY))
            .border(1.dp, theme.borderColor, shape),
    ) {
        // The horizon, so the screen reads as the game rather than a blank box
        Box(
            Modifier.offset(0.dp, (SCREEN_H * 0.62f).dp).size(SCREEN_W.dp, (SCREEN_H * 0.38f).dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF5E8F3B), Color(0xFF3C5F26)))),
        )
        // Crosshair
        Box(Modifier.offset((SCREEN_W / 2f - 5f).dp, (SCREEN_H / 2f - 0.75f).dp).size(10.dp, 1.5.dp).background(Color.White.copy(alpha = 0.85f)))
        Box(Modifier.offset((SCREEN_W / 2f - 0.75f).dp, (SCREEN_H / 2f - 5f).dp).size(1.5.dp, 10.dp).background(Color.White.copy(alpha = 0.85f)))

        profile.preview.forEachIndexed { index, box ->
            HudElement(box, index, done, accent)
        }
    }
}

@Composable
private fun HudElement(box: ClientImport.HudBox, index: Int, done: Boolean, accent: Color) {
    val appear = remember { Animatable(if (Motion.reduced) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (Motion.reduced) return@LaunchedEffect
        delay(ENTER_DELAY_MS + index * STAGGER_MS)
        appear.animateTo(1f, tween(ELEMENT_MS, easing = FastOutSlowInEasing))
    }
    val landed by animateFloatAsState(if (done) 1f else 0f, tween(LAND_MS))
    val w = (box.w * SCREEN_W).coerceAtLeast(MIN_BOX)
    val h = (box.h * SCREEN_H).coerceAtLeast(MIN_BOX)
    val x = (box.x * SCREEN_W).coerceIn(0f, SCREEN_W - w)
    val y = (box.y * SCREEN_H).coerceIn(0f, SCREEN_H - h)
    val shape = RoundedCornerShape(3.dp)
    val edge = lerp(Color.White.copy(alpha = 0.55f), accent, landed)
    Box(
        Modifier
            .offset(x.dp, y.dp)
            .size(w.dp, h.dp)
            .graphicsLayer {
                alpha = appear.value
                val s = 0.7f + 0.3f * appear.value
                scaleX = s
                scaleY = s
                translationY = (1f - appear.value) * -10f
            }
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, edge, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (h >= LABEL_MIN_H && w >= LABEL_MIN_W) {
            Text(
                box.label,
                color = Color.White,
                style = OneConfigTheme.current.typography.caption.copy(fontSize = 8.sp),
                maxLines = 1,
                overflow = TextOverflow.Clip,
                textAlign = TextAlign.Center,
            )
        }
    }
}

private fun lerp(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

@Composable
private fun ProfileRow(
    profile: ClientImport.Profile,
    checked: Boolean,
    focused: Boolean,
    opensFirst: Boolean,
    enabled: Boolean,
    width: Float,
    onCheck: () -> Unit,
    onFocus: () -> Unit,
) {
    val theme = OneConfigTheme.current
    val shape = RoundedCornerShape(8.dp)
    Row(
        Modifier
            .width(width.dp)
            .height(ROW_H.dp)
            .clip(shape)
            .background(if (focused) theme.componentBackground else Color.Transparent)
            .border(1.dp, if (focused) theme.borderColor else Color.Transparent, shape)
            .clickable(enabled = enabled, onClick = onFocus)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Checkbox(checked, { onCheck() }, enabled = enabled, label = profile.sourceName)
        Column(Modifier.weight(1f)) {
            Text(
                profile.sourceName,
                style = theme.typography.body.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val elements = profile.preview.size
            Text(
                when (elements) {
                    0 -> "OneClient's HUD"
                    1 -> "1 HUD element"
                    else -> "$elements HUD elements"
                },
                color = theme.mutedText,
                style = theme.typography.small,
                maxLines = 1,
            )
        }
        if (opensFirst) Badge("Opens first")
    }
}

internal const val CLIENT_IMPORT_SCREEN_W = 470f

private const val SCREEN_X = 40f
private const val SCREEN_W = CLIENT_IMPORT_SCREEN_W
private const val SCREEN_H = SCREEN_W * 9f / 16f
private const val CONTENT_Y = 128f
private const val LIST_GAP = 24f
private const val LIST_HEIGHT = 268f
private const val ROW_H = 44f
private const val NOTES_Y = 450f
private const val MIN_BOX = 6f
private const val LABEL_MIN_H = 10f
private const val LABEL_MIN_W = 24f
private const val ENTER_DELAY_MS = 250L
private const val STAGGER_MS = 110L
private const val ELEMENT_MS = 420
private const val LAND_MS = 300
