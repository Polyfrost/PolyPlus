@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.onboarding.flow

import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.design.ui.components.Card
import org.polyfrost.design.ui.components.CardBorder
import org.polyfrost.design.ui.components.Chip
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.ToggleControl
import org.polyfrost.design.ui.components.ToggleRow
import org.polyfrost.design.ui.components.control
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.internal.OneConfigConfig
import org.polyfrost.oneconfig.internal.ui.sound.UiSounds
import org.polyfrost.polyplus.client.PolyPlusLobbyConfig
import org.polyfrost.polyplus.client.gui.Header
import org.polyfrost.polyplus.client.gui.OnboardingSlider
import org.polyfrost.polyplus.client.gui.ValueBadge
import org.polyfrost.polyplus.client.lobby.LobbyMusic
import kotlin.math.roundToInt

/**
 * The menu music and OneClient's interface sounds as three rows, each with its own on/off switch and a line saying
 * what it's set to. A row's chevron opens its options underneath it (tracks, individual sounds, volume), one row at a
 * time, so the page stays one list instead of swapping to another layout. Changes apply as they're made.
 */
@Composable
internal fun AmbiencePage(panelWidth: Float, contentTop: Float, contentBottom: Float) {
    Header("Continuing with", "Sounds & Music")
    var open by remember { mutableStateOf<Group?>(null) }
    fun toggle(group: Group) {
        open = if (open == group) null else group
    }

    // Centred in the content area; as a row opens, the list grows and re-centres along with it
    Box(
        Modifier.offset(0.dp, contentTop.dp).width(panelWidth.dp).height((contentBottom - contentTop).dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(Modifier.width(LIST_WIDTH.dp), verticalArrangement = Arrangement.spacedBy(ROW_GAP.dp)) {
            MusicGroup(open == Group.Music) { toggle(Group.Music) }
            InterfaceGroup(open == Group.Interface) { toggle(Group.Interface) }
            AmbienceGroup(open == Group.Ambience) { toggle(Group.Ambience) }
        }
    }
}

private enum class Group { Music, Interface, Ambience }

@Composable
private fun MusicGroup(open: Boolean, onExpand: () -> Unit) {
    var music by remember { mutableStateOf(PolyPlusLobbyConfig.lobbyMusic) }
    var muted by remember { mutableStateOf(PolyPlusLobbyConfig.lobbyMusicMuted) }
    var volume by remember { mutableFloatStateOf(PolyPlusLobbyConfig.lobbyMusicVolume) }
    val playing = !muted && music != LobbyMusic.OFF

    fun turn(on: Boolean) {
        if (on && music == LobbyMusic.OFF) {
            music = LobbyMusic.MATCH_SCENE
            PolyPlusLobbyConfig.lobbyMusic = music
        }
        muted = !on
        PolyPlusLobbyConfig.lobbyMusicMuted = muted
        PolyPlusLobbyConfig.save()
    }

    fun pick(track: LobbyMusic) {
        music = track
        PolyPlusLobbyConfig.lobbyMusic = track
        PolyPlusLobbyConfig.save()
    }

    val summary = when {
        !playing -> "Off"
        music == LobbyMusic.MINECRAFT -> "Minecraft music"
        else -> "${trackLabel(music)} · ${volume.roundToInt()}%"
    }
    Group("Menu music", summary, playing, open, ::turn, onExpand) {
        Caption(if (playing) "Follow the scene, use Minecraft music, or pick a track" else "Turn on menu music to choose a track")
        Column(verticalArrangement = Arrangement.spacedBy(CHIP_GAP.dp)) {
            listOf(WIDE_TRACKS).plus(SCENE_ROWS).forEach { tracks ->
                val width = (BODY_WIDTH - CHIP_GAP * (tracks.size - 1)) / tracks.size
                Row(horizontalArrangement = Arrangement.spacedBy(CHIP_GAP.dp)) {
                    tracks.forEach { track ->
                        Chip(trackLabel(track), playing && music == track, { pick(track) }, Modifier.width(width.dp), enabled = playing, role = A11yRole.Option)
                    }
                }
            }
        }
        if (music == LobbyMusic.MINECRAFT) {
            Note("Change in Settings > Sound > Music")
        } else {
            VolumeRow("Music volume", volume, playing, PolyPlusLobbyConfig::save) {
                volume = it
                PolyPlusLobbyConfig.lobbyMusicVolume = it
            }
        }
    }
}

@Composable
private fun InterfaceGroup(open: Boolean, onExpand: () -> Unit) {
    var sounds by remember { mutableStateOf(OneConfigConfig.enableUISounds) }
    var menus by remember { mutableStateOf(OneConfigConfig.enableUIMenuSounds) }
    var clicks by remember { mutableStateOf(OneConfigConfig.enableUIClickSounds) }
    var sliders by remember { mutableStateOf(OneConfigConfig.enableUISliderSounds) }
    var hud by remember { mutableStateOf(OneConfigConfig.enableHudEditorSounds) }
    var volume by remember { mutableFloatStateOf(OneConfigConfig.uiSoundVolume) }

    val count = listOf(menus, clicks, sliders, hud).count { it }
    val summary = if (!sounds) "Off" else "$count of 4 sounds · ${volume.roundToInt()}%"
    Group("Interface sounds", summary, sounds, open, {
        sounds = it
        OneConfigConfig.enableUISounds = it
        saveOneConfig()
    }, onExpand) {
        Column(verticalArrangement = Arrangement.spacedBy(SWITCH_GAP.dp)) {
            SoundSwitch("Opening menus", menus, sounds) { menus = it; OneConfigConfig.enableUIMenuSounds = it }
            SoundSwitch("Clicking buttons", clicks, sounds) { clicks = it; OneConfigConfig.enableUIClickSounds = it }
            SoundSwitch("Moving sliders", sliders, sounds) { sliders = it; OneConfigConfig.enableUISliderSounds = it }
            SoundSwitch("Editing the on-screen HUD", hud, sounds) { hud = it; OneConfigConfig.enableHudEditorSounds = it }
        }
        VolumeRow("Interface volume", volume, sounds, ::saveOneConfig) {
            volume = it
            OneConfigConfig.uiSoundVolume = it
        }
    }
}

/** The soft loop behind OneClient's menus, with what it does to the game's music and its volume */
@Composable
private fun AmbienceGroup(open: Boolean, onExpand: () -> Unit) {
    var ambience by remember { mutableStateOf(OneConfigConfig.enableUIAmbience) }
    var ducking by remember { mutableStateOf(OneConfigConfig.enableUIMusicDucking) }
    var volume by remember { mutableFloatStateOf(OneConfigConfig.uiAmbienceVolume) }

    val summary = if (!ambience) "Off" else "Soft background sound · ${volume.roundToInt()}%"
    Group("Ambient sound", summary, ambience, open, {
        ambience = it
        OneConfigConfig.enableUIAmbience = it
        UiSounds.refreshAmbience()
        saveOneConfig()
    }, onExpand) {
        SoundSwitch("Lower game music during ambient sound", ducking, ambience) {
            ducking = it
            OneConfigConfig.enableUIMusicDucking = it
            UiSounds.refreshAmbience()
        }
        VolumeRow("Ambience volume", volume, ambience, ::saveOneConfig) {
            volume = it
            OneConfigConfig.uiAmbienceVolume = it
            UiSounds.refreshAmbience()
        }
    }
}

/**
 * One group: its name and current setting on the left, a chevron that opens its options and its on/off switch on
 * the right. The options slide open beneath the header inside the same card.
 */
@Composable
private fun Group(
    title: String,
    summary: String,
    on: Boolean,
    open: Boolean,
    onTurn: (Boolean) -> Unit,
    onExpand: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val theme = PolyTheme.current
    val turn by Motion.animateFloatAsState(if (open) 180f else 0f, label = "chevron")
    Card(Modifier.width(LIST_WIDTH.dp), hoverGlow = false, border = CardBorder.Solid) {
        Column {
            Row(Modifier.width(LIST_WIDTH.dp).height(HEADER_HEIGHT.dp), verticalAlignment = Alignment.CenterVertically) {
                // The name, the setting line and the chevron are one target that opens the options
                Row(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .control(
                            if (open) "Hide $title options" else "Show $title options",
                            onExpand,
                            indication = false,
                        )
                        .padding(start = PADDING.dp, end = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(title, style = theme.typography.body.copy(fontWeight = FontWeight.SemiBold))
                        Text(summary, color = theme.mutedText, style = theme.typography.small)
                    }
                    Text(if (open) "Less" else "Options", color = theme.mutedText, style = theme.typography.label)
                    Spacer(Modifier.width(4.dp))
                    Icon("down", null, Modifier.size(CHEVRON.dp).graphicsLayer { rotationZ = turn }, tint = theme.mutedText)
                }
                Switch(on, onTurn, label = title, stateLabel = false)
                Spacer(Modifier.width(PADDING.dp))
            }
            AnimatedVisibility(
                open,
                enter = Motion.enter(expandVertically(tween(EXPAND_MS), expandFrom = Alignment.Top) + fadeIn(tween(EXPAND_MS))),
                exit = Motion.exit(shrinkVertically(tween(EXPAND_MS), shrinkTowards = Alignment.Top) + fadeOut(tween(EXPAND_MS))),
            ) {
                Column(
                    Modifier.padding(start = PADDING.dp, end = PADDING.dp, bottom = PADDING.dp),
                    verticalArrangement = Arrangement.spacedBy(BODY_GAP.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
private fun Caption(text: String) {
    val theme = PolyTheme.current
    Text(text, color = theme.mutedText, style = theme.typography.small)
}

/** One sound type that can be switched on or off by itself */
@Composable
private fun SoundSwitch(label: String, on: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) {
    // A switched-off group shows every switch off; the saved positions come back with the group
    ToggleRow(
        label,
        on && enabled,
        {
            onChange(it)
            saveOneConfig()
        },
        // Reaches past the text on both sides, so its hover outline has room around it
        Modifier.requiredWidth((BODY_WIDTH + HOVER_ROOM * 2f).dp).height(ROW_HEIGHT.dp),
        enabled = enabled,
        control = ToggleControl.Switch,
        // Already inside the group's card, and lined up with its header and volume row
        framed = false,
        size = ControlSize.Compact,
        contentPadding = PaddingValues(horizontal = HOVER_ROOM.dp),
    )
}

@Composable
private fun VolumeRow(title: String, volume: Float, enabled: Boolean, onRelease: () -> Unit, onChange: (Float) -> Unit) {
    val theme = PolyTheme.current
    Row(Modifier.width(BODY_WIDTH.dp).height(ROW_HEIGHT.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Volume", Modifier.width(VOLUME_LABEL_WIDTH.dp), color = theme.textColor, style = theme.typography.label)
        if (!enabled) {
            // A switched-off group keeps no accent-coloured slider fill; the saved level is just stated
            Text("${volume.roundToInt()}% when on", color = theme.mutedText, style = theme.typography.label)
            return@Row
        }
        OnboardingSlider(
            progress = (volume / MAX_VOLUME).coerceIn(0f, 1f),
            width = BODY_WIDTH - VOLUME_LABEL_WIDTH - BADGE_GAP - BADGE_WIDTH,
            enabled = enabled,
            label = title,
            valueText = { "${stepped(it * MAX_VOLUME).roundToInt()}%" },
            keyStep = VOLUME_STEP / MAX_VOLUME,
            onRelease = onRelease,
        ) { onChange(stepped(it * MAX_VOLUME)) }
        Spacer(Modifier.width(BADGE_GAP.dp))
        ValueBadge("${volume.roundToInt()}%", BADGE_WIDTH.dp, BADGE_HEIGHT.dp, Alignment.Center)
    }
}

/** Stands in for a volume slider when the game's own setting controls it, keeping the row's label in place */
@Composable
private fun Note(text: String) {
    val theme = PolyTheme.current
    Row(Modifier.width(BODY_WIDTH.dp).height(ROW_HEIGHT.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Volume", Modifier.width(VOLUME_LABEL_WIDTH.dp), color = theme.textColor, style = theme.typography.label)
        Text(text, color = theme.mutedText, style = theme.typography.label)
    }
}

private fun saveOneConfig() {
    runCatching { OneConfigConfig.INSTANCE?.save() }
}

/** Friendlier names for this page; the lobby's Customize panel keeps its own */
private fun trackLabel(track: LobbyMusic): String = if (track == LobbyMusic.MATCH_SCENE) "Auto-match scene" else track.toString()

internal const val AMBIENCE_SPEECH =
    "Sounds and Music. Turn menu music, interface sounds and ambient sound on or off. " +
        "Open a group's options to pick a track, choose which interface sounds play, or set its volume."

private fun stepped(value: Float): Float = ((value / VOLUME_STEP).roundToInt() * VOLUME_STEP).coerceIn(0f, MAX_VOLUME)

// The two longer-named picks share a wide row, the scene tracks fill the rows below
private val WIDE_TRACKS = listOf(LobbyMusic.MATCH_SCENE, LobbyMusic.MINECRAFT)
private val SCENE_ROWS = LobbyMusic.entries.filter { it != LobbyMusic.OFF && it !in WIDE_TRACKS }.chunked(TRACK_COLUMNS)

private const val LIST_WIDTH = 560f
private const val PADDING = 16f
private const val BODY_WIDTH = LIST_WIDTH - PADDING * 2f
private const val HEADER_HEIGHT = 58f
private const val ROW_GAP = 10f
private const val BODY_GAP = 10f
private const val CHIP_GAP = 8f
private const val SWITCH_GAP = 6f
private const val HOVER_ROOM = 8f
private const val ROW_HEIGHT = 28f
private const val CHEVRON = 14f
private const val EXPAND_MS = 220
private const val TRACK_COLUMNS = 4
private const val VOLUME_LABEL_WIDTH = 62f
private const val BADGE_WIDTH = 48f
private const val BADGE_HEIGHT = 24f
private const val BADGE_GAP = 12f
private const val MAX_VOLUME = 100f
private const val VOLUME_STEP = 5f
