package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.JsonObject
import org.polyfrost.polyplus.client.gui.PolyPlusLobbyScreen
import org.polyfrost.polyplus.client.gui.SocialOverlayScreen
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.util.concurrent.atomic.AtomicInteger

sealed interface SupportRoute {
    data object Home : SupportRoute

    data class NewTicket(val category: String? = null) : SupportRoute

    data class Ticket(val id: String) : SupportRoute
}

data class SupportTicketPrefill(val category: String, val projectModId: String?, val voice: JsonObject?)

object SupportNavigation {
    private val _route = MutableStateFlow<SupportRoute>(SupportRoute.Home)
    val route: StateFlow<SupportRoute> = _route.asStateFlow()

    private val _prefill = MutableStateFlow<SupportTicketPrefill?>(null)
    val prefill: StateFlow<SupportTicketPrefill?> = _prefill.asStateFlow()

    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    @Volatile
    private var pendingOverlay = false

    @Volatile
    private var pendingLobby = false

    @Volatile
    var visible: Boolean = false
        private set

    private val hosts = AtomicInteger(0)

    fun hostShown() {
        visible = hosts.incrementAndGet() > 0
    }

    fun hostHidden() {
        visible = hosts.decrementAndGet().coerceAtLeast(0) > 0
    }

    fun go(route: SupportRoute) {
        _route.value = route
        if (route is SupportRoute.Ticket) SupportRepository.loadTicket(route.id)
    }

    fun newTicket(prefill: SupportTicketPrefill) {
        _prefill.value = prefill
        go(SupportRoute.NewTicket(prefill.category))
        open()
    }

    fun takePrefill(): SupportTicketPrefill? = _prefill.value.also { _prefill.value = null }

    fun showNotice(text: String?) {
        _notice.value = text
    }

    fun viewing(ticketId: String): Boolean = visible && (_route.value as? SupportRoute.Ticket)?.id == ticketId

    fun open(ticketId: String? = null) {
        if (ticketId != null) go(SupportRoute.Ticket(ticketId))
        ClientPlatform.runOnMain {
            val screen = ClientPlatform.currentScreen()
            pendingLobby = screen is PolyPlusLobbyScreen && screen.lobby.setup
            when (screen) {
                is PolyPlusLobbyScreen -> if (!screen.lobby.setup) screen.showPage(LobbyPage.Support)
                is SocialOverlayScreen -> screen.showSupport()
                else -> {
                    pendingOverlay = true
                    SocialOverlay.open(screen)
                }
            }
        }
    }

    fun consumePendingLobby(): Boolean {
        val was = pendingLobby
        pendingLobby = false
        return was
    }

    fun consumePendingOverlay(): Boolean {
        val was = pendingOverlay
        pendingOverlay = false
        return was
    }
}
