package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.BestFriendBody
import org.polyfrost.polyplus.client.network.http.responses.BlockedPlayer
import org.polyfrost.polyplus.client.network.http.responses.Friend
import org.polyfrost.polyplus.client.network.http.responses.FriendNotifyBody
import org.polyfrost.polyplus.client.network.http.responses.FriendRequest
import org.polyfrost.polyplus.client.network.http.responses.RecentPlayer
import org.polyfrost.polyplus.client.network.http.responses.RedeemReferralRequest
import org.polyfrost.polyplus.client.network.http.responses.ReferralInfo
import org.polyfrost.polyplus.client.network.http.responses.ReferralRedeemed
import org.polyfrost.polyplus.client.network.http.responses.Relationship
import org.polyfrost.polyplus.client.network.http.responses.SocialSettings
import org.polyfrost.polyplus.client.network.http.responses.SocialSettingsPatch
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import org.polyfrost.polyplus.libs.ktor.client.request.parameter
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.HttpMethod
import org.polyfrost.polyplus.libs.ktor.http.contentType

object SocialApi {
    suspend fun friendsPage(cursor: String?): Result<CursorPage<Friend>> =
        PolyPlusClient.HTTP.pageAuthorized("${PolyPlusConfig.apiUrl}/v1/social/friends", cursor)

    suspend fun removeFriend(player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.deleteAuthorized("${PolyPlusConfig.apiUrl}/social/friends/$player")
        Unit
    }

    suspend fun incomingRequestsPage(cursor: String?): Result<CursorPage<FriendRequest>> =
        PolyPlusClient.HTTP.pageAuthorized("${PolyPlusConfig.apiUrl}/v1/social/requests/incoming", cursor)

    suspend fun outgoingRequestsPage(cursor: String?): Result<CursorPage<FriendRequest>> =
        PolyPlusClient.HTTP.pageAuthorized("${PolyPlusConfig.apiUrl}/v1/social/requests/outgoing", cursor)

    suspend fun sendRequest(player: String): Result<FriendRequest?> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/social/requests/$player")

    suspend fun acceptRequest(id: Int): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.postAuthorized("${PolyPlusConfig.apiUrl}/social/requests/$id/accept")
        Unit
    }

    suspend fun declineRequest(id: Int): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.postAuthorized("${PolyPlusConfig.apiUrl}/social/requests/$id/decline")
        Unit
    }

    suspend fun cancelRequest(id: Int): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.deleteAuthorized("${PolyPlusConfig.apiUrl}/social/requests/$id")
        Unit
    }

    suspend fun blockedPage(cursor: String?): Result<CursorPage<BlockedPlayer>> =
        PolyPlusClient.HTTP.pageAuthorized("${PolyPlusConfig.apiUrl}/v1/social/blocked", cursor)

    suspend fun blockedIds(): Result<List<String>> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/social/blocked/ids")

    suspend fun block(player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.postAuthorized("${PolyPlusConfig.apiUrl}/social/blocked/$player")
        Unit
    }

    suspend fun unblock(player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.deleteAuthorized("${PolyPlusConfig.apiUrl}/social/blocked/$player")
        Unit
    }

    suspend fun referral(): Result<ReferralInfo> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/social/referral")

    /** Befriends the code's owner. */
    suspend fun redeemReferral(code: String): Result<ReferralRedeemed> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/social/referral/redeem") {
            contentType(ContentType.Application.Json)
            setBody(RedeemReferralRequest(code))
        }

    suspend fun setFriendNotify(player: String, notify: Boolean): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.putAuthorized("${PolyPlusConfig.apiUrl}/v1/social/friends/$player/notify") {
            contentType(ContentType.Application.Json)
            setBody(FriendNotifyBody(notify))
        }
        Unit
    }

    suspend fun setBestFriend(player: String, best: Boolean): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.putAuthorized("${PolyPlusConfig.apiUrl}/v1/social/friends/$player/best-friend") {
            contentType(ContentType.Application.Json)
            setBody(BestFriendBody(best))
        }
        Unit
    }

    suspend fun socialSettings(): Result<SocialSettings> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/account/social-settings")

    suspend fun putSocialSettings(settings: SocialSettingsPatch): Result<SocialSettings> =
        PolyPlusClient.HTTP.requestBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/account/social-settings", HttpMethod.Put) {
            contentType(ContentType.Application.Json)
            setBody(settings)
        }

    suspend fun recentPage(cursor: String?): Result<CursorPage<RecentPlayer>> =
        PolyPlusClient.HTTP.pageAuthorized("${PolyPlusConfig.apiUrl}/v1/social/recent", cursor) {
            parameter("include_friends", true)
        }

    suspend fun relationship(player: String): Result<Relationship> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/social/relationship/$player")

    suspend fun removeRecent(player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.deleteAuthorized("${PolyPlusConfig.apiUrl}/v1/social/recent/$player")
        Unit
    }
}
