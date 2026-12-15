package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.Profile
import org.polyfrost.polyplus.client.network.http.responses.ProfileSettings
import org.polyfrost.polyplus.client.social.ActivityReporter
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.HttpMethod
import org.polyfrost.polyplus.libs.ktor.http.contentType

object ProfileApi {
    suspend fun profile(player: String): Result<Profile> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/players/$player/profile")

    suspend fun ownSettings(): Result<ProfileSettings> =
        PolyPlusClient.HTTP.getBodyAuthorized<ProfileSettings>("${PolyPlusConfig.apiUrl}/v1/account/profile")
            .onSuccess { ActivityReporter.setSharing(it.showRecentActivity) }

    suspend fun saveSettings(settings: ProfileSettings): Result<ProfileSettings> =
        PolyPlusClient.HTTP.requestBodyAuthorized<ProfileSettings>("${PolyPlusConfig.apiUrl}/v1/account/profile", HttpMethod.Put) {
            contentType(ContentType.Application.Json)
            setBody(settings)
        }.onSuccess { ActivityReporter.setSharing(it.showRecentActivity) }
}
