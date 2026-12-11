@file:OptIn(ExperimentalDesignUiApi::class, ExperimentalOneConfigUiApi::class)

package org.polyfrost.polyplus.client.gui.support

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.A11yRole
import org.polyfrost.design.ui.components.Divider
import org.polyfrost.design.ui.components.DropdownMenu
import org.polyfrost.design.ui.components.AnchoredPopupButton
import org.polyfrost.design.ui.components.EmptyState
import org.polyfrost.design.ui.components.Icon
import org.polyfrost.design.ui.components.IconButton
import org.polyfrost.design.ui.components.LinkText
import org.polyfrost.design.ui.components.LoadState
import org.polyfrost.design.ui.components.MenuItem
import org.polyfrost.design.ui.components.MenuItemSize
import org.polyfrost.design.ui.components.Placement
import org.polyfrost.design.ui.components.ScrollContainer
import org.polyfrost.design.ui.components.Text
import org.polyfrost.design.ui.components.ToastDefaults
import org.polyfrost.design.ui.components.TooltipPlacement
import org.polyfrost.design.ui.components.control
import org.polyfrost.oneconfig.api.notifications.v1.NotificationsManager
import org.polyfrost.design.ui.theme.PolyTheme
import org.polyfrost.oneconfig.api.ui.v1.ExperimentalOneConfigUiApi
import org.polyfrost.oneconfig.api.ui.v1.components.NotificationsCenterPanel
import org.polyfrost.oneconfig.api.ui.v1.components.PlayerHead
import org.polyfrost.oneconfig.internal.ui.shell.LocalShell
import org.polyfrost.oneconfig.internal.ui.shell.ShellNavigation
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.SOCIAL_ASSETS
import org.polyfrost.polyplus.client.gui.SocialBorderColor
import org.polyfrost.polyplus.client.gui.SocialBorderWidth
import org.polyfrost.polyplus.client.gui.SocialCardBackground
import org.polyfrost.polyplus.client.gui.SocialDangerColor
import org.polyfrost.polyplus.client.gui.SocialDangerText
import org.polyfrost.polyplus.client.gui.SocialPanelShape
import org.polyfrost.polyplus.client.gui.lobbysocial.LobbySocialLayout
import org.polyfrost.polyplus.client.gui.lobbysocial.shellPalette
import org.polyfrost.polyplus.client.gui.selfStatusLabel
import org.polyfrost.polyplus.client.network.http.responses.PlayerStatus
import org.polyfrost.polyplus.client.social.PlayerStatusRepository
import org.polyfrost.polyplus.client.gui.SocialTextPrimary
import org.polyfrost.polyplus.client.gui.SocialTextSecondary
import org.polyfrost.polyplus.client.gui.SocialWarnColor
import org.polyfrost.polyplus.client.gui.SocialWarnText
import org.polyfrost.polyplus.client.gui.SocialToastHost
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyIcons
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyLayout
import org.polyfrost.polyplus.client.gui.lobbyshell.PageScrim
import org.polyfrost.polyplus.client.gui.lobbyshell.panel
import org.polyfrost.polyplus.client.gui.lobbysocial.BlockedMessage
import org.polyfrost.polyplus.client.gui.lobbysocial.SocialAvailability
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberAvailability
import org.polyfrost.polyplus.client.gui.lobbysocial.rememberSocialPageState
import org.polyfrost.polyplus.client.gui.lobbysocial.statusColor as presenceColor
import org.polyfrost.polyplus.client.network.http.responses.SupportArticle
import org.polyfrost.polyplus.client.network.http.responses.SupportKnownIncident
import org.polyfrost.polyplus.client.network.http.responses.SupportLimits
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketSummary
import org.polyfrost.polyplus.client.network.websocket.PolyConnection
import org.polyfrost.polyplus.client.social.SupportClientInfo
import org.polyfrost.polyplus.client.social.SupportNavigation
import org.polyfrost.polyplus.client.social.SupportRepository
import org.polyfrost.polyplus.client.social.SupportRoute
import org.polyfrost.polyplus.client.utils.ClientPlatform

internal const val HELP_ICON = SOCIAL_ASSETS + "life-buoy-01.svg"
private const val SEARCH_DELAY_MS = 300L
private const val LIMIT_TICK_MS = 15_000L
private const val DOCS_URL = "https://kb.polyfrost.org"
private val SIDEBAR_WIDTH = 264.dp
private val STATUS_MENU_WIDTH = 170.dp
private val NAV_GUTTER = 8.dp
private val LightMainFill = Color(0xF0F6F8FC)

private fun supportLobbyCenter(): Modifier = Modifier
    .padding(
        start = LobbySocialLayout.MainStart,
        end = LobbyLayout.BarEnd,
        top = LobbySocialLayout.PanelTop,
        bottom = LobbySocialLayout.PanelBottom,
    )
    .fillMaxSize()

@Composable
private fun supportLobbyMain(): Modifier = supportLobbyCenter().panel(LobbySocialLayout.PanelRadius).background(shellPalette().main)
private val SELF_STATUSES = listOf(PlayerStatus.Online, PlayerStatus.Away, PlayerStatus.Busy, PlayerStatus.Offline)
private val ASIDE_WIDTH = 300.dp
private const val ONECONFIG_VIEW_KEY = "polyplus:support"
private const val VIEW_HOME = "home"
private const val VIEW_ARTICLES = "articles"
private const val VIEW_NEW_TICKET = "new:"
private const val VIEW_TICKET = "ticket:"

@Composable
internal fun SupportCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(SocialPanelShape)
            .background(SocialCardBackground)
            .border(SocialBorderWidth, SocialBorderColor, SocialPanelShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        content = content,
    )
}

@Composable
internal fun SupportSectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(),
        modifier.padding(start = 2.dp, bottom = 8.dp),
        color = SocialTextPrimary.copy(alpha = 0.8f),
        style = supportStyle(11, FontWeight.SemiBold, spacing = 1.6f),
        maxLines = 1,
        softWrap = false,
    )
}

@Composable
internal fun IconTile(icon: String, size: Dp = 32.dp, iconSize: Dp = 16.dp, selected: Boolean = false, tint: Color = SocialTextPrimary, fill: Color? = null, radius: Dp = size * 0.22f) {
    val shape = PolyTheme.shape(radius)
    val plain = fill == null && !selected
    Box(
        Modifier
            .size(size)
            .clip(shape)
            .background(fill ?: if (selected) PolyTheme.accent else SocialCardBackground)
            .then(if (plain) Modifier.border(SocialBorderWidth, SocialBorderColor, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, null, Modifier.size(iconSize), tint = if (selected) PolyTheme.current.accentTextColor else tint)
    }
}

@Composable
internal fun SupportButton(
    text: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: String? = null,
    primary: Boolean = false,
    small: Boolean = false,
    selected: Boolean = false,
    enabled: Boolean = true,
    label: String? = text,
) {
    val shape = PolyTheme.shape(8.dp)
    val content = if (primary) PolyTheme.current.accentTextColor else SocialTextPrimary
    Row(
        modifier
            .height(if (small) 28.dp else 34.dp)
            .alpha(if (enabled) 1f else 0.55f)
            .clip(shape)
            .background(
                when {
                    primary -> PolyTheme.accent
                    selected -> supportMix(SocialCardBackground, PolyTheme.accent, 0.2f)
                    else -> SocialCardBackground
                },
            )
            .then(if (primary) Modifier else Modifier.border(SocialBorderWidth, if (selected) PolyTheme.accent else SocialBorderColor, shape))
            .control(label, onClick, enabled = enabled, selected = selected.takeIf { it }, shape = shape)
            .padding(horizontal = if (small) 10.dp else if (primary) 14.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon?.let { Icon(it, null, Modifier.size(if (small) 14.dp else 16.dp), tint = content) }
        text?.let { Text(it, color = content, style = supportStyle(if (small) 13 else 14, FontWeight.Medium), maxLines = 1, softWrap = false) }
    }
}

@Composable
internal fun InfoCard(
    icon: String,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    detailIcon: String? = null,
    detailTint: Color = SocialTextSecondary,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(SocialCardBackground)
            .border(SocialBorderWidth, SocialBorderColor, shape)
            .then(if (onClick != null) Modifier.control(title, onClick, A11yRole.Link, shape = shape) else Modifier)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        IconTile(icon, 34.dp, fill = SupportSunken, tint = SocialTextSecondary, radius = 8.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.Center) {
            Text(
                title,
                Modifier.height(18.dp).wrapContentHeight(Alignment.CenterVertically, unbounded = true),
                color = SocialTextPrimary,
                style = supportStyle(14, FontWeight.Medium, 18),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                legacyFormatting = false,
            )
            Row(Modifier.height(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                detailIcon?.let { Icon(it, null, Modifier.size(12.dp), tint = detailTint) }
                Text(detail, Modifier.wrapContentHeight(Alignment.CenterVertically, unbounded = true), color = SupportFaint, style = supportStyle(12, line = 16), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
            }
        }
        trailing?.invoke(this)
    }
}

@Composable
internal fun SupportNote(text: String, icon: String = "info", modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(icon, null, Modifier.padding(top = 2.dp).size(14.dp), tint = SocialTextSecondary)
        Text(text, Modifier.weight(1f), color = SocialTextSecondary, style = supportStyle(12, line = 17), legacyFormatting = false)
    }
}

@Composable
internal fun KeyValueRow(label: String, modifier: Modifier = Modifier, padding: Dp = 9.dp, value: @Composable RowScope.() -> Unit) {
    Column(modifier.fillMaxWidth()) {
        Divider()
        Row(Modifier.fillMaxWidth().padding(vertical = padding), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(label, color = SocialTextSecondary, style = supportStyle(13), maxLines = 1, softWrap = false)
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), content = value)
        }
    }
}

@Composable
internal fun KeyValueText(label: String, value: String, padding: Dp = 9.dp) {
    KeyValueRow(label, padding = padding) {
        Text(value, color = SocialTextPrimary, style = supportStyle(13, FontWeight.Medium), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, textAlign = TextAlign.End, legacyFormatting = false)
    }
}

@Composable
internal fun AsideTitle(text: String, modifier: Modifier = Modifier) {
    Text(text, modifier, color = SocialTextPrimary, style = supportStyle(18, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
}

@Composable
internal fun UnreadBadge(count: Long, modifier: Modifier = Modifier) {
    if (count <= 0) return
    Box(
        modifier.height(18.dp).widthIn(min = 18.dp).clip(CircleShape).background(SocialDangerColor).padding(horizontal = 5.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (count > 99) "99+" else count.toString(), color = Color.White, style = supportStyle(11, FontWeight.SemiBold), maxLines = 1, softWrap = false)
    }
}

internal fun unreadSummary(unread: Long): String = when (unread) {
    0L -> "Help articles and your tickets"
    1L -> "1 new reply"
    else -> "$unread new replies"
}

@Composable
internal fun GetHelpRow(onClick: () -> Unit, modifier: Modifier = Modifier, selected: Boolean = false) {
    val unread by SupportRepository.unread.collectAsState()
    SupportListRow(
        HELP_ICON,
        "Get help",
        AnnotatedString(unreadSummary(unread)),
        selected || unread > 0,
        onClick,
        modifier,
        unread = unread > 0,
        trailing = if (unread > 0) ({ UnreadBadge(unread) }) else null,
    )
}

@Composable
internal fun SupportVisibility() {
    DisposableEffect(Unit) {
        SupportNavigation.hostShown()
        SupportClientInfo.warmUp()
        val route = SupportNavigation.route.value
        if (route is SupportRoute.Ticket) SupportRepository.loadTicket(route.id)
        onDispose { SupportNavigation.hostHidden() }
    }
    LaunchedEffect(Unit) {
        SupportRepository.refreshTickets()
        SupportRepository.refreshLimits()
        SupportRepository.refreshSettings()
        SupportRepository.refreshLinkNotice()
        SupportRepository.refreshRequests()
    }
}

@Composable
internal fun SupportLobbyPage(onBack: () -> Unit) {
    val availability = rememberAvailability()
    val shown = rememberSupportShown(availability)
    val launch by SupportRepository.launchTicket.collectAsState()
    Box(Modifier.fillMaxSize()) {
        PageScrim()
        if (shown) {
            SupportVisibility()
            SupportNavPane(
                Modifier
                    .padding(start = LobbySocialLayout.SideStart, top = LobbySocialLayout.PanelTop, bottom = LobbySocialLayout.PanelBottom)
                    .width(LobbySocialLayout.SideWidth)
                    .fillMaxHeight()
                    .panel(LobbySocialLayout.PanelRadius)
                    .background(shellPalette().side),
                onBack,
            )
            SupportMainPane(supportLobbyMain(), onClose = onBack)
            SupportSidePane(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = LobbyLayout.Margin, top = LobbySocialLayout.PanelTop, bottom = LobbySocialLayout.PanelBottom)
                    .width(LobbyLayout.UnitWidth)
                    .fillMaxHeight()
                    .panel(LobbySocialLayout.PanelRadius)
                    .background(shellPalette().aside),
            )
        } else if (launch == SupportRepository.LaunchTicket.Opening && availability != SocialAvailability.Declined) {
            Box(supportLobbyMain(), contentAlignment = Alignment.Center) {
                LaunchCard(supportIcon("loading-02"), SocialTextPrimary, "Opening your ticket", "Signing in to PolyPlus. The ticket opens as soon as you're in.")
            }
        } else {
            val state = rememberSocialPageState()
            BlockedMessage(availability, state.source, onBack, supportLobbyCenter())
        }
        SocialToastHost(Modifier.padding(top = LobbyLayout.Top - ToastDefaults.margin, end = LobbyLayout.Margin - ToastDefaults.margin), alignment = Alignment.TopEnd)
    }
}

@Composable
private fun rememberSupportShown(availability: SocialAvailability): Boolean {
    var seen by remember { mutableStateOf(availability == SocialAvailability.Ready) }
    LaunchedEffect(availability) { if (availability == SocialAvailability.Ready) seen = true }
    return availability == SocialAvailability.Ready || (seen && availability != SocialAvailability.Declined)
}

@Composable
internal fun rememberOnline(): Boolean {
    val online by produceState(PolyConnection.isConnected) {
        while (true) {
            value = PolyConnection.isConnected
            delay(500)
        }
    }
    return online
}

@Composable
internal fun SupportEmptyPage(icon: String, title: String, text: String, modifier: Modifier = Modifier, tint: Color = SocialTextPrimary, actions: @Composable RowScope.() -> Unit = {}) {
    Column(modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        IconTile(icon, 48.dp, 24.dp, tint = tint, radius = 14.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, Modifier.widthIn(max = 380.dp), color = SocialTextPrimary, style = supportStyle(20, FontWeight.Bold, 24), textAlign = TextAlign.Center)
        Spacer(Modifier.height(10.dp))
        Text(text, Modifier.widthIn(max = 380.dp), color = SocialTextSecondary, style = supportStyle(14, line = 21), textAlign = TextAlign.Center)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
    }
}

@Composable
private fun SupportUnreachable(modifier: Modifier) {
    SupportEmptyPage(
        supportIcon("cloud"),
        "Support can't be reached right now",
        "Our servers aren't answering. Your tickets are safe. Try again in a few minutes, or message us on Discord.",
        modifier,
        tint = SupportAway,
    ) {
        SupportButton("Try again", { SupportRepository.refreshTickets() }, icon = supportIcon("refresh-cw-01"))
        SupportButton("Discord", { ClientPlatform.openUri(SupportRepository.discordUrl()) }, icon = supportIcon("discord"), primary = true)
    }
}

@Composable
internal fun SupportWindowPanes(singlePane: Boolean, onBack: (() -> Unit)?, modifier: Modifier) {
    SupportVisibility()
    val route by SupportNavigation.route.collectAsState()
    val palette = shellPalette()
    val sideFill = palette.side
    val mainFill = palette.main
    val asideFill = palette.aside
    if (singlePane) {
        if (route == SupportRoute.Home) {
            SupportNavPane(modifier.background(sideFill), onBack)
        } else {
            SupportMainPane(modifier.background(mainFill), onBack = { SupportNavigation.go(SupportRoute.Home) }, onClose = onBack)
        }
        return
    }
    Row(modifier) {
        SupportNavPane(Modifier.width(SIDEBAR_WIDTH).fillMaxHeight().background(sideFill), onBack)
        SupportMainPane(Modifier.weight(1f).fillMaxHeight().background(mainFill), onClose = onBack)
        SupportSidePane(Modifier.width(ASIDE_WIDTH).fillMaxHeight().background(asideFill).drawBehind { drawRect(palette.line, size = Size(1.dp.toPx(), size.height)) })
    }
}

@Composable
internal fun SupportOneConfigPage() {
    val availability = rememberAvailability()
    if (rememberSupportShown(availability)) {
        SupportOneConfigBody()
        return
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        when (availability) {
            SocialAvailability.Connecting -> EmptyState("Connecting", state = LoadState.Loading)
            else -> EmptyState("Support isn't available", text = "Support needs online services and a signed-in Minecraft account.")
        }
    }
}

private fun SupportRoute.viewKey(): String = when (this) {
    SupportRoute.Home -> VIEW_HOME
    is SupportRoute.NewTicket -> VIEW_NEW_TICKET + category.orEmpty()
    is SupportRoute.Ticket -> VIEW_TICKET + id
}

private fun routeOfView(view: String?): SupportRoute? = when {
    view.isNullOrEmpty() -> null
    view == VIEW_HOME || view == VIEW_ARTICLES -> SupportRoute.Home
    view.startsWith(VIEW_NEW_TICKET) -> SupportRoute.NewTicket(view.removePrefix(VIEW_NEW_TICKET).ifEmpty { null })
    view.startsWith(VIEW_TICKET) -> SupportRoute.Ticket(view.removePrefix(VIEW_TICKET))
    else -> null
}

@Composable
private fun SupportOneConfigHistory(navigation: ShellNavigation) {
    DisposableEffect(navigation) {
        val restored = routeOfView(navigation.selectedCategory(ONECONFIG_VIEW_KEY))
        val current = SupportNavigation.route.value
        when {
            restored != null -> if (restored != current) SupportNavigation.go(restored)
            current == SupportRoute.Home -> navigation.rememberCategory(ONECONFIG_VIEW_KEY, VIEW_HOME)
            else -> {
                navigation.rememberCategory(ONECONFIG_VIEW_KEY, VIEW_HOME)
                navigation.selectCategory(ONECONFIG_VIEW_KEY, current.viewKey())
            }
        }
        onDispose { navigation.rememberCategory(ONECONFIG_VIEW_KEY, "") }
    }
    LaunchedEffect(navigation) {
        launch {
            snapshotFlow { routeOfView(navigation.selectedCategory(ONECONFIG_VIEW_KEY)) }.collect { target ->
                if (target != null && target != SupportNavigation.route.value) SupportNavigation.go(target)
            }
        }
        SupportNavigation.route.collect { current ->
            if (routeOfView(navigation.selectedCategory(ONECONFIG_VIEW_KEY)) != current) {
                navigation.selectCategory(ONECONFIG_VIEW_KEY, current.viewKey())
            }
        }
    }
}

@Composable
private fun SupportOneConfigBody() {
    SupportVisibility()
    val navigation = LocalShell.current.navigation
    SupportOneConfigHistory(navigation)
    val route by SupportNavigation.route.collectAsState()
    val view = navigation.selectedCategory(ONECONFIG_VIEW_KEY)
    val modifier = Modifier.fillMaxSize().background(if (SupportLight) LightMainFill else Color.Transparent)
    if (route == SupportRoute.Home && view != VIEW_ARTICLES) {
        SupportLanding({ navigation.selectCategory(ONECONFIG_VIEW_KEY, VIEW_ARTICLES) }, modifier)
    } else {
        SupportMainPane(modifier, inlineSent = true)
    }
}

@Composable
private fun SupportLanding(onArticles: () -> Unit, modifier: Modifier) {
    val tickets by SupportRepository.tickets.collectAsState()
    val loaded by SupportRepository.loaded.collectAsState()
    val error by SupportRepository.loadError.collectAsState()
    val hasMore by SupportRepository.hasMore.collectAsState()
    val openings by SupportRepository.openings.collectAsState()
    val block = newTicketBlock()
    val open = tickets.filter { it.status != "closed" }
    val closed = tickets.filter { it.status == "closed" }
    ScrollContainer(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 34.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            LinkNoticeBanner(Modifier.fillMaxWidth())
            Column {
                SupportSectionLabel("Get help")
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    InfoCard(supportIcon("book-open-01"), "Help articles", "Fixes for common problems", Modifier.weight(1f), onClick = onArticles) {
                        Icon(supportIcon("chevron-right"), null, Modifier.size(16.dp), tint = SupportFaint)
                    }
                    InfoCard(
                        "plus",
                        "New ticket",
                        block?.strip ?: "Usually answered in minutes",
                        Modifier.weight(1f).alpha(if (block != null) 0.5f else 1f),
                        onClick = { SupportNavigation.go(SupportRoute.NewTicket()) },
                    ) {
                        Icon(supportIcon("chevron-right"), null, Modifier.size(16.dp), tint = SupportFaint)
                    }
                }
            }
            Column {
                LandingLabel("Your tickets", open.size)
                when {
                    !loaded -> EmptyState("Loading", Modifier.fillMaxWidth(), state = LoadState.Loading)
                    error != null && tickets.isEmpty() -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (openings.isNotEmpty()) LandingTicketList(emptyList(), openings)
                        Column(Modifier.padding(horizontal = 2.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(error.orEmpty(), color = SupportFaint, style = supportStyle(13, line = 19))
                            LinkText("Try again", { SupportRepository.refreshTickets() })
                        }
                    }
                    open.isEmpty() && openings.isEmpty() -> Text("No tickets yet. Tickets you open show up here.", Modifier.padding(horizontal = 2.dp), color = SupportFaint, style = supportStyle(13, line = 19))
                    else -> LandingTicketList(open, openings)
                }
            }
            if (closed.isNotEmpty()) {
                Column {
                    LandingLabel("Closed")
                    LandingTicketList(closed)
                }
            }
            if (hasMore) LinkText("Show older tickets", { SupportRepository.loadMoreTickets() }, Modifier.padding(horizontal = 2.dp))
        }
    }
}

@Composable
private fun LandingLabel(text: String, count: Int? = null) {
    Row(Modifier.fillMaxWidth()) {
        SupportSectionLabel(text, Modifier.weight(1f))
        count?.let {
            Text(it.toString(), Modifier.padding(end = 2.dp, bottom = 8.dp), color = SocialTextPrimary.copy(alpha = 0.45f), style = supportStyle(11, FontWeight.SemiBold, spacing = 1.6f), maxLines = 1, softWrap = false)
        }
    }
}

@Composable
private fun LandingTicketList(tickets: List<SupportTicketSummary>, openings: List<SupportRepository.QueuedOpening> = emptyList()) {
    val shape = PolyTheme.shape(10.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        openings.forEach { QueuedOpeningRow(it) }
        tickets.forEach { TicketRow(it, false) }
    }
}

@Composable
internal fun SupportNavPane(modifier: Modifier, onBack: (() -> Unit)?) {
    val route by SupportNavigation.route.collectAsState()
    val tickets by SupportRepository.tickets.collectAsState()
    val loaded by SupportRepository.loaded.collectAsState()
    val error by SupportRepository.loadError.collectAsState()
    val hasMore by SupportRepository.hasMore.collectAsState()
    val openings by SupportRepository.openings.collectAsState()
    val block = newTicketBlock()
    Column(modifier) {
        Row(Modifier.fillMaxWidth().height(52.dp).padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (onBack != null) {
                IconButton(icon = supportIcon("chevron-left"), contentDescription = "Back", onClick = onBack, modifier = Modifier.size(30.dp), tint = SocialTextSecondary, tooltipPlacement = TooltipPlacement.BelowStart)
            }
            Text("Support", Modifier.weight(1f), color = SocialTextPrimary, style = supportStyle(16, FontWeight.SemiBold), maxLines = 1, softWrap = false)
        }
        Divider()
        LinkNoticeBanner(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp))
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SupportListRow(supportIcon("book-open-01"), "Help articles", AnnotatedString("Fixes for common problems"), route == SupportRoute.Home, { SupportNavigation.go(SupportRoute.Home) })
            SupportListRow(
                "plus",
                "New ticket",
                AnnotatedString(block?.strip ?: "Usually answered in minutes"),
                route is SupportRoute.NewTicket,
                { SupportNavigation.go(SupportRoute.NewTicket()) },
                Modifier.alpha(if (block != null) 0.5f else 1f),
            )
        }
        ScrollContainer(modifier = Modifier.fillMaxWidth().weight(1f), gutter = NAV_GUTTER) {
            Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                val open = tickets.filter { it.status != "closed" }
                val closed = tickets.filter { it.status == "closed" }
                ListLabel("Your tickets", open.size)
                Column(Modifier.padding(start = NAV_GUTTER), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    when {
                        !loaded -> EmptyState("Loading", Modifier.fillMaxWidth(), state = LoadState.Loading)
                        error != null && tickets.isEmpty() -> Column(Modifier.padding(horizontal = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(error.orEmpty(), color = SupportFaint, style = supportStyle(13, line = 19))
                            LinkText("Try again", { SupportRepository.refreshTickets() })
                        }
                        open.isEmpty() && openings.isEmpty() -> Text("No tickets yet. Tickets you open show up here.", Modifier.padding(horizontal = 10.dp, vertical = 4.dp), color = SupportFaint, style = supportStyle(13, line = 19))
                    }
                    openings.forEach { QueuedOpeningRow(it) }
                    open.forEach { TicketRow(it, (route as? SupportRoute.Ticket)?.id == it.id) }
                }
                if (closed.isNotEmpty()) {
                    ListLabel("Closed")
                    Column(Modifier.padding(start = NAV_GUTTER), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        closed.forEach { TicketRow(it, (route as? SupportRoute.Ticket)?.id == it.id) }
                    }
                }
                if (hasMore) LinkText("Show older tickets", { SupportRepository.loadMoreTickets() }, Modifier.padding(horizontal = 18.dp, vertical = 8.dp))
            }
        }
        AccountBar()
    }
}

@Composable
private fun AccountBar() {
    val status by PlayerStatusRepository.status.collectAsState()
    Row(
        Modifier.fillMaxWidth().height(58.dp).background(SupportDeep).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(Modifier.weight(1f).padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box {
                PlayerHead(playerId = ClientPlatform.localPlayerUuid(), size = 32.dp, shape = PolyTheme.shape(7.dp))
                val dot = if (status == PlayerStatus.Offline) SupportFaint else presenceColor(status)
                Box(Modifier.align(Alignment.BottomEnd).size(12.dp).clip(CircleShape).background(SupportDeep).padding(2.dp).clip(CircleShape).background(dot))
            }
            Column(Modifier.weight(1f)) {
                Text(ClientPlatform.localPlayerName(), color = SocialTextPrimary, style = supportStyle(14, FontWeight.SemiBold, 17), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
                Text(
                    buildAnnotatedString {
                        append("${selfStatusLabel(status)} ")
                        withStyle(SpanStyle(color = SupportFaint)) { append("· ${PolyPlusConstants.LOADER.replaceFirstChar { it.uppercase() }} ${PolyPlusConstants.MINECRAFT_VERSION}") }
                    },
                    color = SocialTextSecondary,
                    style = supportStyle(12, line = 15),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    softWrap = false,
                )
            }
        }
        StatusMenuButton(status)
        NotificationsBell()
    }
}

@Composable
private fun StatusMenuButton(status: PlayerStatus) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(
            icon = SOCIAL_ASSETS + "chevron-up.svg",
            contentDescription = "Status, ${selfStatusLabel(status)}",
            onClick = { open = !open },
            modifier = Modifier.size(28.dp),
            tint = SocialTextSecondary,
            tooltipPlacement = TooltipPlacement.BelowStart,
        )
        DropdownMenu(expanded = open, onDismiss = { open = false }, modifier = Modifier.width(STATUS_MENU_WIDTH)) {
            SELF_STATUSES.forEach { option ->
                MenuItem(
                    selfStatusLabel(option),
                    {
                        open = false
                        PlayerStatusRepository.set(option)
                    },
                    size = MenuItemSize.Compact,
                    selected = option == status,
                )
            }
        }
    }
}

@Composable
private fun NotificationsBell() {
    val unread = NotificationsManager.unreadCount > 0
    Box {
        AnchoredPopupButton(SOCIAL_ASSETS + "bell-01.svg", "Notifications", placement = Placement.AboveEnd) { NotificationsCenterPanel() }
        if (unread) Box(Modifier.align(Alignment.TopEnd).padding(top = 6.dp, end = 6.dp).size(7.dp).clip(CircleShape).background(PolyTheme.accent))
    }
}

@Composable
private fun ListLabel(text: String, count: Int? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 10.dp, top = 18.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val color = SocialTextPrimary.copy(alpha = 0.8f)
        Text(text.uppercase(), Modifier.weight(1f), color = color, style = supportStyle(11, FontWeight.SemiBold, spacing = 1.6f), maxLines = 1, softWrap = false)
        count?.let { Text(it.toString(), color = color.copy(alpha = 0.56f), style = supportStyle(11, FontWeight.SemiBold, spacing = 1.6f)) }
    }
}

@Composable
private fun SupportListRow(
    icon: String,
    title: String,
    subtitle: AnnotatedString,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    unread: Boolean = false,
    trailing: (@Composable () -> Unit)? = null,
) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(shape)
            .then(if (selected) Modifier.background(SupportSelected) else Modifier)
            .control(title, onClick, A11yRole.Option, selected = selected, shape = shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconTile(icon, selected = selected)
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = if (selected || unread) SocialTextPrimary else SocialTextSecondary,
                style = supportStyle(15, if (unread) FontWeight.SemiBold else FontWeight.Medium, 19),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false,
                legacyFormatting = false,
            )
            Text(subtitle, color = SupportFaint, style = supportStyle(12, line = 15), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false)
        }
        trailing?.invoke()
    }
}

@Composable
private fun TicketRow(ticket: SupportTicketSummary, selected: Boolean) {
    val closed = ticket.status == "closed"
    val tone = statusColor(ticket.status, ticket.resolution)
    val subtitle = if (closed) {
        AnnotatedString("Closed ${dateText(ticket.closedAt ?: ticket.updatedAt)} · #${ticket.number}" + if (ticket.source == "discord") " · From Discord" else "")
    } else if (ticket.status == "open") {
        AnnotatedString("${statusLabel(ticket.status, ticket.resolution)} · #${ticket.number}")
    } else {
        buildAnnotatedString {
            withStyle(SpanStyle(color = tone)) { append(statusLabel(ticket.status, ticket.resolution)) }
            resolutionNote(ticket.status, ticket.resolution, ticket.resolutionLabel)?.let { append(" · $it") }
            append(" · #${ticket.number}")
        }
    }
    val unread = ticket.unread > 0 && !selected
    SupportListRow(
        categoryIcon(ticket.category),
        ticket.subject.ifBlank { "Ticket #${ticket.number}" },
        subtitle,
        selected,
        { SupportNavigation.go(SupportRoute.Ticket(ticket.id)) },
        Modifier.alpha(if (closed && !selected) 0.6f else 1f),
        unread = unread,
        trailing = if (unread) ({ UnreadBadge(ticket.unread) }) else null,
    )
}

@Composable
private fun QueuedOpeningRow(opening: SupportRepository.QueuedOpening) {
    val failed = opening.failed
    var editing by remember(opening.key) { mutableStateOf(false) }
    var editError by remember(opening.key) { mutableStateOf<String?>(null) }
    var saving by remember(opening.key) { mutableStateOf(false) }
    Column {
        SupportListRow(
            categoryIcon(opening.category),
            opening.title,
            if (failed == null) {
                AnnotatedString("Sending in a moment")
            } else {
                buildAnnotatedString {
                    withStyle(SpanStyle(color = SocialDangerText)) { append("Couldn't send") }
                    append(" · $failed")
                }
            },
            editing,
            { if (failed != null) SupportRepository.reuseOpening(opening.key) },
            trailing = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (failed == null && !editing) {
                        IconButton(
                            icon = supportIcon("edit-02"),
                            contentDescription = "Edit",
                            onClick = { editing = true },
                            modifier = Modifier.size(28.dp),
                            tint = SocialTextSecondary,
                            tooltipPlacement = TooltipPlacement.BelowStart,
                        )
                    }
                    IconButton(
                        icon = supportIcon("trash-01"),
                        contentDescription = if (failed == null) "Delete" else "Dismiss",
                        onClick = { SupportRepository.deleteOpening(opening.key) },
                        modifier = Modifier.size(28.dp),
                        tint = SocialTextSecondary,
                        tooltipPlacement = TooltipPlacement.BelowStart,
                    )
                }
            },
        )
        if (editing && failed == null) {
            Box(Modifier.padding(horizontal = 8.dp).padding(bottom = 6.dp)) {
                EditBox(
                    opening.content,
                    onCancel = {
                        editing = false
                        editError = null
                    },
                    error = editError,
                    saving = saving,
                ) {
                    editError = null
                    saving = true
                    SupportRepository.editOpening(opening.key, it) { error ->
                        saving = false
                        editError = error
                        if (error == null) editing = false
                    }
                }
            }
        }
    }
}

@Composable
internal fun SupportMainPane(modifier: Modifier, onBack: (() -> Unit)? = null, onClose: (() -> Unit)? = null, inlineSent: Boolean = false) {
    val route by SupportNavigation.route.collectAsState()
    val notice by SupportNavigation.notice.collectAsState()
    val pending by SupportRepository.linkPending.collectAsState()
    val loadError by SupportRepository.loadError.collectAsState()
    val launch by SupportRepository.launchTicket.collectAsState()
    Box(modifier) {
    Column(Modifier.fillMaxSize()) {
        if (onBack != null) {
            Row(Modifier.fillMaxWidth().padding(start = 12.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(icon = supportIcon("chevron-left"), contentDescription = "Back", onClick = onBack, modifier = Modifier.size(30.dp), tint = SocialTextSecondary, tooltipPlacement = TooltipPlacement.BelowStart)
            }
        }
        notice?.let { text ->
            SupportCard(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)) {
                Text(text, color = SocialTextPrimary, style = supportStyle(14))
                LinkText("Dismiss", { SupportNavigation.showNotice(null) })
            }
        }
        Box(Modifier.fillMaxWidth().weight(1f)) {
            when (val current = route) {
                SupportRoute.Home -> if (loadError != null) SupportUnreachable(Modifier.fillMaxSize()) else SupportHome(Modifier.fillMaxSize())
                is SupportRoute.NewTicket -> NewTicketForm(current.category, Modifier.fillMaxSize(), inlineSent)
                is SupportRoute.Ticket -> TicketView(current.id, Modifier.fillMaxSize())
            }
        }
    }
        pending?.let { LinkCodeDialog(it.discordName) }
        if (launch == SupportRepository.LaunchTicket.Failed || launch == SupportRepository.LaunchTicket.Unreachable) {
            val refused = launch == SupportRepository.LaunchTicket.Failed
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}, contentAlignment = Alignment.Center) {
                LaunchCard(
                    supportIcon("alert-triangle"),
                    SupportAway,
                    "Couldn't open that ticket",
                    if (refused) {
                        "It belongs to another account. Sign in to PolyPlus with the account that opened it, or open Support to see this account's tickets."
                    } else {
                        "PolyPlus didn't answer. Check your connection and try again."
                    },
                ) {
                    SupportButton("Close", {
                        SupportRepository.dismissLaunchTicket()
                        onClose?.invoke()
                    }, small = true)
                    if (refused) {
                        SupportButton("Open Support", SupportRepository::forgetLaunchTicket, primary = true, small = true)
                    } else {
                        SupportButton("Try again", SupportRepository::retryLaunchTicket, primary = true, small = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchCard(icon: String, tint: Color, title: String, text: String, actions: (@Composable RowScope.() -> Unit)? = null) {
    val shape = PolyTheme.shape(12.dp)
    Column(
        Modifier.widthIn(max = 320.dp).clip(shape).background(SupportDeep).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 24.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        IconTile(icon, 48.dp, 24.dp, tint = tint, radius = 14.dp)
        Spacer(Modifier.height(14.dp))
        Text(title, color = SocialTextPrimary, style = supportStyle(20, FontWeight.Bold, 24), textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(text, color = SocialTextSecondary, style = supportStyle(14, line = 21), textAlign = TextAlign.Center)
        if (actions != null) {
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
        }
    }
}

@Composable
private fun LinkNoticeBanner(modifier: Modifier) {
    val notice by SupportRepository.linkNotice.collectAsState()
    val current = notice ?: return
    val unlinked = current.kind == "unlinked"
    val text = current.text ?: if (unlinked) "You unlinked Discord @${current.discordName}. The team has been told." else "Discord @${current.discordName} was linked to this account"
    val notMe = current.notMeUrl?.takeIf { !unlinked }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(supportIcon(if (unlinked) "unlink" else "link-01"), null, Modifier.padding(top = 2.dp).size(14.dp), tint = SocialTextSecondary)
        Text(
            buildAnnotatedString {
                append(text)
                if (notMe != null) {
                    append(" · ")
                    withLink(LinkAnnotation.Clickable("not-me") { ClientPlatform.openUri(notMe) }) {
                        withStyle(SpanStyle(color = lerp(SocialTextPrimary, PolyTheme.accent, 0.6f), fontWeight = FontWeight.Medium, fontSize = 13.sp)) { append("Not me") }
                    }
                }
            },
            Modifier.weight(1f),
            color = SocialTextSecondary,
            style = supportStyle(12, line = 17),
        )
        IconButton(icon = LobbyIcons.CLOSE, contentDescription = "Dismiss", onClick = SupportRepository::dismissLinkNotice, modifier = Modifier.size(20.dp), tint = SocialTextSecondary)
    }
}

@Composable
private fun LinkCodeDialog(discordName: String) {
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val link = {
        if (code.length == 6 && !busy) {
            busy = true
            SupportRepository.confirmLink(code) {
                busy = false
                error = it
            }
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}, contentAlignment = Alignment.Center) {
        val shape = PolyTheme.shape(12.dp)
        Column(
            Modifier.width(260.dp).clip(shape).background(SupportDeep).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(start = 22.dp, end = 22.dp, top = 20.dp, bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("Link Discord @$discordName?", color = SocialTextPrimary, style = supportStyle(20, FontWeight.SemiBold, 26), legacyFormatting = false)
            val field = PolyTheme.shape(8.dp)
            Box(
                Modifier.fillMaxWidth().height(44.dp).clip(field).background(SupportDeep)
                    .border(SocialBorderWidth, if (error != null) SupportDnd else Color.Transparent, field),
                contentAlignment = Alignment.Center,
            ) {
                BasicTextField(
                    value = code,
                    onValueChange = {
                        code = it.filter(Char::isLetterOrDigit).take(6).uppercase()
                        error = null
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                    singleLine = true,
                    textStyle = supportStyle(20, FontWeight.Medium, spacing = 6f).copy(color = SocialTextPrimary, textAlign = TextAlign.Center),
                    cursorBrush = SolidColor(SocialTextPrimary),
                )
            }
            error?.let { Text(it, color = SocialDangerText, style = supportStyle(12, line = 16)) }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)) {
                SupportButton("Cancel", SupportRepository::clearLinkPending)
                SupportButton("Link", link, primary = true, enabled = code.length == 6 && !busy)
            }
        }
    }
}

@Composable
private fun SupportHome(modifier: Modifier) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<SupportArticle>?>(null) }
    var common by remember { mutableStateOf<List<SupportArticle>>(emptyList()) }
    val block = newTicketBlock()
    val known by SupportRepository.known.collectAsState()
    val focused by SupportRepository.focusedIncident.collectAsState()
    LaunchedEffect(Unit) { SupportRepository.refreshKnown() }
    DisposableEffect(Unit) { onDispose { SupportRepository.clearFocusedIncident() } }
    LaunchedEffect(Unit) {
        val job = SupportRepository.articles(null, null) { common = it.take(5) }
        try {
            job.join()
        } finally {
            job.cancel()
        }
    }
    LaunchedEffect(query) {
        if (query.isBlank()) {
            results = null
        } else {
            delay(SEARCH_DELAY_MS)
            val searched = query
            val job = SupportRepository.articles(null, searched) { if (query == searched) results = it.take(8) }
            try {
                job.join()
            } finally {
                job.cancel()
            }
        }
    }
    ScrollContainer(modifier = modifier) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 34.dp), verticalArrangement = Arrangement.spacedBy(22.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("How can we help?", color = SocialTextPrimary, style = supportStyle(26, FontWeight.Bold, 32))
                Text("Search the help articles, or open a ticket and we'll help you sort it out.", color = SocialTextSecondary, style = supportStyle(14))
            }
            if (known.isNotEmpty()) KnownIssues(known, focused)
            HomeSearch(query) { query = it.take(120) }
            val shown = results
            if (shown != null) {
                if (shown.isEmpty()) {
                    SupportEmptyPage(LobbyIcons.SEARCH, "No articles match", "Try other words, or open a ticket and we'll help.", Modifier.fillMaxWidth().padding(top = 60.dp), tint = SupportAway) {
                        NewTicketButton()
                    }
                    return@Column
                } else {
                    ArticleList(shown)
                }
            } else if (common.isNotEmpty()) {
                Column {
                    SupportSectionLabel("Common fixes")
                    ArticleList(common)
                }
            }
            val shape = PolyTheme.shape(10.dp)
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(shape)
                    .background(SocialCardBackground)
                    .border(SocialBorderWidth, SocialBorderColor, shape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                IconTile(supportIcon("message-chat-circle"), 40.dp, 20.dp)
                Column(Modifier.weight(1f)) {
                    Text("Still stuck?", color = SocialTextPrimary, style = supportStyle(15, FontWeight.SemiBold))
                    Text(block?.title ?: "Open a ticket. You can attach your log in one click.", color = SocialTextSecondary, style = supportStyle(13))
                }
                NewTicketButton()
            }
        }
    }
}

@Composable
private fun KnownIssues(incidents: List<SupportKnownIncident>, focused: String?) {
    val tone = SocialWarnColor
    val lead = incidents.firstOrNull { it.id == focused }
    val ordered = if (lead == null) incidents else listOf(lead) + (incidents - lead)
    val ring = tone.copy(alpha = 0.35f)
    Box(
        Modifier.fillMaxWidth().then(
            if (lead == null) {
                Modifier
            } else {
                Modifier.drawBehind {
                    val width = 2.dp.toPx()
                    drawRoundRect(
                        ring,
                        topLeft = Offset(-width / 2, -width / 2),
                        size = Size(size.width + width, size.height + width),
                        cornerRadius = CornerRadius(10.dp.toPx() + width / 2),
                        style = Stroke(width),
                    )
                }
            },
        ),
    ) {
        KnownIssuesCard(ordered, tone)
    }
}

@Composable
private fun KnownIssuesCard(incidents: List<SupportKnownIncident>, tone: Color) {
    NoticeCard(supportIcon("alert-triangle"), tone, 0.10f, 0.45f) {
        Text("KNOWN ISSUES RIGHT NOW", Modifier.padding(bottom = 4.dp), color = lerp(SocialTextPrimary, tone, 0.75f), style = supportStyle(11, FontWeight.Bold, spacing = 1.2f), maxLines = 1, softWrap = false)
        incidents.forEachIndexed { index, incident ->
            if (index > 0) Box(Modifier.padding(vertical = 12.dp).fillMaxWidth().height(SocialBorderWidth).background(supportMix(SocialBorderColor, tone, 0.25f)))
            Text(incident.title, color = SocialTextPrimary, style = supportStyle(15, FontWeight.SemiBold, 21), legacyFormatting = false)
            incident.publicMessage?.takeIf(String::isNotBlank)?.let { Box(Modifier.padding(top = 3.dp)) { SupportRichText(it, SocialTextSecondary, supportStyle(13, line = 19)) } }
            val project = incident.project?.takeIf { incident.affectsYou && it.isNotBlank() }
            val status = incident.statusUrl?.takeIf(String::isNotBlank)
            if (project != null || status != null) {
                Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    project?.let { YouUseBadge(it) }
                    status?.let { url -> SupportButton("Status", { ClientPlatform.openUri(url) }, icon = supportIcon("link-external-01"), small = true) }
                }
            }
        }
    }
}

@Composable
private fun YouUseBadge(project: String) {
    val shape = PolyTheme.shape(4.dp)
    Box(
        Modifier.height(18.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text("You use $project".uppercase(), color = SocialTextSecondary, style = supportStyle(10, FontWeight.Bold, spacing = 0.5f), maxLines = 1, softWrap = false, legacyFormatting = false)
    }
}

@Composable
private fun HomeSearch(query: String, onChange: (String) -> Unit) {
    val shape = PolyTheme.shape(10.dp)
    Row(
        Modifier.fillMaxWidth().height(46.dp).clip(shape).background(SupportSunken).border(SocialBorderWidth, SocialBorderColor, shape).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(LobbyIcons.SEARCH, null, Modifier.size(18.dp), tint = SupportFaint)
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) Text("Search for a problem, like \"game won't start\"", color = SupportFaint, style = supportStyle(15), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
            BasicTextField(
                value = query,
                onValueChange = onChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                textStyle = supportStyle(15).copy(color = SocialTextPrimary),
                cursorBrush = SolidColor(SocialTextPrimary),
            )
        }
    }
}

@Composable
internal fun NewTicketButton() {
    val block = newTicketBlock()
    SupportButton("New ticket", { SupportNavigation.go(SupportRoute.NewTicket()) }, icon = "plus", primary = true, enabled = block == null)
}

internal class TicketBlock(val icon: String, val title: String, val text: String, val strip: String, val tickets: List<SupportTicketSummary> = emptyList())

@Composable
internal fun newTicketBlock(): TicketBlock? {
    val limits by SupportRepository.limits.collectAsState()
    val tickets by SupportRepository.tickets.collectAsState()
    val offPage by SupportRepository.offPage.collectAsState()
    val open = (tickets + offPage.values).filter { it.status in SupportRepository.OPEN_STATUSES }
    val cap = limits.openTickets.max.takeIf { it > 0 } ?: SupportRepository.OPEN_TICKET_CAP.toLong()
    val cooldown = SupportRepository.parseTime(limits.cooldownUntil)
    val blockedUntil = SupportRepository.parseTime(limits.blockedUntil)
    val daily = limits.newTicketsPerDay
    val dailyFull = daily.max > 0 && daily.used >= daily.max
    val dailyReset = SupportRepository.parseTime(daily.resetsAt)
    val now = limitClock(limits, listOfNotNull(cooldown, blockedUntil, dailyReset.takeIf { dailyFull }))
    val clock = supportIcon("clock")
    return when {
        limits.blocked && (blockedUntil == null || blockedUntil > now) -> {
            val until = shortDay(limits.blockedUntil)
            val privacy = limits.privacyContact?.takeIf { it.isNotBlank() }?.let { " To ask about your data or have it deleted, contact $it." }.orEmpty()
            if (until != null) {
                TicketBlock("lock", "Support isn't available to you until $until", "You can't open tickets or send messages until then. You can still read your tickets.$privacy", "Unavailable until $until")
            } else {
                TicketBlock("lock", "Support isn't available to this account", "You can't open tickets or send messages. You can still read your tickets.$privacy", "Unavailable")
            }
        }
        maxOf(open.size.toLong(), limits.openTickets.used) >= cap -> {
            val count = maxOf(open.size.toLong(), cap)
            TicketBlock(
                clock,
                "You have $count open tickets, ${joinNumbers(open.map { it.number })}.",
                "That's the most you can have open at once. Add to one of them, or wait until one is solved.",
                "$count of $cap open",
                open,
            )
        }
        dailyFull && (dailyReset == null || dailyReset > now) -> {
            val later = laterText(limits.newTicketsPerDay.resetsAt)
            TicketBlock(
                clock,
                "You've opened ${limits.newTicketsPerDay.max} tickets in the last day",
                "You can open another $later. If it's the same problem, add to one of your tickets instead.",
                "Open another $later",
            )
        }
        cooldown != null && cooldown > now -> {
            val minutes = ((cooldown - now + 59_999) / 60_000).coerceAtLeast(1)
            val at = laterText(limits.cooldownUntil)
            TicketBlock(
                clock,
                "Your last ticket closed a few minutes ago",
                "You can open a new one in $minutes ${if (minutes == 1L) "minute" else "minutes"}, $at.",
                "Open another $at",
            )
        }
        else -> null
    }
}

@Composable
private fun limitClock(limits: SupportLimits, ends: List<Long>): Long {
    val now by produceState(System.currentTimeMillis(), limits) {
        while (true) {
            value = System.currentTimeMillis()
            val next = ends.filter { it > value }.minOrNull() ?: break
            delay(minOf(LIMIT_TICK_MS, next - value))
            if (System.currentTimeMillis() >= next) SupportRepository.refreshLimits()
        }
    }
    return now
}

@Composable
internal fun LimitPage(block: TicketBlock, modifier: Modifier) {
    Box(modifier.padding(horizontal = 80.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val shape = PolyTheme.shape(16.dp)
            Box(
                Modifier.padding(bottom = 6.dp).size(56.dp).clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(block.icon, null, Modifier.size(24.dp), tint = SocialWarnText)
            }
            Text(block.title, color = SocialTextPrimary, style = supportStyle(20, FontWeight.Bold), textAlign = TextAlign.Center)
            Text(block.text, Modifier.widthIn(max = 440.dp), color = SocialTextSecondary, style = supportStyle(14, line = 21), textAlign = TextAlign.Center)
            if (block.tickets.isNotEmpty()) {
                Column(Modifier.padding(top = 4.dp).widthIn(max = 420.dp).fillMaxWidth()) {
                    block.tickets.forEach { LimitTicketRow(it) }
                }
            }
        }
    }
}

@Composable
private fun LimitTicketRow(ticket: SupportTicketSummary) {
    val shape = PolyTheme.shape(8.dp)
    Row(
        Modifier
            .padding(top = 6.dp)
            .fillMaxWidth()
            .height(52.dp)
            .clip(shape)
            .background(SocialCardBackground)
            .border(SocialBorderWidth, SocialBorderColor, shape)
            .control(ticket.subject.ifBlank { "Ticket #${ticket.number}" }, { SupportNavigation.go(SupportRoute.Ticket(ticket.id)) }, A11yRole.Link, shape = shape)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        IconTile(categoryIcon(ticket.category))
        Column(Modifier.weight(1f)) {
            Text(ticket.subject.ifBlank { "Ticket #${ticket.number}" }, color = SocialTextSecondary, style = supportStyle(15, FontWeight.Medium, 19), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
            Text("${statusLabel(ticket.status, ticket.resolution)} · #${ticket.number}", color = SupportFaint, style = supportStyle(12, line = 15), maxLines = 1, softWrap = false)
        }
        Icon(supportIcon("chevron-right"), null, Modifier.size(16.dp), tint = SupportFaint)
    }
}

@Composable
private fun ArticleList(articles: List<SupportArticle>) {
    val shape = PolyTheme.shape(10.dp)
    Column(Modifier.fillMaxWidth().clip(shape).background(SocialCardBackground).border(SocialBorderWidth, SocialBorderColor, shape)) {
        articles.forEachIndexed { index, article ->
            if (index > 0) Divider()
            val url = article.url
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (url != null) Modifier.control(article.title, { ClientPlatform.openUri(url) }, A11yRole.Link, shape = RectangleShape) else Modifier)
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                IconTile(supportIcon("book-open-01"), fill = SupportSunken, tint = SocialTextSecondary, radius = 8.dp)
                Column(Modifier.weight(1f)) {
                    Text(article.title, color = SocialTextPrimary, style = supportStyle(14, FontWeight.Medium, 18), maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
                    article.category?.takeIf { it.isNotBlank() }?.let {
                        Text(it, color = SupportFaint, style = supportStyle(12, line = 16), maxLines = 1, overflow = TextOverflow.Ellipsis, softWrap = false, legacyFormatting = false)
                    }
                }
                Icon(supportIcon("chevron-right"), null, Modifier.size(16.dp), tint = SupportFaint)
            }
        }
    }
}

@Composable
internal fun ArticleRow(article: SupportArticle) {
    val url = article.url
    Row(
        Modifier
            .fillMaxWidth()
            .clip(PolyTheme.shape(6.dp))
            .then(if (url != null) Modifier.control(article.title, { ClientPlatform.openUri(url) }, A11yRole.Link, shape = PolyTheme.shape(6.dp)) else Modifier)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(supportIcon("book-open-01"), null, Modifier.size(16.dp), tint = SocialTextPrimary)
        Text(article.title, Modifier.weight(1f), color = SocialTextPrimary, style = supportStyle(14), maxLines = 2, overflow = TextOverflow.Ellipsis, legacyFormatting = false)
        article.readMinutes?.let { Text("$it min read", color = SupportFaint, style = supportStyle(12), maxLines = 1, softWrap = false) }
    }
}

@Composable
internal fun SupportSidePane(modifier: Modifier) {
    val route by SupportNavigation.route.collectAsState()
    ScrollContainer(modifier = modifier, gutter = 16.dp) {
        Column(Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(if (route == SupportRoute.Home) 12.dp else 10.dp)) {
            when (val current = route) {
                is SupportRoute.Ticket -> TicketDetails(current.id)
                is SupportRoute.NewTicket -> if (newTicketBlock() != null) OtherWays() else SentWithTicket()
                SupportRoute.Home -> OtherWays()
            }
        }
    }
}

@Composable
private fun OtherWays() {
    AsideTitle("Other ways", Modifier.padding(top = 4.dp))
    InfoCard(supportIcon("discord"), "Message us on Discord", "DM Polyfrost Support 1, 2 or 3", onClick = { ClientPlatform.openUri(SupportRepository.discordUrl()) })
    InfoCard(supportIcon("link-external-01"), "Help articles on the web", DOCS_URL.removePrefix("https://"), onClick = { ClientPlatform.openUri(DOCS_URL) })
    SupportNote("Each bot holds one of your tickets, and tickets you open on Discord show here too. Replies show here. If you write to a ticket's bot on Discord, replies go there too.", modifier = Modifier.padding(top = 6.dp))
}

@Composable
internal fun SentWithTicket() {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        AsideTitle("Sent with your ticket", Modifier.padding(top = 4.dp))
        Text("So staff don't have to ask.", color = SocialTextSecondary, style = supportStyle(12, line = 17))
    }
    SentWithTicketDetails()
}

@Composable
internal fun SentWithTicketDetails() {
    val lines = remember { SupportClientInfo.summaryLines() }
    Column(Modifier.padding(top = 4.dp)) {
        KeyValueRow("Account", padding = 8.dp) {
            PlayerHead(playerId = ClientPlatform.localPlayerUuid(), size = 24.dp, shape = PolyTheme.shape(5.dp))
            Text(ClientPlatform.localPlayerName(), color = SocialTextPrimary, style = supportStyle(13, FontWeight.Medium), maxLines = 1, softWrap = false)
        }
        lines.forEach { (label, value) -> KeyValueText(label, value, 8.dp) }
    }
    SupportNote("We never send your IP address. The full mod list is inside the log.", modifier = Modifier.padding(top = 6.dp))
}
