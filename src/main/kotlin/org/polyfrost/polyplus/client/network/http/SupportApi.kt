package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.libs.ktor.client.call.body
import org.polyfrost.polyplus.libs.ktor.client.request.forms.FormDataContent
import org.polyfrost.polyplus.libs.ktor.client.request.post
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.http.Parameters
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.MclogsUpload
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.social.ChatIdentity.applyActAs
import org.polyfrost.polyplus.client.utils.runSuspendCatching

object SupportApi {
    private const val MCLOGS_URL = "https://api.mclo.gs/1/log"

    suspend fun open(): Result<GroupSummary> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/support") { applyActAs() }

    suspend fun uploadLog(content: String): Result<String> = runSuspendCatching {
        val upload = PolyPlusClient.HTTP.post(MCLOGS_URL) {
            setBody(FormDataContent(Parameters.build { append("content", content) }))
        }.body<MclogsUpload>()
        upload.url?.takeIf { upload.success } ?: error(upload.error ?: "mclo.gs rejected the log")
    }
}
