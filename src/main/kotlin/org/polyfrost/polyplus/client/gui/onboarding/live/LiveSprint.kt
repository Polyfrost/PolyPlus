@file:OptIn(ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.minecraft.client.Minecraft
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.KeyCap
import org.polyfrost.oneconfig.api.ui.v1.components.Text
import org.polyfrost.oneconfig.api.ui.v1.theme.OneConfigTheme
import org.polyfrost.polyplus.client.gui.SocialTextSecondary

/**
 * Toggle sprint is about which key you hold, not about how a run looks, so this card just compares
 * the two key habits side by side instead of staging a player running through the world.
 */
@Composable
internal fun SprintPreview(ours: Boolean, modifier: Modifier) {
    val theme = OneConfigTheme.current
    val key = remember { sprintKeyName() }
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP.dp)) {
                KeyCap(
                    Modifier.graphicsLayer {
                        // vanilla keeps the key held down; ours shows it resting after a single tap
                        translationY = if (ours) 0f else KEY_TRAVEL * density
                        alpha = if (ours) 1f else KEY_HELD_ALPHA
                    },
                    height = KEY_HEIGHT.dp,
                ) {
                    Text(
                        key,
                        Modifier.padding(horizontal = KEY_PAD.dp),
                        color = theme.textColor,
                        style = theme.typography.heading.copy(fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        softWrap = false,
                    )
                }
                SprintState(on = ours)
            }
            Spacer(Modifier.height(TITLE_GAP.dp))
            Text(
                if (ours) "Tap once to sprint" else "Hold to sprint",
                color = theme.textColor,
                style = theme.typography.heading.copy(fontWeight = FontWeight.Medium, fontSize = TITLE_SIZE.sp),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.height(CAPTION_GAP.dp))
            Text(
                if (ours) "Stays on until you stop moving" else "Let go and you drop back to walking",
                color = SocialTextSecondary,
                style = theme.typography.body,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun SprintState(on: Boolean) {
    val theme = OneConfigTheme.current
    val shape = OneConfigTheme.shape(PILL_RADIUS.dp)
    Row(
        Modifier
            .clip(shape)
            .background(if (on) OneConfigTheme.accent.copy(alpha = PILL_ON_ALPHA) else theme.componentBackground, shape)
            .padding(horizontal = PILL_PAD_X.dp, vertical = PILL_PAD_Y.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PILL_GAP.dp),
    ) {
        Box(
            Modifier
                .size(DOT_SIZE.dp)
                .clip(OneConfigTheme.shape(DOT_SIZE.dp))
                .background(if (on) OneConfigTheme.accent else theme.textColorSecondary),
        )
        Text(
            if (on) "Toggle" else "Hold",
            color = theme.textColor,
            style = theme.typography.body.copy(fontWeight = FontWeight.Medium),
            maxLines = 1,
            softWrap = false,
        )
    }
}

private fun sprintKeyName(): String =
    //? if > 1.8.9 {
    runCatching { Minecraft.getInstance().options.keySprint.translatedKeyMessage.string }.getOrDefault(DEFAULT_KEY)
    //?} else {
    /*runCatching { org.lwjgl.input.Keyboard.getKeyName(Minecraft.getInstance().options.sprintKey.keyCode) }.getOrNull()
        ?.let { if (it == "LCONTROL") "Left Control" else it.lowercase().replaceFirstChar(Char::uppercaseChar) }
        ?: DEFAULT_KEY
    *///?}

private const val DEFAULT_KEY = "Left Control"
private const val TITLE_SIZE = 22f
private const val ROW_GAP = 16f
private const val KEY_HEIGHT = 56f
private const val KEY_PAD = 18f
private const val KEY_TRAVEL = 2f
private const val KEY_HELD_ALPHA = 0.8f
private const val TITLE_GAP = 24f
private const val CAPTION_GAP = 6f
private const val PILL_RADIUS = 14f
private const val PILL_PAD_X = 16f
private const val PILL_PAD_Y = 10f
private const val PILL_GAP = 7f
private const val PILL_ON_ALPHA = 0.28f
private const val DOT_SIZE = 8f
