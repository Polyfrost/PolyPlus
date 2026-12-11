package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.polyplus.client.network.http.responses.ProfileSettings
import org.polyfrost.polyplus.client.network.websocket.ClientboundPacket
import org.polyfrost.polyplus.events.WebSocketMessage

object OwnProfileSettings {
    private val _changes = MutableSharedFlow<ProfileSettings>(extraBufferCapacity = 8)
    val changes: SharedFlow<ProfileSettings> = _changes.asSharedFlow()

    internal fun earlyInitialize() {
        eventHandler<WebSocketMessage> { event ->
            val packet = event.packet
            if (packet is ClientboundPacket.ProfileSettingsChanged) applyRemote(packet.settings())
        }
    }

    private fun applyRemote(settings: ProfileSettings) {
        ActivityReporter.setSharing(settings.showRecentActivity)
        _changes.tryEmit(settings)
    }
}
