package org.polyfrost.polyplus.client.gui.events

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.Instant
import org.polyfrost.polyplus.client.events.EventTheme
import org.polyfrost.polyplus.client.events.EventsRepository
import org.polyfrost.polyplus.client.events.SlotKey
import org.polyfrost.polyplus.client.events.day
import org.polyfrost.polyplus.client.events.readyAt
import org.polyfrost.polyplus.client.events.statusAt
import org.polyfrost.polyplus.client.events.theme
import org.polyfrost.polyplus.client.gui.lobbyshell.LobbyPage
import org.polyfrost.polyplus.client.lobby.BoardDoor
import org.polyfrost.polyplus.client.lobby.DoorLook
import org.polyfrost.polyplus.client.lobby.GiftDoor
import org.polyfrost.polyplus.client.lobby.LobbyAdvent
import org.polyfrost.polyplus.client.lobby.LobbyGift
import org.polyfrost.polyplus.client.network.http.responses.EventSlot
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import org.polyfrost.polyplus.client.network.http.responses.SlotStatus

internal object EventsStage {
    private var dismissed by mutableIntStateOf(-1)
    private var charged: SlotKey? = null

    var focus by mutableStateOf<SlotKey?>(null)

    var boardEvent by mutableStateOf<Int?>(null)

    fun reveal(): Pair<PlayerEvent, EventSlot>? {
        if (EventsRepository.claims == dismissed) return null
        val key = EventsRepository.justOpened ?: return null
        val event = EventsRepository.opened?.takeIf { it.id == key.eventId } ?: EventsRepository.events.firstOrNull { it.id == key.eventId } ?: return null
        val slot = event.slots.firstOrNull { it.slot == key.slot } ?: return null
        return event to slot
    }

    val held: SlotKey?
        get() = reveal()?.let { (event, slot) -> SlotKey(event.id, slot.slot) }

    val clear: Boolean
        get() = reveal() != null

    fun dismiss() {
        held?.let(EventsRepository::settle)
        dismissed = EventsRepository.claims
        LobbyGift.close()
        LobbyAdvent.close()
    }

    fun doors(now: Instant = Instant.now()): List<GiftDoor> =
        EventsRepository.running(now)
            .flatMap { event -> event.slots.filter { it.statusAt(now) == SlotStatus.Claimable }.map { event to it } }
            .sortedByDescending { (_, slot) -> slot.opensAt }
            .map { (event, slot) -> GiftDoor(SlotKey(event.id, slot.slot), slot.readyAt(now)) }

    fun boardDoors(now: Instant = Instant.now()): List<BoardDoor> {
        val advent = EventsRepository.running(now).filter { it.theme == EventTheme.Advent }
        val event = advent.firstOrNull { it.id == boardEvent } ?: advent.firstOrNull() ?: return emptyList()
        val held = held
        return event.slots.mapNotNull { slot ->
            val day = slot.day?.dayOfMonth ?: return@mapNotNull null
            val key = SlotKey(event.id, slot.slot)
            val status = slot.statusAt(now)
            val look = when {
                key == held -> DoorLook.CLOSED
                status == SlotStatus.Claimed -> DoorLook.OPEN
                slot.readyAt(now) -> DoorLook.READY
                status == SlotStatus.Claimable -> DoorLook.TASKS
                status == SlotStatus.Missed -> DoorLook.MISSED
                status == SlotStatus.Upcoming && slot.requirements.isNotEmpty() -> DoorLook.NOTE
                else -> DoorLook.CLOSED
            }
            BoardDoor(key, day, look, slot.requirements.count { !it.met })
        }
    }

    fun pickDoor(key: SlotKey) {
        focus = key
        val now = Instant.now()
        val event = EventsRepository.running(now).firstOrNull { it.id == key.eventId } ?: return
        val slot = event.slots.firstOrNull { it.slot == key.slot } ?: return
        if (!slot.readyAt(now) || EventsRepository.claiming != null) return
        charged = key
        LobbyAdvent.charge(key)
        EventsRepository.claim(event, slot)
    }

    fun festive(): Boolean = EventsRepository.running().any { it.theme == EventTheme.Advent }

    fun focusPill() {
        val now = Instant.now()
        focus = pillSlot(EventsRepository.running(now), now)
    }

    fun openGift(key: SlotKey?, onBrowse: () -> Unit) {
        val now = Instant.now()
        val running = EventsRepository.running(now)
        val picked = if (key == null) {
            running.flatMap { event -> event.slots.filter { it.readyAt(now) }.map { event to it } }.maxByOrNull { (_, slot) -> slot.opensAt }
        } else {
            running.firstOrNull { it.id == key.eventId }?.let { event -> event.slots.firstOrNull { it.slot == key.slot }?.let { event to it } }
        }
        if (picked == null || !picked.second.readyAt(now) || (picked.first.theme == EventTheme.Advent && LobbyAdvent.shown())) {
            focus = picked?.let { (event, slot) -> SlotKey(event.id, slot.slot) } ?: pillSlot(running, now)
            onBrowse()
            return
        }
        if (EventsRepository.claiming != null) return
        val (event, slot) = picked
        val target = SlotKey(event.id, slot.slot)
        charged = target
        focus = target
        LobbyGift.charge(target)
        EventsRepository.claim(event, slot)
    }

    fun settleCharge() {
        if (charged == null || EventsRepository.claiming != null) return
        charged = null
        if (reveal() == null) {
            LobbyGift.release()
            LobbyAdvent.release()
        }
    }
}

@Composable
internal fun BoxScope.EventRevealHost(page: LobbyPage, onBrowse: (() -> Unit)?) {
    val (event, slot) = EventsStage.reveal() ?: return
    ClaimReveal(event, slot, event.theme, page, onBrowse) { EventsStage.dismiss() }
}
