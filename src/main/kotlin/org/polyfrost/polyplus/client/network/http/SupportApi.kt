package org.polyfrost.polyplus.client.network.http

import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.SupportArticles
import org.polyfrost.polyplus.client.network.http.responses.SupportCodeRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportContentRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportCreateTicketRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportErrorBody
import org.polyfrost.polyplus.client.network.http.responses.SupportFulfilRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportFulfilled
import org.polyfrost.polyplus.client.network.http.responses.SupportIncident
import org.polyfrost.polyplus.client.network.http.responses.SupportKnownIncident
import org.polyfrost.polyplus.client.network.http.responses.SupportLimits
import org.polyfrost.polyplus.client.network.http.responses.SupportLinkNotice
import org.polyfrost.polyplus.client.network.http.responses.SupportMessage
import org.polyfrost.polyplus.client.network.http.responses.SupportOpenInRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportOutcomeRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportPostMessageRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportPostedMessage
import org.polyfrost.polyplus.client.network.http.responses.SupportProject
import org.polyfrost.polyplus.client.network.http.responses.SupportQueued
import org.polyfrost.polyplus.client.network.http.responses.SupportRatingRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportRedactionRules
import org.polyfrost.polyplus.client.network.http.responses.SupportRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportSettings
import org.polyfrost.polyplus.client.network.http.responses.SupportSolveRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportTestBuild
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketPage
import org.polyfrost.polyplus.client.network.http.responses.SupportTicketView
import org.polyfrost.polyplus.client.network.http.responses.SupportUpload
import org.polyfrost.polyplus.client.network.http.responses.SupportUploadRequest
import org.polyfrost.polyplus.client.network.http.responses.SupportUrl
import org.polyfrost.polyplus.client.utils.runSuspendCatching
import org.polyfrost.polyplus.libs.ktor.client.call.body
import org.polyfrost.polyplus.libs.ktor.client.plugins.ResponseException
import org.polyfrost.polyplus.libs.ktor.client.request.HttpRequestBuilder
import org.polyfrost.polyplus.libs.ktor.client.request.header
import org.polyfrost.polyplus.libs.ktor.client.request.parameter
import org.polyfrost.polyplus.libs.ktor.client.request.put
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.client.statement.HttpResponse
import org.polyfrost.polyplus.libs.ktor.client.statement.bodyAsText
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.HttpHeaders
import org.polyfrost.polyplus.libs.ktor.http.HttpMethod
import org.polyfrost.polyplus.libs.ktor.http.HttpStatusCode
import org.polyfrost.polyplus.libs.ktor.http.contentType
import org.polyfrost.polyplus.libs.ktor.http.isSuccess

class SupportApiException(
    val status: Int,
    val code: String?,
    message: String?,
    val retryAfter: Long? = null,
    cause: Throwable? = null,
) : RuntimeException(message ?: code ?: "HTTP $status", cause) {
    val playerMessage: String? = message
}

sealed interface SupportPostResult {
    class Posted(val posted: SupportPostedMessage) : SupportPostResult

    class Queued(val queueId: Long) : SupportPostResult
}

sealed interface SupportCreateResult {
    class Created(val ticket: SupportTicketView) : SupportCreateResult

    class Queued(val queueId: Long) : SupportCreateResult
}

object SupportApi {
    private const val CLIENT_HEADER = "X-Support-Client"
    private const val CLIENT = "game"

    private val base: String get() = "${PolyPlusConfig.apiUrl}/v1/support"

    private suspend fun send(path: String, method: HttpMethod, block: HttpRequestBuilder.() -> Unit = {}): HttpResponse {
        val response = try {
            PolyPlusClient.HTTP.requestAuthorized("$base$path", method) {
                header(CLIENT_HEADER, CLIENT)
                block()
            }
        } catch (exception: ResponseException) {
            val text = runSuspendCatching { exception.response.bodyAsText() }.getOrNull()
            val error = parseError(text) ?: parseError(exception.message?.substringAfter("Text: \"", "")?.removeSuffix("\""))
            throw SupportApiException(exception.response.status.value, error?.error, error?.message, error?.retryAfter, exception)
        }
        if (response.status.isSuccess()) return response
        val error = parseError(runSuspendCatching { response.bodyAsText() }.getOrNull())
        throw SupportApiException(response.status.value, error?.error, error?.message, error?.retryAfter)
    }

    private fun parseError(text: String?): SupportErrorBody? {
        if (text.isNullOrBlank()) return null
        return runCatching { PolyPlusClient.JSON.decodeFromString(SupportErrorBody.serializer(), text) }.getOrNull()
    }

    private suspend inline fun <reified T> call(path: String, method: HttpMethod, noinline block: HttpRequestBuilder.() -> Unit = {}): Result<T> =
        runSuspendCatching { send(path, method, block).body<T>() }

    private suspend fun unit(path: String, method: HttpMethod, block: HttpRequestBuilder.() -> Unit = {}): Result<Unit> =
        runSuspendCatching { send(path, method, block) }.map { }

    private suspend fun <T> list(path: String, serializer: KSerializer<T>, block: HttpRequestBuilder.() -> Unit = {}): Result<List<T>> =
        runSuspendCatching {
            val response = send(path, HttpMethod.Get, block)
            if (response.status == HttpStatusCode.NoContent) return@runSuspendCatching emptyList()
            val element = PolyPlusClient.JSON.parseToJsonElement(response.bodyAsText())
            val array = when (element) {
                is JsonArray -> element
                is JsonObject -> element.values.firstOrNull { it is JsonArray } as? JsonArray ?: JsonArray(emptyList())
                else -> JsonArray(emptyList())
            }
            decodeEach(array, serializer)
        }

    private fun <T> decodeEach(array: JsonArray, serializer: KSerializer<T>): List<T> =
        array.mapNotNull { item: JsonElement -> runCatching { PolyPlusClient.JSON.decodeFromJsonElement(serializer, item) }.getOrNull() }

    private inline fun <reified T> HttpRequestBuilder.json(body: T) {
        contentType(ContentType.Application.Json)
        setBody(body)
    }

    suspend fun tickets(cursor: String? = null, unread: Boolean = false): Result<SupportTicketPage> = call("/tickets", HttpMethod.Get) {
        if (cursor != null) parameter("cursor", cursor)
        if (unread) parameter("unread", true)
    }

    suspend fun ticket(id: String, before: Long? = null): Result<SupportTicketView> = call("/tickets/$id", HttpMethod.Get) {
        if (before != null) parameter("before", before)
    }

    suspend fun createTicket(request: SupportCreateTicketRequest): Result<SupportCreateResult> = runSuspendCatching {
        val response = send("/tickets", HttpMethod.Post) { json(request) }
        if (response.status == HttpStatusCode.Accepted) {
            SupportCreateResult.Queued(response.body<SupportQueued>().queueId)
        } else {
            SupportCreateResult.Created(response.body<SupportTicketView>())
        }
    }

    suspend fun postMessage(ticketId: String, request: SupportPostMessageRequest): Result<SupportPostResult> = runSuspendCatching {
        val response = send("/tickets/$ticketId/messages", HttpMethod.Post) { json(request) }
        if (response.status == HttpStatusCode.Accepted) {
            SupportPostResult.Queued(response.body<SupportQueued>().queueId)
        } else {
            SupportPostResult.Posted(response.body<SupportPostedMessage>())
        }
    }

    suspend fun editMessage(ticketId: String, messageId: Long, content: String): Result<SupportMessage> =
        call("/tickets/$ticketId/messages/$messageId", HttpMethod.Put) { json(SupportContentRequest(content)) }

    suspend fun deleteMessage(ticketId: String, messageId: Long): Result<Unit> =
        unit("/tickets/$ticketId/messages/$messageId", HttpMethod.Delete)

    suspend fun editQueued(queueId: Long, content: String): Result<Unit> =
        unit("/queued/$queueId", HttpMethod.Put) { json(SupportContentRequest(content)) }

    suspend fun deleteQueued(queueId: Long): Result<Unit> = unit("/queued/$queueId", HttpMethod.Delete)

    suspend fun markRead(ticketId: String, messageId: Long): Result<Unit> = unit("/tickets/$ticketId/read/$messageId", HttpMethod.Post)

    suspend fun solve(ticketId: String, selfResolved: Boolean): Result<SupportTicketView> =
        call("/tickets/$ticketId/solve", HttpMethod.Post) { json(SupportSolveRequest(selfResolved)) }

    suspend fun rate(ticketId: String, up: Boolean): Result<Unit> =
        unit("/tickets/$ticketId/rating", HttpMethod.Put) { json(SupportRatingRequest(up)) }

    suspend fun openInLauncher(ticketId: String): Result<Unit> =
        unit("/tickets/$ticketId/open-in", HttpMethod.Post) { json(SupportOpenInRequest("launcher")) }

    suspend fun openInDiscord(ticketId: String): Result<SupportUrl> = call("/tickets/$ticketId/open-in-discord", HttpMethod.Post)

    suspend fun startLink(): Result<SupportUrl> = call("/link/start", HttpMethod.Post)

    suspend fun confirmLink(code: String): Result<Unit> = unit("/link/confirm", HttpMethod.Post) { json(SupportCodeRequest(code)) }

    suspend fun linkNotice(): Result<SupportLinkNotice?> = runSuspendCatching {
        val response = send("/link-notice", HttpMethod.Get)
        if (response.status == HttpStatusCode.NoContent) null else response.body<SupportLinkNotice>()
    }

    suspend fun dismissLinkNotice(): Result<Unit> = unit("/link-notice", HttpMethod.Delete)

    suspend fun projects(): Result<List<SupportProject>> = list("/projects", SupportProject.serializer())

    suspend fun limits(): Result<SupportLimits> = call("/limits", HttpMethod.Get)

    suspend fun settings(): Result<SupportSettings> = call("/settings", HttpMethod.Get)

    suspend fun articles(category: String?, query: String?): Result<SupportArticles> = call("/articles", HttpMethod.Get) {
        if (!category.isNullOrBlank()) parameter("category", category)
        if (!query.isNullOrBlank()) parameter("q", query)
    }

    suspend fun redactionRules(): Result<SupportRedactionRules> = call("/redaction-rules", HttpMethod.Get)

    suspend fun incidentBanner(category: String?, projectId: String?): Result<List<SupportIncident>> =
        list("/incidents/banner", SupportIncident.serializer()) {
            if (!category.isNullOrBlank()) parameter("category", category)
            if (!projectId.isNullOrBlank()) parameter("project", projectId)
        }

    suspend fun knownIncidents(mods: Collection<String>): Result<List<SupportKnownIncident>> =
        list("/incidents/known", SupportKnownIncident.serializer()) {
            if (mods.isNotEmpty()) parameter("mods", mods.joinToString(","))
        }

    suspend fun requests(): Result<List<SupportRequest>> = list("/requests", SupportRequest.serializer())

    suspend fun fulfilRequest(ticketId: String, requestId: String, request: SupportFulfilRequest): Result<SupportFulfilled?> = runSuspendCatching {
        val response = send("/tickets/$ticketId/requests/$requestId/fulfil", HttpMethod.Post) { json(request) }
        runSuspendCatching { response.body<SupportFulfilled>() }.getOrNull()
    }

    suspend fun declineRequest(ticketId: String, requestId: String): Result<Unit> =
        unit("/tickets/$ticketId/requests/$requestId/decline", HttpMethod.Post)

    suspend fun testBuilds(ticketId: String): Result<List<SupportTestBuild>> =
        list("/tickets/$ticketId/test-builds", SupportTestBuild.serializer())

    suspend fun answerTestBuild(buildId: String, outcome: String): Result<SupportTestBuild> =
        call("/test-builds/$buildId/outcome", HttpMethod.Put) { json(SupportOutcomeRequest(outcome)) }

    suspend fun createUpload(request: SupportUploadRequest): Result<SupportUpload> =
        call("/attachments", HttpMethod.Post) { json(request) }

    suspend fun uploadBytes(upload: SupportUpload, bytes: ByteArray): Result<Unit> = runSuspendCatching {
        val response = PolyPlusClient.HTTP.put(upload.uploadUrl) {
            upload.headers.forEach { (name, value) ->
                when {
                    name.equals(HttpHeaders.ContentLength, ignoreCase = true) -> Unit
                    name.equals(HttpHeaders.ContentType, ignoreCase = true) -> contentType(ContentType.parse(value))
                    else -> header(name, value)
                }
            }
            setBody(bytes)
        }
        if (!response.status.isSuccess()) throw SupportApiException(response.status.value, "upload_failed", null)
    }
}
