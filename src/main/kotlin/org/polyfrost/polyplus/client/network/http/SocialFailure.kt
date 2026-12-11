package org.polyfrost.polyplus.client.network.http

import org.polyfrost.polyplus.libs.ktor.client.plugins.ResponseException
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.responses.GroupAddsFrom
import org.polyfrost.polyplus.client.network.http.responses.SocialErrorBody

internal class SocialFailure(
    val status: Int?,
    val code: String?,
    val message: String?,
    val retryAfterSeconds: Long?,
    val max: Int?,
    val windowMinutes: Long? = null,
    val player: String? = null,
    val groupAddsFrom: GroupAddsFrom? = null,
) {
    fun minutesToWait(): Long? = retryAfterSeconds?.let { ((it + SECONDS_PER_MINUTE - 1) / SECONDS_PER_MINUTE).coerceAtLeast(1L) }

    fun retryAt(now: Long = System.currentTimeMillis()): Long = now + (retryAfterSeconds ?: DEFAULT_RETRY_SECONDS) * MILLIS_PER_SECOND

    companion object {
        const val EDIT_WINDOW_CLOSED = "edit_window_closed"
        const val FRIEND_LIMIT = "friend_limit"
        const val FRIEND_LIMIT_OTHER = "friend_limit_other"
        const val FRIEND_REQUESTS_CLOSED = "friend_requests_closed"
        const val MESSAGE_UNAVAILABLE = "message_unavailable"
        const val NOT_FRIENDS = "not_friends"
        const val ACCOUNT_UNAVAILABLE = "account_unavailable"
        const val BLOCKED = "blocked"
        const val UNAVAILABLE = "unavailable"
        const val GROUP_ADDS_CLOSED = "group_adds_closed"
        const val NOT_MEMBER = "not_member"
        const val DEFAULT_MAX_FRIENDS = 1000
        private const val SECONDS_PER_MINUTE = 60L
        private const val DEFAULT_RETRY_SECONDS = 60L
        private const val MILLIS_PER_SECOND = 1_000L
        private const val STATUS_NOT_FOUND = 404
        private const val STATUS_CONFLICT = 409
        private const val STATUS_FORBIDDEN = 403
        private const val STATUS_TOO_MANY = 429
        private const val STATUS_GONE = 410

        fun isNotFound(failure: SocialFailure): Boolean = failure.status == STATUS_NOT_FOUND

        fun isConflict(failure: SocialFailure): Boolean = failure.status == STATUS_CONFLICT

        fun isForbidden(failure: SocialFailure): Boolean = failure.status == STATUS_FORBIDDEN

        fun isRateLimited(failure: SocialFailure): Boolean = failure.status == STATUS_TOO_MANY

        fun isUnavailable(failure: SocialFailure): Boolean = failure.status == STATUS_GONE || failure.code == MESSAGE_UNAVAILABLE

        fun isNotFriends(failure: SocialFailure): Boolean = refusedWith(failure, NOT_FRIENDS)

        fun isAccountUnavailable(failure: SocialFailure): Boolean = refusedWith(failure, ACCOUNT_UNAVAILABLE)

        fun isBlocked(failure: SocialFailure): Boolean = refusedWith(failure, BLOCKED) || refusedWith(failure, UNAVAILABLE)

        fun isGroupAddsClosed(failure: SocialFailure): Boolean = refusedWith(failure, GROUP_ADDS_CLOSED)

        fun isNotMember(failure: SocialFailure): Boolean = failure.status == STATUS_CONFLICT && failure.code == NOT_MEMBER

        fun isDirectRefusal(failure: SocialFailure): Boolean = isNotFriends(failure) || isAccountUnavailable(failure) || isBlocked(failure)

        private fun refusedWith(failure: SocialFailure, code: String): Boolean =
            (failure.status == STATUS_FORBIDDEN || failure.status == STATUS_CONFLICT) && failure.code == code
    }
}

private val SERVER_TEXT = Regex("Text: \"(.*)\"$", RegexOption.DOT_MATCHES_ALL)

internal fun Throwable.socialFailure(): SocialFailure {
    val response = generateSequence(this) { it.cause }.filterIsInstance<ResponseException>().firstOrNull()
    val text = message?.let { SERVER_TEXT.find(it)?.groupValues?.get(1) }
    val body = text?.let { raw ->
        runCatching { PolyPlusClient.JSON.decodeFromString(SocialErrorBody.serializer(), raw) }.getOrNull()
            ?: runCatching { PolyPlusClient.JSON.decodeFromString(SocialErrorBody.serializer(), raw.replace("\\\"", "\"")) }.getOrNull()
    }
    val header = response?.response?.headers?.get("Retry-After")?.trim()?.toLongOrNull()
    return SocialFailure(
        status = response?.response?.status?.value,
        code = body?.error ?: text?.trim()?.takeIf { it.matches(CODE) },
        message = body?.message,
        retryAfterSeconds = body?.retryAfter ?: header,
        max = body?.max,
        windowMinutes = body?.windowMinutes,
        player = body?.player,
        groupAddsFrom = body?.groupAddsFrom,
    )
}

private val CODE = Regex("[a-z_]{3,48}")
