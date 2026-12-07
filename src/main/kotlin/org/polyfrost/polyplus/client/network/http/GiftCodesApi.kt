package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.EventGrant
import org.polyfrost.polyplus.client.network.http.responses.RedeemGiftCodeRequest
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.contentType

object GiftCodesApi {
    suspend fun redeem(code: String): Result<List<EventGrant>> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/gift-codes/redeem") {
            contentType(ContentType.Application.Json)
            setBody(RedeemGiftCodeRequest(code))
        }
}
