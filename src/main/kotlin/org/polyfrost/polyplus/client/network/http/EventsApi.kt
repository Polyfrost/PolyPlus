package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.PlayerEvent
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object EventsApi {
    suspend fun active(): Result<List<PlayerEvent>> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/events")

    suspend fun claim(eventId: Int, slot: String): Result<EventGrant> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/events/$eventId/claim/${URLEncoder.encode(slot, StandardCharsets.UTF_8.name()).replace("+", "%20")}")
}
