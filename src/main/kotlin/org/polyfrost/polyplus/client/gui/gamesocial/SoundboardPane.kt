@file:OptIn(ExperimentalOneConfigUiApi::class, ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.gamesocial

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.polyfrost.oneconfig.api.platform.v1.DesktopHelper
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.oneconfig.api.ui.v1.api.TinyFdApi
import org.polyfrost.design.ui.components.ConfirmDialog
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.utils.v1.Multithreading
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons
import org.polyfrost.polyplus.client.gui.lobbysocial.EmptyBlock
import org.polyfrost.polyplus.client.gui.lobbysocial.HLine
import org.polyfrost.polyplus.client.gui.lobbysocial.NoteBanner
import org.polyfrost.polyplus.client.gui.lobbysocial.NoteTone
import org.polyfrost.polyplus.client.gui.lobbysocial.OptionRow
import org.polyfrost.polyplus.client.gui.lobbysocial.SettingsGroup
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButtonKind
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellLine
import org.polyfrost.polyplus.client.gui.lobbysocial.SmallNote
import org.polyfrost.polyplus.client.gui.lobbysocial.SquareButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ToolButton
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.party.PartyVoiceSettings
import org.polyfrost.polyplus.client.party.soundboard.SoundDecoder
import org.polyfrost.polyplus.client.party.soundboard.Soundboard
import org.polyfrost.polyplus.client.social.PlayerNamesRepository
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.nio.file.Path
import kotlin.math.roundToInt

private const val PLAY_ICON = "assets/polyplus/mainmenu/play-circle.svg"
private const val STOP_ICON = "assets/polyplus/mainmenu/stop-circle.svg"
private const val SOUND_ICON = "assets/polyplus/mainmenu/music-note.svg"
private const val STAR = "star"
private const val STAR_FILLED = "star-filled"
private const val FOLDER = "folder"
private const val SOUNDS_ON = "assets/polyplus/mainmenu/volume-max.svg"
private const val SOUNDS_OFF = "assets/polyplus/mainmenu/volume-x.svg"
private val SoundVolumeWidth = 132.dp
private val CompactVolumeWidth = 72.dp

@Composable
internal fun ColumnScope.SoundboardSettings(control: Dp?) {
    val sounds by Soundboard.sounds.collectAsState()
    val playing by Soundboard.playing.collectAsState()
    val problem by Soundboard.problem.collectAsState()
    val voice by PartyVoice.ui.collectAsState()
    val party by PartyRepository.party.collectAsState()
    val blocked = party?.let { PartyRepository.self(it)?.soundboardMuted } == true
    var notice by remember { mutableStateOf<String?>(null) }
    var picking by remember { mutableStateOf(false) }
    var removing by remember { mutableStateOf<Soundboard.Sound?>(null) }
    LaunchedEffect(Unit) { Soundboard.reload() }

    fun addSound() {
        if (picking) return
        picking = true
        PolyPlusClient.SCOPE.launch {
            val picked = withContext(Dispatchers.IO) { runCatching { pickSound() }.getOrNull() }
            val error = picked?.let { Soundboard.add(it) }
            ClientPlatform.runOnMain {
                picking = false
                notice = error
            }
        }
    }

    fun dismiss() {
        notice = null
        Soundboard.clearProblem()
    }

    fun openFolder() {
        Multithreading.submit { DesktopHelper.open(Soundboard.folder.toFile()) }
    }

    val status = when {
        blocked -> "Your party leader muted your soundboard. Only you will hear these."
        !voice.inVoice -> "You're not in voice, so only you will hear these."
        !voice.soundsReady -> if (voice.deafened) "Undeafen to play sounds for your party." else "Your party can't hear sounds right now."
        else -> null
    }
    val message = notice ?: problem
    val ordered = remember(sounds, Soundboard.favorites) { Soundboard.ordered(sounds) }
    val others = party?.let(PartyRepository::others).orEmpty()
    val names by PlayerNamesRepository.names.collectAsState()
    val keyHint = "Set a Soundboard key in PolyPlus keybinds to play sounds from a wheel while you play. Starred sounds come first."
        .takeUnless { PolyPlusConfig.soundboardWheelKeybind.isBound }
    val memberHint = if (party?.let(PartyRepository::isLeader) == true) {
        "These only change what you hear. To mute someone's sounds for everyone, use their menu in the party list."
    } else {
        "These only change what you hear."
    }

    if (control == null) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            status?.let { VoiceHint(it) }
            message?.let {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(it, Modifier.weight(1f), color = PolyTheme.current.warning, style = PolyTheme.current.typography.small)
                    IconButton(icon = LobbyIcons.CLOSE, contentDescription = "Dismiss", onClick = ::dismiss, modifier = Modifier.size(28.dp), tooltipPlacement = TooltipPlacement.BelowCenter)
                }
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(text = if (picking) "Choosing..." else "Add sound", onClick = ::addSound, style = ControlStyle.Primary, enabled = !picking)
                IconButton(icon = FOLDER, contentDescription = "Open sounds folder", onClick = ::openFolder, modifier = Modifier.size(34.dp), tooltipPlacement = TooltipPlacement.BelowCenter)
                IconButton(icon = LobbyIcons.REFRESH, contentDescription = "Reload sounds", onClick = Soundboard::reload, modifier = Modifier.size(34.dp), tooltipPlacement = TooltipPlacement.BelowCenter)
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.End) {
                    if (playing.isNotEmpty()) TextButton(text = "Stop all", onClick = Soundboard::stopAll)
                }
            }
        }
        Section("Volume") {
            WideRow("Your party hears") { modifier -> PartyHearsSlider(modifier) }
            WideRow("You hear") { modifier -> YouHearSlider(modifier) }
            WideRow("Other people's sounds") { modifier -> OthersSlider(modifier) }
        }
        Section(if (sounds.isEmpty()) "Sounds" else "Sounds (${sounds.size})") {
            if (sounds.isEmpty()) {
                EmptyState(
                    title = "No sounds yet",
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    icon = FOLDER,
                    text = emptyText(),
                )
            } else {
                ordered.forEach { sound ->
                    if (removing?.id == sound.id) {
                        DeleteSoundRow(sound, { removing = null }) {
                            Soundboard.remove(sound)
                            removing = null
                        }
                    } else {
                        SoundRow(sound, sound.id in playing, true) { removing = sound }
                    }
                }
            }
            keyHint?.let { VoiceHint(it) }
        }
        if (others.isNotEmpty()) {
            Section("Party members' sounds") {
                others.forEach { member ->
                    MemberSoundRow(member.player, names[member.player] ?: PlayerNamesRepository.nameOr(member.player), member.soundboardMuted, true)
                }
                VoiceHint(memberHint)
            }
        }
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        status?.let { NoteBanner(if (blocked) "alert-triangle" else "info", it, if (blocked || voice.inVoice) NoteTone.Warn else NoteTone.Plain) }
        message?.let {
            NoteBanner("alert-triangle", it, NoteTone.Warn) {
                ToolButton("close", "Dismiss", ::dismiss, size = 24.dp, iconSize = 14.dp)
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShellButton(if (picking) "Choosing..." else "Add sound", ::addSound, kind = ShellButtonKind.Primary, icon = "plus", enabled = !picking)
            ShellButton("Open folder", ::openFolder)
            SquareButton("refresh-cw-01", "Reload sounds", Soundboard::reload, size = 34.dp)
            Box(Modifier.weight(1f))
            if (playing.isNotEmpty()) ShellButton("Stop all", Soundboard::stopAll)
        }
    }
    SettingsGroup("Volume") {
        OptionRow("Your party hears", "How loud your sounds are for your party.", true) { PartyHearsSlider(Modifier.width(control)) }
        OptionRow("You hear", "How loud your own sounds are for you.", false) { YouHearSlider(Modifier.width(control)) }
        OptionRow("Other people's sounds", "How loud your party's sounds are for you.", false) { OthersSlider(Modifier.width(control)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroup("Sounds", count = sounds.size.takeIf { it > 0 }) {
            if (sounds.isEmpty()) {
                EmptyBlock(SOUND_ICON, "No sounds yet", emptyText(), Modifier.fillMaxWidth())
            } else {
                ordered.forEachIndexed { index, sound ->
                    if (index > 0) HLine()
                    SoundRow(sound, sound.id in playing, false) { removing = sound }
                }
            }
        }
        keyHint?.let { SmallNote("info", it, Modifier.padding(start = 2.dp)) }
    }
    if (others.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsGroup("Party members' sounds") {
                others.forEachIndexed { index, member ->
                    if (index > 0) HLine()
                    MemberSoundRow(member.player, names[member.player] ?: PlayerNamesRepository.nameOr(member.player), member.soundboardMuted, false)
                }
            }
            SmallNote("info", memberHint, Modifier.padding(start = 2.dp))
        }
    }

    removing?.let { sound ->
        ConfirmDialog(
            title = "Delete ${sound.name}?",
            text = "This removes the file from your sounds folder.",
            confirmLabel = "Delete",
            dismissLabel = "Cancel",
            icon = LobbyIcons.TRASH,
            danger = true,
            onConfirm = {
                Soundboard.remove(sound)
                removing = null
            },
            onDismiss = { removing = null },
        )
    }
}

private fun emptyText(): String =
    "Add an ${SoundDecoder.FORMATS} file up to ${SoundDecoder.MAX_SECONDS} seconds long, or drop files into your sounds folder."

@Composable
private fun PartyHearsSlider(modifier: Modifier) {
    PercentSlider(PartyVoiceSettings.soundboardVolume(), 200f, modifier, "Soundboard volume for your party", PartyVoiceSettings::setSoundboardVolume)
}

@Composable
private fun YouHearSlider(modifier: Modifier) {
    PercentSlider(PartyVoiceSettings.soundboardMonitor(), 100f, modifier, "Soundboard volume for you", PartyVoiceSettings::setSoundboardMonitor)
}

@Composable
private fun OthersSlider(modifier: Modifier) {
    PercentSlider(PartyVoiceSettings.soundboardOthers(), 200f, modifier, "Volume of your party's sounds", PartyVoiceSettings::setSoundboardOthers)
}

@Composable
private fun SoundRow(sound: Soundboard.Sound, playing: Boolean, compact: Boolean, onRemove: () -> Unit) {
    val favorite = Soundboard.isFavorite(sound.id)
    var volume by remember(sound.id) { mutableStateOf(Soundboard.volumeOf(sound.id) * 100f) }
    Row(
        Modifier.fillMaxWidth().height(if (compact) 34.dp else 52.dp).padding(horizontal = if (compact) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
    ) {
        IconButton(
            icon = if (playing) STOP_ICON else PLAY_ICON,
            contentDescription = if (playing) "Stop ${sound.name}" else "Play ${sound.name}",
            onClick = { Soundboard.toggle(sound) },
            modifier = Modifier.size(if (compact) 30.dp else 34.dp),
            active = playing,
            tooltipPlacement = TooltipPlacement.BelowStart,
        )
        if (compact) {
            Text(
                sound.name,
                Modifier.weight(1f),
                style = PolyTheme.current.typography.body.copy(fontWeight = if (playing) FontWeight.Medium else FontWeight.Normal),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
            )
        } else {
            ShellLine(sound.name, 14.sp, Modifier.weight(1f), color = shellPalette().text, weight = if (playing) FontWeight.SemiBold else FontWeight.Medium)
        }
        IconButton(
            icon = if (favorite) STAR_FILLED else STAR,
            contentDescription = if (favorite) "Unstar" else "Star",
            onClick = { Soundboard.toggleFavorite(sound.id) },
            modifier = Modifier.size(30.dp),
            selected = favorite,
            tooltipPlacement = TooltipPlacement.BelowCenter,
        )
        Slider(
            value = volume,
            onValueChange = {
                volume = it
                Soundboard.setVolume(sound.id, it / 100f)
            },
            modifier = Modifier.width(if (compact) CompactVolumeWidth else SoundVolumeWidth),
            range = 0f..Soundboard.MAX_VOLUME * 100f,
            step = 5f,
            onValueChangeFinished = Soundboard::save,
            contentDescription = "${sound.name} volume",
        )
        if (!compact) ShellLine("${volume.roundToInt()}%", 12.sp, Modifier.width(40.dp), color = shellPalette().sub)
        IconButton(
            icon = LobbyIcons.TRASH,
            contentDescription = "Delete ${sound.name}",
            onClick = onRemove,
            modifier = Modifier.size(30.dp),
            danger = true,
            tooltipPlacement = TooltipPlacement.BelowEnd,
        )
    }
}

@Composable
private fun DeleteSoundRow(sound: Soundboard.Sound, onCancel: () -> Unit, onDelete: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(34.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Delete ${sound.name}?", Modifier.weight(1f), style = PolyTheme.current.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        TextButton(text = "Cancel", onClick = onCancel)
        TextButton(text = "Delete", onClick = onDelete, style = ControlStyle.Danger)
    }
}

@Composable
private fun MemberSoundRow(player: String, name: String, leaderMuted: Boolean, compact: Boolean) {
    val palette = shellPalette()
    val muted = PartyVoiceSettings.isSoundMuted(player)
    var volume by remember(player) { mutableStateOf(PartyVoiceSettings.soundVolumeOf(player) * 100f) }
    Row(
        Modifier.fillMaxWidth().height(if (compact) 40.dp else 56.dp).padding(horizontal = if (compact) 0.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 8.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (compact) 1.dp else 2.dp)) {
            if (compact) {
                Text(name, style = PolyTheme.current.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                if (leaderMuted) Text("Muted by the party leader", color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.caption, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
            } else {
                ShellLine(name, 14.sp, color = palette.text, weight = FontWeight.Medium)
                if (leaderMuted) ShellLine("Muted by the party leader", 12.sp, color = palette.sub)
            }
        }
        Slider(
            value = volume,
            onValueChange = {
                volume = it
                PartyVoiceSettings.setSoundVolume(player, it / 100f)
            },
            modifier = Modifier.width(if (compact) CompactVolumeWidth else SoundVolumeWidth),
            range = 0f..200f,
            step = 5f,
            enabled = !muted,
            contentDescription = "Volume of $name's sounds",
        )
        if (!compact) ShellLine("${volume.roundToInt()}%", 12.sp, Modifier.width(40.dp), color = palette.sub)
        IconButton(
            icon = if (muted) SOUNDS_OFF else SOUNDS_ON,
            contentDescription = if (muted) "Unmute $name's sounds" else "Mute $name's sounds",
            onClick = { PartyVoiceSettings.toggleSoundMute(player) },
            modifier = Modifier.size(30.dp),
            selected = muted,
            tooltipPlacement = TooltipPlacement.BelowEnd,
        )
    }
}

@Composable
internal fun PercentSlider(start: Float, max: Float, modifier: Modifier, description: String, onChange: (Float) -> Unit) {
    var percent by remember { mutableStateOf(start) }
    Row(modifier, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Slider(
            value = percent,
            onValueChange = {
                percent = it
                onChange(it)
            },
            modifier = Modifier.weight(1f),
            range = 0f..max,
            step = 5f,
            onValueChangeFinished = { PolyPlusConfig.save() },
            contentDescription = description,
        )
        Text("${percent.roundToInt()}%", Modifier.width(40.dp), style = PolyTheme.current.typography.small, maxLines = 1, softWrap = false)
    }
}

@Composable
internal fun VoiceHint(text: String) {
    Text(text, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small)
}

private fun pickSound(): Path? = TinyFdApi.getInstance().openFileSelector(
    "Choose a sound",
    null,
    SoundDecoder.EXTENSIONS.map { "*.$it" }.toTypedArray(),
    "Sound files",
)
