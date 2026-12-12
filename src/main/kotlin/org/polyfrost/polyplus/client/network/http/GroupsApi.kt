package org.polyfrost.polyplus.client.network.http

import kotlinx.serialization.json.JsonObject
import org.polyfrost.polyplus.libs.ktor.client.plugins.ClientRequestException
import org.polyfrost.polyplus.libs.ktor.client.plugins.ServerResponseException
import org.polyfrost.polyplus.libs.ktor.client.request.parameter
import org.polyfrost.polyplus.libs.ktor.client.request.setBody
import org.polyfrost.polyplus.libs.ktor.client.statement.HttpResponse
import org.polyfrost.polyplus.libs.ktor.client.statement.bodyAsText
import org.polyfrost.polyplus.libs.ktor.http.ContentType
import org.polyfrost.polyplus.libs.ktor.http.HttpMethod
import org.polyfrost.polyplus.libs.ktor.http.contentType
import org.polyfrost.polyplus.libs.ktor.http.isSuccess
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.PolyPlusConfig
import org.polyfrost.polyplus.client.network.http.responses.CreateGroupRequest
import org.polyfrost.polyplus.client.network.http.responses.CreatedGroupRefusals
import org.polyfrost.polyplus.client.network.http.responses.EditGroupMessageRequest
import org.polyfrost.polyplus.client.network.http.responses.GroupHistory
import org.polyfrost.polyplus.client.network.http.responses.GroupMessage
import org.polyfrost.polyplus.client.network.http.responses.GroupMuteRequest
import org.polyfrost.polyplus.client.network.http.responses.GroupMuteState
import org.polyfrost.polyplus.client.network.http.responses.GroupOwnerRequest
import org.polyfrost.polyplus.client.network.http.responses.GroupSummary
import org.polyfrost.polyplus.client.network.http.responses.GroupUnread
import org.polyfrost.polyplus.client.network.http.responses.MarkReadRequest
import org.polyfrost.polyplus.client.network.http.responses.MuteDuration
import org.polyfrost.polyplus.client.network.http.responses.RefusedGroupAdd
import org.polyfrost.polyplus.client.network.http.responses.SendGroupMessageRequest
import org.polyfrost.polyplus.client.social.ChatIdentity.applyActAs
import org.polyfrost.polyplus.client.utils.runSuspendCatching

object GroupsApi {
    suspend fun listPage(cursor: String?): Result<CursorPage<GroupSummary>> =
        PolyPlusClient.HTTP.pageAuthorized("${PolyPlusConfig.apiUrl}/v1/groups", cursor) { applyActAs() }

    suspend fun delegations(): Result<List<String>> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/groups/delegations")

    suspend fun openDirectMessage(player: String): Result<GroupSummary> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/groups/dm/$player")

    class CreatedGroup(val group: GroupSummary, val refused: List<RefusedGroupAdd>)

    suspend fun createGroup(name: String, members: List<String>): Result<CreatedGroup> =
        PolyPlusClient.HTTP.postBodyAuthorized<JsonObject>("${PolyPlusConfig.apiUrl}/groups") {
            contentType(ContentType.Application.Json)
            setBody(CreateGroupRequest(name, members))
        }.mapCatching { body ->
            CreatedGroup(
                PolyPlusClient.JSON.decodeFromJsonElement(GroupSummary.serializer(), body),
                PolyPlusClient.JSON.decodeFromJsonElement(CreatedGroupRefusals.serializer(), body).refused,
            )
        }

    suspend fun addMember(groupId: Int, player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.postAuthorized("${PolyPlusConfig.apiUrl}/groups/$groupId/members/$player").requireSuccess()
    }

    suspend fun setOwner(groupId: Int, player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.putAuthorized("${PolyPlusConfig.apiUrl}/v1/groups/$groupId/owner") {
            contentType(ContentType.Application.Json)
            setBody(GroupOwnerRequest(player))
        }.requireSuccess()
    }

    suspend fun mute(groupId: Int, duration: MuteDuration): Result<GroupMuteState> =
        PolyPlusClient.HTTP.requestBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/groups/$groupId/mute", HttpMethod.Put) {
            contentType(ContentType.Application.Json)
            setBody(GroupMuteRequest(duration))
        }

    suspend fun unmute(groupId: Int): Result<GroupMuteState> =
        PolyPlusClient.HTTP.requestBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/groups/$groupId/mute", HttpMethod.Delete)

    private suspend fun HttpResponse.requireSuccess() {
        if (status.isSuccess()) return
        val text = bodyAsText()
        throw if (status.value >= 500) ServerResponseException(this, text) else ClientRequestException(this, text)
    }

    suspend fun removeMember(groupId: Int, player: String): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.deleteAuthorized("${PolyPlusConfig.apiUrl}/groups/$groupId/members/$player")
        Unit
    }

    suspend fun history(groupId: Int, before: Long? = null, limit: Long? = null): Result<GroupHistory> =
        PolyPlusClient.HTTP.getBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/groups/$groupId/messages") {
            applyActAs()
            if (before != null) parameter("before", before)
            if (limit != null) parameter("limit", limit)
        }

    suspend fun messages(groupId: Int, before: Long? = null, limit: Long? = null): Result<List<GroupMessage>> =
        history(groupId, before, limit).map { it.messages }

    suspend fun sendMessage(groupId: Int, content: String, idempotencyKey: String? = null): Result<GroupMessage> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/groups/$groupId/messages") {
            applyActAs()
            contentType(ContentType.Application.Json)
            setBody(SendGroupMessageRequest(content, idempotencyKey))
        }

    suspend fun editMessage(groupId: Int, messageId: Long, content: String): Result<GroupMessage> =
        PolyPlusClient.HTTP.patchBodyAuthorized("${PolyPlusConfig.apiUrl}/groups/$groupId/messages/$messageId") {
            applyActAs()
            contentType(ContentType.Application.Json)
            setBody(EditGroupMessageRequest(content))
        }

    suspend fun deleteMessage(groupId: Int, messageId: Long): Result<Unit> = runSuspendCatching {
        PolyPlusClient.HTTP.deleteAuthorized("${PolyPlusConfig.apiUrl}/groups/$groupId/messages/$messageId") { applyActAs() }
        Unit
    }

    suspend fun markRead(groupId: Int, messageId: Long): Result<GroupUnread> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/v1/groups/$groupId/read") {
            applyActAs()
            contentType(ContentType.Application.Json)
            setBody(MarkReadRequest(messageId))
        }

    suspend fun claim(groupId: Int): Result<GroupSummary> =
        PolyPlusClient.HTTP.postBodyAuthorized("${PolyPlusConfig.apiUrl}/groups/$groupId/claim") { applyActAs() }
}
