package org.polyfrost.polyplus.client.social

import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.socialFailure
import java.text.NumberFormat
import java.util.Locale

internal object FriendLimits {
    const val CLOSED_LABEL = "Not accepting friend requests"

    fun isClosed(error: Throwable): Boolean = error.socialFailure().code == SocialFailure.FRIEND_REQUESTS_CLOSED

    fun message(error: Throwable, accepting: Boolean, other: String?): String? {
        val failure = error.socialFailure()
        val max = NumberFormat.getIntegerInstance(Locale.ROOT).format(failure.max ?: SocialFailure.DEFAULT_MAX_FRIENDS)
        return when (failure.code) {
            SocialFailure.FRIEND_LIMIT -> if (accepting) {
                "You're at $max friends. Remove someone before you accept."
            } else {
                "You have $max friends, which is the limit. Remove someone to add more."
            }
            SocialFailure.FRIEND_LIMIT_OTHER -> "${other?.let(PlayerNamesRepository::nameOr) ?: "That player"} has $max friends and can't add more right now."
            SocialFailure.FRIEND_REQUESTS_CLOSED -> "Couldn't send a friend request."
            else -> null
        }
    }
}
