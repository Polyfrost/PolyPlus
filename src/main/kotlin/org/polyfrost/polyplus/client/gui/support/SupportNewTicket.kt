@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalLayoutApi::class)

package org.polyfrost.polyplus.client.gui.support

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.serialization.json.JsonObject
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.Checkbox
import org.polyfrost.design.ui.components.ControlSize
import org.polyfrost.design.ui.components.ControlStyle
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.LinkText
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.control
import org.polyfrost.polyplus.client.gui.SocialPanelShape
import org.polyfrost.polyplus.client.gui.SocialPopupBackground
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.TextButton
import org.polyfrost.design.ui.components.TextField
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.polyplus.client.gui.SocialWarnColor
import org.polyfrost.polyplus.client.gui.lobbysocial.hoverFill
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberHoverSource
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.client.gui.SocialBorderColor
import org.polyfrost.polyplus.client.gui.SocialBorderWidth
import org.polyfrost.polyplus.client.gui.SocialCardBackground
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.polyplus.client.gui.SocialSuccessText
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.SocialTextSecondary
import org.polyfrost.polyplus.client.network.http.responses.SupportArticle
import org.polyfrost.polyplus.client.network.http.responses.SupportIncident
import org.polyfrost.polyplus.client.network.http.responses.SupportIncidentChoice
import org.polyfrost.polyplus.client.network.http.responses.SupportProject
import org.polyfrost.polyplus.client.social.SupportClientInfo
import org.polyfrost.polyplus.client.social.SupportFiles
import org.polyfrost.polyplus.client.social.SupportNavigation
import org.polyfrost.polyplus.client.social.SupportRepository
import org.polyfrost.polyplus.client.social.SupportRoute
import org.polyfrost.polyplus.client.social.SupportTicketPrefill
import org.polyfrost.polyplus.client.party.VoiceHelp
import java.io.File
import java.util.UUID
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap

private const val DEFLECTION_DELAY_MS = 600L
private const val MAX_DEFLECTIONS = 3
private const val CATEGORY_COLUMNS = 4
private val CategoryMinWidth = 132.dp
private val CategoryGap = 8.dp
private const val MOD_ICONS = "assets/polyplus/modicons"
private val MOD_PICKER_WIDTH = 300.dp

private class NewTicketState(category: String?) {
    var category by mutableStateOf(category)
    var text by mutableStateOf("")
    var attachLog by mutableStateOf(category in LOG_CATEGORIES)
    var logTouched by mutableStateOf(false)
    var screenshots by mutableStateOf<List<File>>(emptyList())
    var pickingScreens by mutableStateOf(false)
    var project by mutableStateOf<SupportProject?>(null)
    var incident by mutableStateOf<SupportIncident?>(null)
    var incidentChoice by mutableStateOf<Boolean?>(null)
    var articles by mutableStateOf<List<SupportArticle>>(emptyList())
    var busy by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var askOpen by mutableStateOf(false)
    var newConfirmed by mutableStateOf(false)
    var reused by mutableStateOf<SupportRepository.QueuedOpening?>(null)
    var voice by mutableStateOf<JsonObject?>(null)
    var attachVoice by mutableStateOf(true)
    var showVoice by mutableStateOf(true)
    private var restoredChoice: SupportIncidentChoice? = null
    private var restoredProject: String? = null
    private var restoredModId: String? = null
    private var key = UUID.randomUUID().toString()
    private var sent: SupportRepository.NewTicket? = null

    fun keyed(form: SupportRepository.NewTicket): SupportRepository.NewTicket {
        val unkeyed = form.copy(idempotencyKey = "")
        if (sent != null && sent != unkeyed) key = UUID.randomUUID().toString()
        sent = unkeyed
        return form.copy(idempotencyKey = key)
    }

    fun reuse(opening: SupportRepository.QueuedOpening, projects: List<SupportProject>) {
        pick(opening.category)
        text = opening.content
        setLog(opening.attachLog)
        screenshots = opening.screenshots.map(::File).filter { it.isFile }
        project = null
        restoredProject = opening.projectId
        restoredChoice = opening.incident
        voice = opening.voice
        attachVoice = opening.attachVoice
        showVoice = opening.attachVoice
        reused = opening
        restoreProject(projects)
    }

    fun prefill(prefill: SupportTicketPrefill, projects: List<SupportProject>) {
        pick(prefill.category)
        voice = prefill.voice
        attachVoice = true
        showVoice = true
        restoredProject = null
        restoredModId = prefill.projectModId
        restoreProject(projects)
    }

    fun restoreProject(projects: List<SupportProject>) {
        restoredModId?.let { modId ->
            project = projects.firstOrNull { modId in it.modIds } ?: return
            restoredModId = null
            return
        }
        val id = restoredProject ?: return
        project = projects.firstOrNull { it.id == id } ?: return
        restoredProject = null
    }

    fun chooseProject(choice: SupportProject?) {
        restoredProject = null
        restoredModId = null
        project = choice
    }

    fun choiceFor(incident: SupportIncident?): Boolean? = restoredChoice?.takeIf { incident != null && it.incidentId == incident.id }?.mine

    fun pick(id: String) {
        category = id
        if (!logTouched) attachLog = id in LOG_CATEGORIES
        incident = null
        incidentChoice = null
    }

    fun setLog(on: Boolean) {
        logTouched = true
        attachLog = on
    }
}

@Composable
internal fun NewTicketForm(initialCategory: String?, modifier: Modifier, inlineSent: Boolean = false) {
    val state = remember { NewTicketState(initialCategory) }
    val limits by SupportRepository.limits.collectAsState()
    val projects by SupportRepository.projects.collectAsState()
    val installed = remember { SupportClientInfo.polyfrostMods().associateBy { it.id } }
    val options = remember(projects, installed) {
        projects.mapNotNull { project -> project.modIds.firstNotNullOfOrNull { installed[it] }?.let { ModOption(project, it.id, it.version) } }
    }
    val block = newTicketBlock()
    val reuse by SupportRepository.reuse.collectAsState()
    val prefill by SupportNavigation.prefill.collectAsState()

    LaunchedEffect(reuse) {
        if (reuse != null) SupportRepository.takeReuse()?.let { state.reuse(it, projects) }
    }
    LaunchedEffect(prefill) {
        if (prefill != null) SupportNavigation.takePrefill()?.let { state.prefill(it, projects) }
    }
    LaunchedEffect(projects) { state.restoreProject(projects) }
    LaunchedEffect(state.category, state.project) {
        val category = state.category ?: return@LaunchedEffect
        val projectId = state.project?.id
        SupportRepository.incidents(category, projectId) { list ->
            if (state.category != category || state.project?.id != projectId) return@incidents
            if (state.incident?.id != list.firstOrNull()?.id) {
                state.incident = list.firstOrNull()
                state.incidentChoice = state.choiceFor(state.incident)
            }
        }
    }
    LaunchedEffect(state.category, state.text) {
        delay(DEFLECTION_DELAY_MS)
        val category = state.category
        val text = state.text
        if (category == null && text.isBlank()) {
            state.articles = emptyList()
            return@LaunchedEffect
        }
        val job = SupportRepository.articles(category, text.takeIf { it.isNotBlank() }) { list ->
            if (state.category == category && state.text == text) state.articles = list.take(MAX_DEFLECTIONS)
        }
        try {
            job.join()
        } finally {
            job.cancel()
        }
    }

    Column(modifier) {
        Column(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 12.dp, top = 10.dp, bottom = 10.dp), verticalArrangement = Arrangement.Center) {
            Text("New ticket", color = SocialTextPrimary, style = supportStyle(17, FontWeight.SemiBold, 22))
            Text("Usually answered in minutes", color = SocialTextSecondary, style = supportStyle(13, line = 17))
        }
        Divider()
        if (block != null && state.reused == null) {
            LimitPage(block, Modifier.fillMaxWidth().weight(1f))
            return@Column
        }
        val sendable = block == null && !state.busy && !state.askOpen && state.category != null && state.text.isNotBlank()
        val scroll = rememberScrollState()
        LaunchedEffect(state.askOpen) {
            if (state.askOpen) {
                delay(16)
                scroll.animateScrollTo(scroll.maxValue)
            }
        }
        ScrollContainer(scroll, Modifier.fillMaxWidth().weight(1f)) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                block?.let {
                    NoticeCard(it.icon, SocialWarnColor, 0.10f, 0.45f) {
                        Text(it.title, color = SocialTextPrimary, style = supportStyle(15, FontWeight.SemiBold, 21), legacyFormatting = false)
                        Text(it.text, Modifier.padding(top = 3.dp), color = SocialTextSecondary, style = supportStyle(13, line = 19), legacyFormatting = false)
                    }
                }
                state.reused?.failed?.let { reason ->
                    NoticeCard(supportIcon("alert-triangle"), SocialWarnColor, 0.10f, 0.45f) {
                        Text("Your ticket wasn't sent", color = SocialTextPrimary, style = supportStyle(15, FontWeight.SemiBold, 21))
                        Text(reason, Modifier.padding(top = 3.dp), color = SocialTextSecondary, style = supportStyle(13, line = 19), legacyFormatting = false)
                        Text("Your message is below. Change it if you need to, then send it again.", Modifier.padding(top = 6.dp), color = SocialTextSecondary, style = supportStyle(13, line = 19))
                    }
                }
                state.incident?.let { IncidentBanner(state, it, sendable) }
                Field("What's it about?") { CategoryGrid(state) }
                Field("What happened?") {
                    AreaInput(state.text, { state.text = it.take(limits.maxMessageChars) }, "Describe the problem. What were you doing when it happened?")
                }
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    if (options.isNotEmpty()) {
                        Box(Modifier.weight(1f)) {
                            Field("Which mod?", optional = true) { ModPicker(state, options) }
                        }
                    }
                    Box(Modifier.weight(1f)) { Field("Screenshots") { ScreenshotPicker(state) } }
                }
                if (state.pickingScreens) ScreenshotList(state)
                Field("Files") { LogFile(state) }
                state.voice?.let { summary -> VoiceDetails(state, summary) }
                if (inlineSent) SentWithTicketSection()
                if (state.articles.isNotEmpty()) Suggestions(state.articles)
                if (state.askOpen) OpenTicketPrompt(state)
            }
        }
        Divider()
        Row(
            Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            val error = state.error
            if (error != null) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(supportIcon("alert-circle"), null, Modifier.padding(top = 2.dp).size(14.dp), tint = SocialDangerText)
                    Text(error, Modifier.weight(1f), color = SocialDangerText, style = supportStyle(13, line = 18), legacyFormatting = false)
                }
            } else {
                SupportNote("Support will see your Minecraft name and the files above.", modifier = Modifier.weight(1f))
            }
            SupportButton("Cancel", { SupportNavigation.go(SupportRoute.Home) })
            SupportButton(
                if (state.busy) "Sending…" else "Send ticket",
                { submit(state) },
                primary = true,
                enabled = sendable && state.incident == null,
            )
        }
    }
}

@Composable
private fun SentWithTicketSection() {
    var open by remember { mutableStateOf(false) }
    val source = rememberHoverSource()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(SocialPanelShape)
            .background(SocialCardBackground)
            .border(SocialBorderWidth, SocialBorderColor, SocialPanelShape),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .hoverFill(source, false, RectangleShape)
                .control("Sent with your ticket", { open = !open }, A11yRole.Button, checked = open, shape = SocialPanelShape, indication = false, interactionSource = source)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text("Sent with your ticket", color = SocialTextPrimary, style = supportStyle(14, FontWeight.SemiBold))
                Text("So staff don't have to ask.", color = SocialTextSecondary, style = supportStyle(12, line = 17))
            }
            Icon(supportIcon(if (open) "chevron-up" else "chevron-down"), if (open) "Hide details" else "Show details", Modifier.size(16.dp), tint = SocialTextSecondary)
        }
        if (open) {
            Column(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SentWithTicketDetails()
            }
        }
    }
}

@Composable
private fun Field(label: String, optional: Boolean = false, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, color = SocialTextPrimary, style = supportStyle(14, FontWeight.SemiBold))
            if (optional) Text("Optional", color = SupportFaint, style = supportStyle(14))
        }
        content()
    }
}

@Composable
private fun CategoryGrid(state: NewTicketState) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= CategoryMinWidth * CATEGORY_COLUMNS + CategoryGap * (CATEGORY_COLUMNS - 1)) CATEGORY_COLUMNS else 2
        Column(verticalArrangement = Arrangement.spacedBy(CategoryGap)) {
            SUPPORT_CATEGORIES.chunked(columns).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(CategoryGap)) {
                    row.forEach { category -> CategoryTile(category, state.category == category.id, Modifier.weight(1f)) { state.pick(category.id) } }
                    repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun CategoryTile(category: SupportCategory, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier
            .height(40.dp)
            .clip(shape)
            .background(if (selected) supportMix(SocialCardBackground, PolyTheme.accent, 0.14f) else SocialCardBackground)
            .border(SocialBorderWidth, if (selected) PolyTheme.accent else SocialBorderColor, shape)
            .control(category.label, onClick, A11yRole.Option, selected = selected, shape = shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val tint = if (selected) SocialTextPrimary else SocialTextSecondary
        Icon(category.icon, null, Modifier.size(16.dp), tint = tint)
        Text(category.label, color = tint, style = supportStyle(13, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
    }
}

@Composable
internal fun NoticeCard(icon: String, tone: Color, fill: Float, edge: Float, content: @Composable () -> Unit) {
    val shape = PolyTheme.shape(10.dp)
    Row(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(supportMix(SocialCardBackground, tone, fill))
            .border(SocialBorderWidth, supportMix(SocialBorderColor, tone, edge), shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(20.dp), tint = tone)
        Column(Modifier.weight(1f)) { content() }
    }
}

@Composable
private fun IncidentBanner(state: NewTicketState, incident: SupportIncident, sendable: Boolean) {
    NoticeCard(supportIcon("alert-triangle"), SocialWarnColor, 0.10f, 0.45f) {
        Text("KNOWN ISSUE", color = lerp(SocialTextPrimary, SocialWarnColor, 0.75f), style = supportStyle(11, FontWeight.Bold, spacing = 1.2f), maxLines = 1, softWrap = false)
        Text(incident.title, color = SocialTextPrimary, style = supportStyle(15, FontWeight.SemiBold, 21), legacyFormatting = false)
        incident.text?.let { Box(Modifier.padding(top = 3.dp)) { SupportRichText(it, SocialTextSecondary, supportStyle(13, line = 19)) } }
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SupportButton("This is my problem", { sendWithIncident(state, true) }, primary = true, small = true, enabled = sendable)
            SupportButton("It's something else", { sendWithIncident(state, false) }, small = true, enabled = sendable)
            incident.statusUrl?.let { url -> SupportButton("Status page", { ClientPlatform.openUri(url) }, icon = supportIcon("link-external-01"), small = true) }
        }
    }
}

@Composable
private fun ScreenshotPicker(state: NewTicketState) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        val shape = PolyTheme.shape(8.dp)
        state.screenshots.take(2).forEach { file -> ScreenshotThumb(file, shape) { state.screenshots = state.screenshots - file } }
        val line = if (state.pickingScreens) PolyTheme.accent else SocialBorderColor
        Box(
            Modifier
                .size(92.dp, 56.dp)
                .clip(shape)
                .background(SocialCardBackground)
                .drawBehind {
                    val stroke = 1.dp.toPx()
                    drawRoundRect(
                        line,
                        topLeft = Offset(stroke / 2, stroke / 2),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(8.dp.toPx()),
                        style = Stroke(stroke, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                    )
                }
                .control("Add screenshots", { state.pickingScreens = !state.pickingScreens }, shape = PolyTheme.shape(8.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(supportIcon("image-01"), "Add screenshots", Modifier.size(20.dp), tint = SupportFaint)
        }

    }
}

@Composable
private fun ScreenshotThumb(file: File, shape: Shape, onRemove: () -> Unit) {
    val image by produceState<ImageBitmap?>(null, file) {
        value = withContext(Dispatchers.IO) { runCatching { PolyBitmap.decode(file.readBytes())?.asComposeImageBitmap() }.getOrNull() }
    }
    Box(Modifier.size(92.dp, 56.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape)) {
        image?.let { Image(it, file.name, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Box(
            Modifier.align(Alignment.TopEnd).padding(4.dp).size(18.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.67f)).control("Remove ${file.name}", onRemove, shape = CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon("close", "Remove ${file.name}", Modifier.size(12.dp), tint = Color.White)
        }
    }
}

@Composable
private fun ScreenshotList(state: NewTicketState) {
    val files = remember { SupportFiles.screenshots() }
    val limits by SupportRepository.limits.collectAsState()
    val hasLog = remember { SupportFiles.latestLog() != null }
    val withLog = state.attachLog && hasLog
    val full = state.screenshots.size >= limits.attachmentsPerMessage - if (withLog) 1 else 0
    SupportCard {
        if (files.isEmpty()) {
            Text("No screenshots yet. Press F2 in game to take one.", color = SocialTextSecondary, style = supportStyle(12))
        }
        ScreenshotRows(files) { file ->
            val checked = file in state.screenshots
            Checkbox(
                checked = checked,
                onCheckedChange = { on -> state.screenshots = if (on) (state.screenshots + file).distinct() else state.screenshots - file },
                enabled = checked || !full,
                label = "${file.name} (${fileSize(file.length())})",
            )
        }
        if (files.isNotEmpty() && full) Text(filesLimitText(limits.attachmentsPerMessage, withLog),color = SocialTextSecondary, style = supportStyle(12))
        LinkText("Done", { state.pickingScreens = false })
    }
}

@Composable
private fun VoiceDetails(state: NewTicketState, summary: JsonObject) {
    val lines = remember(summary) { VoiceHelp.lines(summary) }
    val features = remember(summary) { VoiceHelp.features(summary) }
    var listFeatures by remember(summary) { mutableStateOf(false) }
    val toggle: @Composable () -> Unit = {
        Row(
            Modifier.control(if (state.showVoice) "Hide" else "Show what's in it", { state.showVoice = !state.showVoice }),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(if (state.showVoice) "Hide" else "Show what's in it", color = PolyTheme.accent, style = supportStyle(12, FontWeight.Medium))
            Icon(supportIcon(if (state.showVoice) "chevron-up" else "chevron-down"), null, Modifier.size(12.dp), tint = PolyTheme.accent)
        }
    }
    SupportCard {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Checkbox(
                checked = state.attachVoice,
                onCheckedChange = { on ->
                    state.attachVoice = on
                    if (!on) state.showVoice = false
                },
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Attach voice details", color = SocialTextPrimary, style = supportStyle(14, FontWeight.SemiBold))
                Text(
                    if (state.attachVoice) "Your voice setup and what went wrong, so we don't have to ask." else "Not attached. Support won't see your voice setup.",
                    color = SocialTextSecondary,
                    style = supportStyle(12, line = 17),
                )
                if (!state.attachVoice) Box(Modifier.padding(top = 4.dp)) { toggle() }
            }
            if (state.attachVoice) toggle()
        }
        if (state.showVoice) {
            val half = (lines.size + 1) / 2
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                listOf(lines.take(half), lines.drop(half)).forEach { column ->
                    Column(Modifier.weight(1f)) {
                        column.forEach { (label, value) ->
                            if (label == "Game features" && features.isNotEmpty()) {
                                KeyValueRow(label, padding = 7.dp) {
                                    Text(value, color = SocialTextPrimary, style = supportStyle(13, FontWeight.Medium))
                                    LinkText(if (listFeatures) "Hide" else "List", { listFeatures = !listFeatures })
                                }
                            } else {
                                KeyValueText(label, value, 7.dp)
                            }
                        }
                    }
                }
            }
            if (listFeatures) {
                Text(features.joinToString(", "), Modifier.padding(top = 6.dp), color = SocialTextSecondary, style = supportStyle(12, line = 17))
            }
        }
    }
}

@Composable
private fun LogFile(state: NewTicketState) {
    val log = remember { SupportFiles.latestLog() }
    when {
        log == null -> Text("There's no latest.log in this instance yet.", color = SocialTextSecondary, style = supportStyle(12))
        state.attachLog -> InfoCard(
            supportIcon("file-04"),
            "Latest log",
            listOfNotNull(log.name, log.source?.let { fileSize(it.length()) }, "private details removed").joinToString(" · "),
            detailIcon = supportIcon("shield-tick"),
            detailTint = SocialSuccessText,
        ) {
            IconButton(icon = "close", contentDescription = "Don't attach the log", onClick = { state.setLog(false) }, size = ControlSize.Regular, tint = SocialTextSecondary)
        }
        else -> SupportButton("Attach latest log", { state.setLog(true) }, icon = supportIcon("paperclip"))
    }
}

@Composable
private fun Suggestions(articles: List<SupportArticle>) {
    val shape = PolyTheme.shape(10.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(supportMix(SocialCardBackground, PolyTheme.accent, 0.07f))
            .border(SocialBorderWidth, PolyTheme.accent.copy(alpha = 0.35f), shape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(supportIcon("lightbulb"), null, Modifier.size(14.dp), tint = SocialTextPrimary)
            Text("These might fix it", color = SocialTextPrimary, style = supportStyle(13, FontWeight.SemiBold))
        }
        articles.forEach { ArticleRow(it) }
    }
}

@Composable
private fun OpenTicketPrompt(state: NewTicketState) {
    val open = SupportRepository.openTickets().maxByOrNull { it.updatedAt } ?: return
    val view by SupportRepository.ticketFlow(open.id).collectAsState()
    LaunchedEffect(open.id) { if (view == null) SupportRepository.loadTicket(open.id) }
    val reply = view?.messages?.lastOrNull { it.authorKind == "agent" || it.authorKind == "staff" }
    val detail = buildList {
        add("#${open.number}")
        add(statusLabel(open.status, open.resolution))
        reply?.let { add("${it.authorName ?: "Support"} replied ${dayLabel(it.createdAt).replaceFirstChar(Char::lowercase)}") }
    }.joinToString(" · ")
    NoticeCard(supportIcon("message-chat-circle"), SupportInfo, 0.08f, 0.40f) {
        Text(
            "You already have an open ticket about ${open.subject.ifBlank { "#${open.number}" }}. Continue it?",
            color = SocialTextPrimary,
            style = supportStyle(15, FontWeight.SemiBold, 21),
            legacyFormatting = false,
        )
        Text(detail, Modifier.padding(top = 3.dp), color = SocialTextSecondary, style = supportStyle(13, line = 19), legacyFormatting = false)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SupportButton("Continue", { SupportRepository.continueTicket(open.id, continueText(state)) }, primary = true, small = true)
            SupportButton(
                "Open a new one anyway",
                {
                    state.askOpen = false
                    state.newConfirmed = true
                    submit(state)
                },
                small = true,
            )
        }
    }
}

private fun continueText(state: NewTicketState): String {
    val voice = state.voice?.takeIf { state.attachVoice } ?: return state.text
    val details = VoiceHelp.draftLines(voice).joinToString("\n") { (label, value) -> "$label: $value" }
    return listOf(state.text.trim(), "Voice details:\n$details").filter { it.isNotBlank() }.joinToString("\n\n")
}

private class ModOption(val project: SupportProject, val modId: String, val version: String)

private fun modIcon(modId: String): String = when {
    modId == "oneconfig" -> supportIcon("oneconfig-icon")
    modId.startsWith("polyplus") -> "$MOD_ICONS/polyplus.svg"
    ModOption::class.java.getResource("/$MOD_ICONS/$modId.svg") != null -> "$MOD_ICONS/$modId.svg"
    else -> supportIcon("package-01")
}

@Composable
private fun ModPicker(state: NewTicketState, options: List<ModOption>) {
    val shape = PolyTheme.shape(8.dp)
    val chosen = options.firstOrNull { it.project.id == state.project?.id }
    AnchoredPopupButton(
        contentDescription = "Which mod?",
        trigger = { open, toggle, triggerModifier ->
            Row(
                triggerModifier
                    .width(MOD_PICKER_WIDTH)
                    .height(36.dp)
                    .clip(shape)
                    .background(SupportSunken)
                    .border(SocialBorderWidth, if (open) PolyTheme.accent else SocialBorderColor, shape)
                    .control("Which mod?", toggle, A11yRole.Button, checked = open, shape = shape)
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(chosen?.let { modIcon(it.modId) } ?: supportIcon("help-circle"), null, Modifier.size(16.dp), tint = SocialTextPrimary)
                Text(chosen?.project?.name ?: "Not sure", Modifier.weight(1f), color = SocialTextPrimary, style = supportStyle(14), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
                Icon(supportIcon("chevron-down"), null, Modifier.size(16.dp), tint = SocialTextPrimary)
            }
        },
        placement = Placement.BelowStart,
        gap = 6.dp,
    ) { close ->
        Column(
            Modifier.width(MOD_PICKER_WIDTH).clip(shape).background(SocialPopupBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(6.dp),
        ) {
            ModRow(supportIcon("help-circle"), "Not sure", null, chosen == null) {
                state.chooseProject(null)
                close()
            }
            Text("Polyfrost mods in this instance", Modifier.padding(start = 10.dp, top = 10.dp, bottom = 4.dp), color = SupportFaint, style = supportStyle(12), maxLines = 1, softWrap = false)
            options.forEach { option ->
                ModRow(modIcon(option.modId), option.project.name, option.version, chosen?.project?.id == option.project.id) {
                    state.chooseProject(option.project)
                    close()
                }
            }
        }
    }
}

@Composable
private fun ModRow(icon: String, name: String, version: String?, selected: Boolean, onClick: () -> Unit) {
    val text = if (selected) PolyTheme.current.accentTextColor else SocialTextPrimary
    Row(
        Modifier
            .fillMaxWidth()
            .height(36.dp)
            .clip(PolyTheme.shape(6.dp))
            .background(if (selected) PolyTheme.accent else Color.Transparent)
            .control(name, onClick, A11yRole.Option, selected = selected, shape = PolyTheme.shape(6.dp))
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(icon, null, Modifier.size(16.dp), tint = text)
        Text(name, Modifier.weight(1f), color = text, style = supportStyle(14), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
        if (version != null) Text(version, color = text, style = supportStyle(13, FontWeight.Medium), maxLines = 1, softWrap = false, legacyFormatting = false)
        if (selected) Icon(supportIcon("check"), null, Modifier.size(16.dp), tint = text)
    }
}

@Composable
private fun AreaInput(value: String, onChange: (String) -> Unit, placeholder: String) {
    var focused by remember { mutableStateOf(false) }
    val shape = PolyTheme.shape(8.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clip(shape)
            .background(SupportSunken)
            .border(SocialBorderWidth, if (focused) PolyTheme.accent else SocialBorderColor, shape)
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        if (value.isEmpty()) Text(placeholder, color = SupportFaint, style = supportStyle(14, line = 20))
        BasicTextField(
            value = value,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp).onFocusChanged { focused = it.isFocused },
            textStyle = supportStyle(14, line = 20).copy(color = SocialTextPrimary),
            cursorBrush = SolidColor(SocialTextPrimary),
        )
    }
}

private fun filesLimitText(perMessage: Int, withLog: Boolean): String =
    if (withLog) "You can send $perMessage files with a ticket, and the log counts as one." else "You can send $perMessage files with a ticket."

private fun sendWithIncident(state: NewTicketState, mine: Boolean) {
    state.incidentChoice = mine
    submit(state)
}

private fun submit(state: NewTicketState) {
    val category = state.category ?: return
    if (state.text.isBlank() || state.busy) return
    if (!state.newConfirmed && SupportRepository.openTickets().isNotEmpty()) {
        state.askOpen = true
        return
    }
    val files = buildList {
        if (state.attachLog) SupportFiles.latestLog()?.let(::add)
        state.screenshots.filter { it.isFile }.forEach { add(SupportFiles.screenshot(it)) }
    }
    val perMessage = SupportRepository.limits.value.attachmentsPerMessage
    if (files.size > perMessage) {
        state.error = filesLimitText(perMessage, files.any { it.kind == SupportFiles.Kind.LOG }) + " Remove a screenshot to send."
        return
    }
    val incident = state.incident
    val choice = state.incidentChoice
    state.busy = true
    state.error = null
    val form = SupportRepository.NewTicket(
        category = category,
        content = state.text.trim(),
        files = files,
        projectId = state.project?.id,
        incident = if (incident != null && choice != null) SupportIncidentChoice(incident.id, choice) else null,
        idempotencyKey = "",
        voice = state.voice,
        attachVoice = state.attachVoice,
    )
    SupportRepository.createTicket(state.keyed(form)) { result ->
        state.busy = false
        if (result !is SupportRepository.CreateResult.Failed) state.reused?.let { SupportRepository.deleteOpening(it.key) }
        when (result) {
            is SupportRepository.CreateResult.Created -> SupportNavigation.go(SupportRoute.Ticket(result.ticket.id))
            SupportRepository.CreateResult.Queued -> SupportNavigation.go(SupportRoute.Home)
            is SupportRepository.CreateResult.Failed -> state.error = result.text
        }
    }
}
