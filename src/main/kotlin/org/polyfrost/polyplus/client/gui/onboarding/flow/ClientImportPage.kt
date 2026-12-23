@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.minecraft.client.Minecraft
import androidx.compose.ui.unit.sp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.SectionHeader
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.features.ClientImport
import androidx.compose.foundation.Image
import androidx.compose.ui.layout.ContentScale
import org.polyfrost.polyplus.client.gui.rememberFavicon
import org.polyfrost.polyplus.client.gui.lobbyshell.cardFrame
import org.polyfrost.polyplus.client.gui.onboarding.live.LiveImportBackdrop
import org.polyfrost.polyplus.client.gui.onboarding.live.prepareLiveScenes
import org.polyfrost.polyplus.client.gui.onboarding.live.releaseLiveScenes

/**
 * "Bring your setup from Lunar Client": the client's HUD laid out on a screen, element by
 * element, beside its settings profiles. Every profile ticked becomes a OneConfig profile with
 * the same name; the one that opened first in the client opens first here too.
 * No client is assumed, even when the launcher found only one: a card for each, and the one picked
 * ([picked] in [handoffs]) gets this page
 */
@Composable
internal fun ClientImportPage(
    handoffs: List<ClientImport.Handoff>,
    picked: Int,
    onPick: (Int) -> Unit,
    state: ClientImportState?,
    width: Float,
    height: Float,
) {
    val theme = PolyTheme.current
    val handoff = handoffs.getOrNull(picked)
    if (handoff == null) {
        Text(
            "Bring your setup over",
            modifier = Modifier.offset(0.dp, 34.dp).width(width.dp),
            style = theme.typography.heading.copy(fontSize = 30.sp, fontWeight = FontWeight.SemiBold),
            textAlign = TextAlign.Center,
        )
        Text(
            "Pick the client you're coming from. Your HUD and settings come with you.",
            modifier = Modifier.offset(0.dp, 82.dp).width(width.dp),
            color = theme.mutedText,
            style = theme.typography.body.copy(fontSize = 16.sp),
            textAlign = TextAlign.Center,
        )
    } else {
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
    }

    DisposableEffect(Unit) {
        prepareLiveScenes()
        onDispose { releaseLiveScenes() }
    }
    val huds = rememberImportedHudCache()

    if (handoff == null || state == null) {
        ClientCards(handoffs, width, height, onPick)
        return
    }
    key(picked) { ClientImportBody(handoff, state, width, huds) }
}

/**
 * One card per client the launcher found: the client's own logo, its name and how many settings profiles it has,
 * centred between the heading and the buttons. Picking one opens its page, so the page has no Continue button
 */
@Composable
private fun ClientCards(handoffs: List<ClientImport.Handoff>, width: Float, height: Float, onPick: (Int) -> Unit) {
    val theme = PolyTheme.current
    // A lone card keeps the width it has beside a second one, centred
    val cardWidth = (width - CARDS_X * 2f - CARD_GAP * (maxOf(handoffs.size, 2) - 1)) / maxOf(handoffs.size, 2)
    val cardsX = (width - cardWidth * handoffs.size - CARD_GAP * (handoffs.size - 1)) / 2f
    // Centred in what the heading and the bottom buttons leave
    val cardHeight = CARD_H.coerceAtMost(height - CARDS_BOTTOM_ROOM - CARDS_TOP)
    val top = CARDS_TOP + ((height - CARDS_BOTTOM_ROOM - CARDS_TOP - cardHeight) / 2f).coerceAtLeast(0f)
    Row(Modifier.offset(cardsX.dp, top.dp), horizontalArrangement = Arrangement.spacedBy(CARD_GAP.dp)) {
        handoffs.forEachIndexed { index, client ->
            ClientCardFrame(client, index, cardWidth, cardHeight, onPick) {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    ClientLogo(client)
                    Spacer(Modifier.height(22.dp))
                    Text(client.source, style = theme.typography.body.copy(fontSize = 26.sp, fontWeight = FontWeight.SemiBold), maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Text(profileCount(client), color = theme.mutedText, style = theme.typography.body.copy(fontSize = 17.sp), maxLines = 1)
                }
            }
        }
    }
}

/** A client's card: the frame, its hover and the press that picks it */
@Composable
private fun ClientCardFrame(
    client: ClientImport.Handoff,
    index: Int,
    width: Float,
    height: Float,
    onPick: (Int) -> Unit,
    content: @Composable () -> Unit,
) {
    val hover = remember { MutableInteractionSource() }
    val hovered by hover.collectIsHoveredAsState()
    Box(
        Modifier
            .size(width.dp, height.dp)
            .cardFrame(selected = false, hovered = hovered)
            .hoverable(hover)
            .control("Bring your setup from ${client.source}", { onPick(index) }),
    ) { content() }
}

/** The client's own logo, bare on the card; a client without one shows its initial */
@Composable
private fun ClientLogo(client: ClientImport.Handoff) {
    val theme = PolyTheme.current
    val bytes = remember(client.sourceId) {
        CLIENT_LOGOS[client.sourceId]?.let { name ->
            runCatching { ClientImportState::class.java.getResourceAsStream("/$CLIENT_LOGO_DIR$name")?.use { it.readBytes() } }.getOrNull()
        }
    }
    val logo = rememberFavicon(bytes)
    if (logo != null) {
        Image(
            logo,
            contentDescription = null,
            modifier = Modifier.size(LOGO.dp),
            contentScale = ContentScale.Fit,
        )
    } else {
        Box(Modifier.size(LOGO.dp), contentAlignment = Alignment.Center) {
            Text(client.source.take(1), style = theme.typography.body.copy(fontSize = 48.sp, fontWeight = FontWeight.SemiBold))
        }
    }
}

private fun profileCount(client: ClientImport.Handoff): String =
    if (client.profiles.size == 1) "1 profile" else "${client.profiles.size} profiles"

@Composable
private fun ClientImportBody(handoff: ClientImport.Handoff, state: ClientImportState, width: Float, huds: ImportedHudCache) {
    val theme = PolyTheme.current
    val focused = handoff.profiles.firstOrNull { it.name == state.focused } ?: handoff.profiles.first()
    val opensFirst = handoff.opensFirst(state.chosen)

    // Build every profile's HUD a little at a time, so switching to one later is instant
    LaunchedEffect(huds) {
        huds.vanillaHud()
        for (profile in handoff.profiles) {
            for (box in profile.preview) {
                val hud = box.hud ?: continue
                withFrameNanos { }
                huds.get(hud, profile.hudSettings(hud))
            }
        }
    }

    // The HUD, on a screen of its own
    var zoomed by remember { mutableStateOf(false) }
    Column(Modifier.offset(SCREEN_X.dp, CONTENT_Y.dp).width(SCREEN_W.dp)) {
        Box {
            HudScreen(focused, state.done, SCREEN_W, huds, onClick = { zoomed = true })
            PreviewCornerButton(
                "maximize-02",
                "See it full size",
                Modifier.offset((SCREEN_W - PREVIEW_BUTTON - PREVIEW_BUTTON_INSET).dp, PREVIEW_BUTTON_INSET.dp),
            ) { zoomed = true }
        }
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
    if (zoomed) ZoomedHudScreen(focused, state.done, huds) { zoomed = false }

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

/** The pictured screen nearly as big as the game's window, closed with its button, a click or Escape */
@Composable
private fun ZoomedHudScreen(profile: ClientImport.Profile, done: Boolean, huds: ImportedHudCache, close: () -> Unit) =
    ZoomedPreview(9f / 16f, close) { width ->
        Box {
            HudScreen(profile, done, width, huds, onClick = close)
            PreviewCornerButton(
                "x-close",
                "Close",
                Modifier.offset((width - PREVIEW_BUTTON - PREVIEW_BUTTON_INSET).dp, PREVIEW_BUTTON_INSET.dp),
                onClick = close,
            )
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
internal class ClientImportState(private val handoff: ClientImport.Handoff) {
    val chosen = mutableStateListOf<String>().apply {
        val saved = handoff.appliedProfiles
        addAll(handoff.profiles.map { it.name }.filter { saved == null || it in saved })
    }
    var focused by mutableStateOf(handoff.opensFirst(chosen) ?: handoff.profiles.first().name)
    var done by mutableStateOf(false)
    var failed by mutableStateOf(false)

    fun toggle(name: String) {
        if (done) return
        failed = false
        if (chosen.remove(name)) {
            focused = handoff.opensFirst(chosen) ?: name
        } else {
            chosen.add(name)
            focused = name
        }
    }
}

/**
 * The pictured screen, [width] wide: the game's world as the player sees it, with each element of
 * the profile's HUD, drawn by the OneClient HUD it becomes, in place.
 * It is the game's own screen made smaller, so elements keep their size against it
 */
@Composable
private fun HudScreen(profile: ClientImport.Profile, done: Boolean, width: Float, huds: ImportedHudCache, onClick: (() -> Unit)?) {
    val theme = PolyTheme.current
    val accent = theme.accentTextColor
    val shape = RoundedCornerShape(10.dp)
    val height = width * 9f / 16f
    val screen = PicturedScreen(width, gameGuiWidth())
    Box(
        Modifier
            .size(width.dp, height.dp)
            .clip(shape)
            .border(1.dp, theme.borderColor, shape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        LiveImportBackdrop(Modifier.size(width.dp, height.dp))
        // The game's crosshair: 9 GUI pixels across, 1 thick
        val arm = CROSSHAIR * screen.dpPerGui
        val thick = screen.dpPerGui.coerceAtLeast(1f)
        Box(Modifier.offset((width / 2f - arm / 2f).dp, (height / 2f - thick / 2f).dp).size(arm.dp, thick.dp).background(Color.White.copy(alpha = 0.85f)))
        Box(Modifier.offset((width / 2f - thick / 2f).dp, (height / 2f - arm / 2f).dp).size(thick.dp, arm.dp).background(Color.White.copy(alpha = 0.85f)))

        // The game's own HUD and the world stay put; the profile's elements swap in at once
        huds.vanillaHud()?.let { VanillaHudElement(huds, it, screen) }
        key(profile.name) {
            profile.preview.forEach { box ->
                val imported = box.hud?.let { huds.get(it, profile.hudSettings(it)) }
                if (imported != null) ShowImportedHud(huds, imported)
                if (imported != null && imported.visible) {
                    RealHudElement(box, imported, screen, huds)
                } else {
                    HudElement(box, done, accent, screen)
                }
            }
        }
    }
}

/**
 * The game's screen at [guiWidth] GUI pixels across, drawn [width] wide. The launcher measured
 * each element on a [REF_W] by [REF_H] screen; an element keeps its distance from the side it
 * holds to, as the game keeps it, so on a wider screen it doesn't drift inward
 */
private class PicturedScreen(val width: Float, guiWidth: Float) {
    val guiW = guiWidth
    val guiH = guiWidth * 9f / 16f
    val dpPerGui = width / guiW
    val height = width * 9f / 16f

    /** Where an element [w] by [h] GUI pixels sits, in dp, kept on the screen */
    fun place(box: ClientImport.HudBox, w: Float, h: Float): Pair<Float, Float> {
        val x = along(box.x, box.w, box.ax, REF_W, guiW, w)
        val y = along(box.y, box.h, box.ay, REF_H, guiH, h)
        return (x * dpPerGui).coerceIn(0f, (width - w * dpPerGui).coerceAtLeast(0f)) to
            (y * dpPerGui).coerceIn(0f, (height - h * dpPerGui).coerceAtLeast(0f))
    }

    private fun along(start: Float, size: Float, anchor: Float, ref: Float, gui: Float, own: Float): Float {
        val point = (start + anchor * size) * ref
        return anchor * gui + (point - anchor * ref) - anchor * own
    }
}

private fun gameGuiWidth(): Float =
    Minecraft.getInstance().window.guiScaledWidth.toFloat().takeIf { it > 0f } ?: REF_W

/** The element as OneClient will draw it, at the size and spot it had */
@Composable
private fun RealHudElement(box: ClientImport.HudBox, imported: ImportedHud, screen: PicturedScreen, huds: ImportedHudCache) {
    val w = imported.width * box.scale
    val h = imported.height * box.scale
    val (x, y) = screen.place(box, w, h)
    val density = LocalDensity.current.density
    ImportedHudCanvas(
        huds,
        imported,
        screen.dpPerGui * box.scale * density,
        Modifier
            .offset(x.dp, y.dp)
            .size((w * screen.dpPerGui).coerceAtMost(screen.width).dp, (h * screen.dpPerGui).coerceAtMost(screen.height).dp),
    )
}

/** The game's hotbar, health, hunger and experience, along the bottom as the game draws them */
@Composable
private fun VanillaHudElement(huds: ImportedHudCache, hud: ImportedHud, screen: PicturedScreen) {
    ShowImportedHud(huds, hud)
    val x = (screen.guiW - VANILLA_W) / 2f * screen.dpPerGui
    val y = (screen.guiH - VANILLA_H) * screen.dpPerGui
    ImportedHudCanvas(
        huds,
        hud,
        screen.dpPerGui * LocalDensity.current.density,
        Modifier.offset(x.dp, y.dp).size((VANILLA_W * screen.dpPerGui).dp, (VANILLA_H * screen.dpPerGui).dp),
    )
}

/** An element OneClient can't draw here, as a labelled box where it sits */
@Composable
private fun HudElement(box: ClientImport.HudBox, done: Boolean, accent: Color, screen: PicturedScreen) {
    val landed by animateFloatAsState(if (done) 1f else 0f, tween(LAND_MS))
    val gw = box.w * REF_W
    val gh = box.h * REF_H
    val (x, y) = screen.place(box, gw, gh)
    val w = (gw * screen.dpPerGui).coerceAtLeast(MIN_BOX)
    val h = (gh * screen.dpPerGui).coerceAtLeast(MIN_BOX)
    val shape = RoundedCornerShape(3.dp)
    val edge = lerp(Color.White.copy(alpha = 0.55f), accent, landed)
    Box(
        Modifier
            .offset(x.dp, y.dp)
            .size(w.dp, h.dp)
            .clip(shape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(1.dp, edge, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (h >= LABEL_MIN_H && w >= LABEL_MIN_W) {
            Text(
                box.label,
                color = Color.White,
                style = PolyTheme.current.typography.caption.copy(fontSize = 8.sp),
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
    val theme = PolyTheme.current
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
/** The screen the launcher measures elements on, in GUI pixels */
private const val REF_W = 480f
private const val REF_H = 270f
private const val CROSSHAIR = 9f
private const val CONTENT_Y = 128f
private const val CARDS_X = 40f
private const val CARDS_TOP = 150f
/** The bottom buttons and the space kept above them */
private const val CARDS_BOTTOM_ROOM = 80f
private const val CARD_GAP = 28f
private const val CARD_H = 360f
private const val LOGO = 132f
private const val CLIENT_LOGO_DIR = "assets/polyplus/onboarding/clients/"

/** The launcher's logos, by the handoff's client id */
private val CLIENT_LOGOS = mapOf("lunar" to "lunar-mark.png", "dawn" to "dawn.png", "feather" to "feather.png")
private const val LIST_GAP = 24f
private const val LIST_HEIGHT = 268f
private const val ROW_H = 44f
private const val NOTES_Y = 450f
private const val MIN_BOX = 6f
private const val LABEL_MIN_H = 10f
private const val LABEL_MIN_W = 24f
private const val LAND_MS = 300
