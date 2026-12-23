@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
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
//? if = 1.8.9
//import org.lwjgl.input.Keyboard
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.KeyCap
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.SocialTextSecondary

@Composable
internal fun SprintKeys(actor: LivePlayerActor, ours: Boolean) {
    val theme = PolyTheme.current
    val key = remember { sprintKeyName() }
    val down = actor.keyDownState
    Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ROW_GAP.dp)) {
                KeyCap(
                    Modifier.graphicsLayer {
                        translationY = if (down) KEY_TRAVEL * density else 0f
                    },
                    height = KEY_HEIGHT.dp,
                    tint = if (down) PolyTheme.accent else null,
                ) {
                    val face = Modifier.fillMaxHeight().widthIn(min = KEY_HEIGHT.dp)
                    Box(
                        if (down) face.background(PolyTheme.accent, PolyTheme.shape(5.dp)) else face,
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            key,
                            Modifier.padding(horizontal = KEY_PAD.dp),
                            color = if (down) theme.accentTextColor else theme.textColor,
                            style = theme.typography.heading.copy(fontWeight = FontWeight.Medium),
                            maxLines = 1,
                            softWrap = false,
                        )
                    }
                }
                SprintState(sprinting = actor.sprintingState)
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
private fun SprintState(sprinting: Boolean) {
    val theme = PolyTheme.current
    val shape = PolyTheme.shape(PILL_RADIUS.dp)
    Row(
        Modifier
            .widthIn(min = 120.dp)
            .clip(shape)
            .background(if (sprinting) PolyTheme.accent.copy(alpha = PILL_ON_ALPHA) else theme.componentBackground, shape)
            .padding(horizontal = PILL_PAD_X.dp, vertical = PILL_PAD_Y.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PILL_GAP.dp, Alignment.CenterHorizontally),
    ) {
        Box(
            Modifier
                .size(DOT_SIZE.dp)
                .clip(PolyTheme.shape(DOT_SIZE.dp))
                .background(if (sprinting) PolyTheme.accent else theme.textColorSecondary),
        )
        Text(
            if (sprinting) "Sprinting" else "Walking",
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
    /*runCatching { legacyKeyName(Minecraft.getInstance().options.sprintKey.keyCode) }.getOrDefault(DEFAULT_KEY)
    *///?}

//? if = 1.8.9 {
/*private fun legacyKeyName(code: Int): String {
    if (code < 0) {
        return when (val button = code + MOUSE_OFFSET) {
            1 -> "Left Button"
            2 -> "Right Button"
            3 -> "Middle Button"
            else -> "Mouse $button"
        }
    }
    val name = Keyboard.getKeyName(code) ?: return "Key $code"
    LEGACY_KEY_NAMES[name]?.let { return it }
    if (name.startsWith("NUMPAD") && name.length > NUMPAD_PREFIX) return "Keypad " + name.substring(NUMPAD_PREFIX)
    if (name.length == 1 || (name.startsWith("F") && name.drop(1).all(Char::isDigit))) return name
    return name.lowercase().replaceFirstChar(Char::uppercaseChar)
}

private const val MOUSE_OFFSET = 101
private const val NUMPAD_PREFIX = 6
private val LEGACY_KEY_NAMES = mapOf(
    "LCONTROL" to "Left Control",
    "RCONTROL" to "Right Control",
    "LSHIFT" to "Left Shift",
    "RSHIFT" to "Right Shift",
    "LMENU" to "Left Alt",
    "RMENU" to "Right Alt",
    "LMETA" to "Left Win",
    "RMETA" to "Right Win",
    "SPACE" to "Space",
    "RETURN" to "Enter",
    "NUMPADENTER" to "Keypad Enter",
    "TAB" to "Tab",
    "CAPITAL" to "Caps Lock",
    "BACK" to "Backspace",
    "ESCAPE" to "Escape",
    "UP" to "Up Arrow",
    "DOWN" to "Down Arrow",
    "LEFT" to "Left Arrow",
    "RIGHT" to "Right Arrow",
    "INSERT" to "Insert",
    "DELETE" to "Delete",
    "HOME" to "Home",
    "END" to "End",
    "PRIOR" to "Page Up",
    "NEXT" to "Page Down",
    "GRAVE" to "`",
    "MINUS" to "-",
    "EQUALS" to "=",
    "LBRACKET" to "[",
    "RBRACKET" to "]",
    "BACKSLASH" to "\\",
    "SEMICOLON" to ";",
    "APOSTROPHE" to "'",
    "COMMA" to ",",
    "PERIOD" to ".",
    "SLASH" to "/",
    "ADD" to "Keypad +",
    "SUBTRACT" to "Keypad -",
    "MULTIPLY" to "Keypad *",
    "DIVIDE" to "Keypad /",
    "DECIMAL" to "Keypad .",
    "NUMLOCK" to "Num Lock",
    "SCROLL" to "Scroll Lock",
    "PAUSE" to "Pause",
)
*///?}

private const val DEFAULT_KEY = "Left Control"
private const val TITLE_SIZE = 22f
private const val ROW_GAP = 16f
private const val KEY_HEIGHT = 44f
private const val KEY_PAD = 18f
private const val KEY_TRAVEL = 2f
private const val TITLE_GAP = 10f
private const val CAPTION_GAP = 6f
private const val PILL_RADIUS = 14f
private const val PILL_PAD_X = 16f
private const val PILL_PAD_Y = 10f
private const val PILL_GAP = 7f
private const val PILL_ON_ALPHA = 0.28f
private const val DOT_SIZE = 8f
