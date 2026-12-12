@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui.gamesocial

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.ProgressBar
import org.polyfrost.design.ui.components.Select
import org.polyfrost.design.ui.components.Slider
import org.polyfrost.design.ui.components.Switch
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.gui.lobbyshell.BackButton
import org.polyfrost.polyplus.client.gui.lobbyshell.VoiceButtons
import org.polyfrost.polyplus.client.gui.lobbysocial.DeviceVolume
import org.polyfrost.polyplus.client.gui.lobbysocial.FilterChip
import org.polyfrost.polyplus.client.gui.lobbysocial.LocalSocialLook
import org.polyfrost.polyplus.client.gui.lobbysocial.OptionRow
import org.polyfrost.polyplus.client.gui.lobbysocial.PageScroll
import org.polyfrost.polyplus.client.gui.lobbysocial.SettingsGroup
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButton
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellButtonKind
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellOnline
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellSegments
import org.polyfrost.polyplus.client.gui.lobbysocial.ShellSelect
import org.polyfrost.polyplus.client.gui.lobbysocial.ToolButton
import org.polyfrost.polyplus.client.gui.lobbysocial.TopBar
import org.polyfrost.polyplus.client.gui.lobbysocial.TopTitle
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.network.http.responses.Party
import org.polyfrost.polyplus.client.network.http.responses.PartyVoiceMode
import org.polyfrost.polyplus.client.party.NoiseSuppressor
import org.polyfrost.polyplus.client.party.PartyAudio
import org.polyfrost.polyplus.client.party.PartyRepository
import org.polyfrost.polyplus.client.party.PartyVoice
import org.polyfrost.polyplus.client.party.PartyVoiceSettings
import org.polyfrost.polyplus.client.party.VoiceAnnouncer
import org.polyfrost.polyplus.client.party.VoiceInputMode
import kotlin.math.roundToInt

private val Edge = 24.dp
private val RowRoom = 240.dp
private val MinControl = 150.dp
private val MaxControl = 280.dp
private val InputMenuWidth = 260.dp
private val MeterHeight = 8.dp
private val CompactRow = 32.dp
private val SegmentGap = 3.dp
private val SegmentHeight = 6.dp
private val GateHeight = 12.dp
private const val METER_SEGMENTS = 24
private const val METER_OFF_ALPHA = 0.12f
private const val UNSUPPORTED = "Doesn't work on this computer."
private const val LEVEL_DETAIL = "How loud your mic is right now."

private val VoiceModes = listOf(PartyVoiceMode.Party to "Everyone", PartyVoiceMode.Proximity to "Proximity")

private class VoiceChoices {
    var inputMode by mutableStateOf(PartyVoiceSettings.inputMode())
    var sensitivity by mutableStateOf(PartyVoiceSettings.sensitivity())
    var automatic by mutableStateOf(PartyVoiceSettings.autoSensitivity())
    var suppressing by mutableStateOf(PartyVoiceSettings.noiseSuppression())
    var strength by mutableStateOf(PartyVoiceSettings.noiseStrength())
    var echo by mutableStateOf(PartyVoiceSettings.echoCancellation())
    var announce by mutableStateOf(PartyVoiceSettings.announceJoins())
    val rnnoise = NoiseSuppressor.available

    val autoOn: Boolean get() = automatic && rnnoise
    val suppressOn: Boolean get() = suppressing && rnnoise

    fun pickInput(mode: VoiceInputMode) {
        inputMode = mode
        PartyVoiceSettings.setInputMode(mode)
    }

    fun changeSensitivity(value: Float) {
        sensitivity = value
        PartyVoiceSettings.setSensitivity(value)
    }

    fun changeAutomatic(on: Boolean) {
        automatic = on
        PartyVoiceSettings.setAutoSensitivity(on)
    }

    fun changeSuppression(on: Boolean) {
        suppressing = on
        PartyVoiceSettings.setNoiseSuppression(on)
    }

    fun changeStrength(value: Float) {
        strength = value
        PartyVoiceSettings.setNoiseStrength(value)
    }

    fun changeEcho(on: Boolean) {
        echo = on
        PartyVoiceSettings.setEchoCancellation(on)
    }

    fun changeAnnounce(on: Boolean) {
        announce = on
        PartyVoiceSettings.setAnnounceJoins(on)
    }
}

@Composable
internal fun VoicePane(window: SocialWindowState, modifier: Modifier) {
    val palette = shellPalette()
    val current by PartyRepository.party.collectAsState()
    val voice by PartyVoice.ui.collectAsState()
    val party = current
    val back = LocalSocialLook.current.backButton
    DisposableEffect(Unit) { onDispose { PartyVoice.setMicTest(false) } }
    Column(modifier.background(palette.main)) {
        TopBar {
            if (back) BackButton(window::closeVoice)
            TopTitle("Voice and devices", voiceStatus(party, voice), Modifier.weight(1f))
            if (party != null) VoiceButtons(party)
            if (!back) ToolButton("close", "Close voice settings", window::closeVoice)
        }
        Row(Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = 16.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip("Voice", window.voiceTab == VoiceTab.Settings, 0) { window.voiceTab = VoiceTab.Settings }
            FilterChip("Soundboard", window.voiceTab == VoiceTab.Soundboard, 0) { window.voiceTab = VoiceTab.Soundboard }
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f)) {
            val control = (maxWidth - Edge * 2 - RowRoom).coerceIn(MinControl, MaxControl)
            PageScroll(Modifier.fillMaxSize()) {
                when (window.voiceTab) {
                    VoiceTab.Settings -> VoiceSettings(party, voice, control)
                    VoiceTab.Soundboard -> SoundboardSettings(control)
                }
            }
        }
    }
}

@Composable
private fun VoiceSettings(party: Party?, voice: PartyVoice.Ui, control: Dp) {
    val choices = remember { VoiceChoices() }
    SettingsGroup("Input") {
        OptionRow("Microphone", null, true) { DeviceSelect(true, control) }
        OptionRow("Mic volume", null, false) { DeviceVolume(true, Modifier.width(control), label = null) }
        OptionRow("Input mode", inputHint(choices.inputMode), false) {
            ShellSelect(choices.inputMode, VoiceInputMode.entries, ::inputLabel, ::inputDetail, InputMenuWidth, onSelect = choices::pickInput)
        }
        if (choices.inputMode == VoiceInputMode.PUSH_TO_TALK) {
            OptionRow("Mic level", LEVEL_DETAIL, false) { LevelBars(null, Modifier.width(control)) }
        } else {
            OptionRow("Automatic sensitivity", if (choices.rnnoise) "Opens your mic when it hears your voice." else UNSUPPORTED, false) {
                Switch(choices.autoOn, choices::changeAutomatic, enabled = choices.rnnoise, stateLabel = false)
            }
            if (choices.autoOn) {
                OptionRow("Mic level", LEVEL_DETAIL, false) { LevelBars(null, Modifier.width(control)) }
            } else {
                OptionRow("Sensitivity", "Your mic opens when the level passes the line.", false) {
                    Column(Modifier.width(control), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Slider(
                            value = choices.sensitivity,
                            onValueChange = choices::changeSensitivity,
                            modifier = Modifier.fillMaxWidth(),
                            range = 0f..100f,
                            step = 1f,
                            onValueChangeFinished = { PolyPlusConfig.save() },
                            contentDescription = "Voice activity sensitivity",
                        )
                        LevelBars(choices.sensitivity / 100f, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
    SettingsGroup("Output") {
        OptionRow("Speakers", null, true) { DeviceSelect(false, control) }
        OptionRow("Speaker volume", null, false) { DeviceVolume(false, Modifier.width(control), label = null) }
    }
    if (party != null) {
        SettingsGroup("Party") {
            val leader = PartyRepository.isLeader(party)
            val mode = if (party.settings.voiceMode == PartyVoiceMode.Proximity) PartyVoiceMode.Proximity else PartyVoiceMode.Party
            OptionRow("Voice mode", if (leader) "Everyone in the party, or only players near you." else "Only the party leader can change this.", true) {
                ShellSegments(VoiceModes, mode, { PartyRepository.setVoiceMode(it) }, enabled = leader)
            }
        }
    }
    SettingsGroup("Sound processing") {
        OptionRow("Noise suppression", if (choices.rnnoise) "Cuts out fans, typing and other background noise." else UNSUPPORTED, true) {
            Switch(choices.suppressOn, choices::changeSuppression, enabled = choices.rnnoise, stateLabel = false)
        }
        if (choices.suppressOn) {
            OptionRow("Strength", "Higher removes more noise, but can muffle your voice.", false) {
                PercentSlider(choices.strength, 100f, Modifier.width(control), "Noise suppression strength", choices::changeStrength)
            }
        }
        OptionRow("Echo cancellation", echoHint(choices.echo), false) {
            Switch(choices.echo, choices::changeEcho, stateLabel = false)
        }
    }
    SettingsGroup("Mic test") {
        OptionRow("Test your mic", micTestHint(voice), true) {
            ShellButton(
                if (voice.micTest) "Stop test" else "Test mic",
                { PartyVoice.setMicTest(!voice.micTest) },
                kind = if (voice.micTest) ShellButtonKind.Primary else ShellButtonKind.Outline,
            )
        }
    }
    if (VoiceAnnouncer.SUPPORTED) {
        SettingsGroup("Announcements") {
            OptionRow("Read out voice joins", "Says out loud when someone joins or leaves voice.", true) {
                Switch(choices.announce, choices::changeAnnounce, stateLabel = false)
            }
        }
    }
}

@Composable
internal fun VoiceOptions(voice: PartyVoice.Ui) {
    val choices = remember { VoiceChoices() }
    Section("Talking") {
        WideRow("Input") { modifier -> InputControl(choices.inputMode, modifier, choices::pickInput) }
        if (choices.inputMode == VoiceInputMode.PUSH_TO_TALK) {
            WideRow("Mic level") { modifier -> Box(modifier) { LevelMeter(null) } }
        } else {
            SettingRow("Automatic sensitivity") {
                Switch(checked = choices.autoOn, onCheckedChange = choices::changeAutomatic, enabled = choices.rnnoise)
            }
            WideRow(if (choices.autoOn) "Mic level" else "Sensitivity") { modifier ->
                Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!choices.autoOn) {
                        Slider(
                            value = choices.sensitivity,
                            onValueChange = choices::changeSensitivity,
                            modifier = Modifier.fillMaxWidth(),
                            range = 0f..100f,
                            step = 1f,
                            onValueChangeFinished = { PolyPlusConfig.save() },
                            contentDescription = "Voice activity sensitivity",
                        )
                    }
                    LevelMeter(if (choices.autoOn) null else choices.sensitivity / 100f)
                }
            }
            inputHint(choices.inputMode)?.let { VoiceHint(it) }
        }
    }
    Section("Sound processing") {
        SettingRow("Noise suppression") {
            Switch(checked = choices.suppressOn, onCheckedChange = choices::changeSuppression, enabled = choices.rnnoise)
        }
        if (choices.suppressOn) {
            WideRow("Strength") { modifier ->
                PercentSlider(choices.strength, 100f, modifier, "Noise suppression strength", choices::changeStrength)
            }
        }
        if (!choices.rnnoise) VoiceHint("Noise suppression and automatic sensitivity don't work on this computer.")
        SettingRow("Echo cancellation") {
            Switch(checked = choices.echo, onCheckedChange = choices::changeEcho)
        }
        VoiceHint(echoHint(choices.echo))
    }
    Section("Mic test") {
        MicTestButton(voice)
        VoiceHint(micTestHint(voice))
    }
    if (VoiceAnnouncer.SUPPORTED) Section("Announcements") {
        SettingRow("Read out voice joins") {
            Switch(checked = choices.announce, onCheckedChange = choices::changeAnnounce)
        }
    }
}

private fun inputHint(mode: VoiceInputMode): String? =
    "Set a Push to Mute key in PolyPlus keybinds.".takeIf { mode == VoiceInputMode.PUSH_TO_MUTE && !PolyPlusConfig.voicePushToMuteKeybind.isBound }

private fun echoHint(echo: Boolean): String = if (echo) {
    "Filters your party's voices and sounds out of your mic, so they don't hear themselves through your speakers."
} else {
    "Turn this on if you use speakers and your party hears themselves."
}

private fun micTestHint(voice: PartyVoice.Ui): String = when {
    voice.micTestFailed -> "Couldn't open your microphone. Check which one is selected and try again."
    voice.micTest -> "Talk and you'll hear yourself. Wear headphones so you don't get an echo."
    else -> "Hear what your party hears, with noise suppression and your volume applied."
}

private fun inputLabel(mode: VoiceInputMode): String = when (mode) {
    VoiceInputMode.VOICE_ACTIVITY -> "Voice activity"
    VoiceInputMode.PUSH_TO_TALK -> "Push to talk"
    VoiceInputMode.PUSH_TO_MUTE -> "Push to mute"
}

private fun inputDetail(mode: VoiceInputMode): String = when (mode) {
    VoiceInputMode.VOICE_ACTIVITY -> "Your mic opens when you talk"
    VoiceInputMode.PUSH_TO_TALK -> "Hold a key to talk"
    VoiceInputMode.PUSH_TO_MUTE -> "Hold a key to go quiet"
}

private fun deviceName(device: String): String = PartyAudio.deviceLabel(device).ifBlank { "Default" }

@Composable
private fun MicTestButton(voice: PartyVoice.Ui) {
    TextButton(
        text = if (voice.micTest) "Stop test" else "Test mic",
        onClick = { PartyVoice.setMicTest(!voice.micTest) },
        active = voice.micTest,
    )
}

@Composable
private fun LevelBars(threshold: Float?, modifier: Modifier) {
    val palette = shellPalette()
    val level by PartyVoice.inputLevel.collectAsState()
    val position = PartyVoiceSettings.levelPosition(level)
    val open = threshold == null || position >= threshold
    val lit = (position * METER_SEGMENTS).roundToInt()
    val off = palette.text.copy(alpha = palette.text.alpha * METER_OFF_ALPHA)
    BoxWithConstraints(modifier.height(GateHeight), contentAlignment = Alignment.CenterStart) {
        Row(Modifier.fillMaxWidth().height(SegmentHeight), horizontalArrangement = Arrangement.spacedBy(SegmentGap)) {
            repeat(METER_SEGMENTS) { index ->
                val fill = when {
                    index >= lit -> off
                    open -> ShellOnline
                    else -> palette.faint
                }
                Box(Modifier.weight(1f).fillMaxHeight().clip(PolyTheme.shape(2.dp)).background(fill))
            }
        }
        if (threshold != null) {
            Box(
                Modifier
                    .offset(x = (maxWidth * threshold - 1.dp).coerceAtLeast(0.dp))
                    .width(2.dp)
                    .fillMaxHeight()
                    .clip(PolyTheme.shape(1.dp))
                    .background(palette.text),
            )
        }
    }
}

@Composable
private fun LevelMeter(threshold: Float?) {
    val level by PartyVoice.inputLevel.collectAsState()
    val position = PartyVoiceSettings.levelPosition(level)
    val open = threshold == null || position >= threshold
    BoxWithConstraints(Modifier.fillMaxWidth().height(MeterHeight), contentAlignment = Alignment.CenterStart) {
        ProgressBar(
            position,
            Modifier.fillMaxWidth(),
            tint = if (open) Color.Unspecified else PolyTheme.current.mutedText,
            thickness = MeterHeight,
        )
        if (threshold != null) {
            Box(
                Modifier
                    .offset(x = (maxWidth * threshold - 1.dp).coerceAtLeast(0.dp))
                    .width(2.dp)
                    .height(MeterHeight + 6.dp)
                    .background(PolyTheme.current.textColor),
            )
        }
    }
}

private fun voiceStatus(party: Party?, voice: PartyVoice.Ui): String = when {
    !PartyVoiceSettings.voiceAvailable() -> "Voice isn't available here"
    party == null -> "Join a party to use voice"
    voice.inVoice && voice.connectFailed -> "Couldn't connect to voice"
    voice.inVoice -> "Connected"
    voice.elsewhere -> "Voice is active in another client"
    voice.cantJoin -> "Can't join voice"
    else -> "Not in voice"
}

@Composable
internal fun Section(title: String, rows: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = PolyTheme.current.mutedText, style = PolyTheme.current.typography.small.copy(fontWeight = FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        rows()
    }
}

@Composable
internal fun WideRow(label: String, content: @Composable (Modifier) -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = PolyTheme.current.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        content(Modifier.fillMaxWidth())
    }
}

@Composable
private fun SettingRow(label: String, control: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().height(CompactRow), verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f), style = PolyTheme.current.typography.body, maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        control()
    }
}

@Composable
private fun DeviceSelect(input: Boolean, width: Dp) {
    var device by remember(input) { mutableStateOf(if (input) PartyVoiceSettings.inputDevice() else PartyVoiceSettings.outputDevice()) }
    var scans by remember { mutableStateOf(0) }
    val options = remember(input, device, scans) {
        val devices = listOf("") + if (input) PartyAudio.inputDevices() else PartyAudio.outputDevices()
        if (device in devices) devices else devices + device
    }
    ShellSelect(device, options, ::deviceName, menuWidth = width, modifier = Modifier.width(width), onOpen = { scans++ }) { option ->
        device = option
        if (input) PartyVoiceSettings.setInputDevice(option) else PartyVoiceSettings.setOutputDevice(option)
    }
}

@Composable
private fun InputControl(mode: VoiceInputMode, modifier: Modifier, onSelect: (VoiceInputMode) -> Unit) {
    Select(
        selected = mode,
        options = VoiceInputMode.entries,
        onSelect = onSelect,
        modifier = modifier,
        label = ::inputLabel,
        contentDescription = "Input mode",
    )
}
