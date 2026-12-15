package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class Pronoun(val key: String, val label: String) {
    He("he", "he/him"),
    She("she", "she/her"),
    They("they", "they/them"),
    It("it", "it/its"),
    AnyPronouns("any", "any pronouns"),
    Ask("ask", "ask me");

    companion object {
        fun label(key: String): String? = entries.firstOrNull { it.key == key }?.label

        fun describe(keys: List<String>): String? = keys.mapNotNull(::label).takeIf { it.isNotEmpty() }?.joinToString(", ")
    }
}

@Serializable(with = ProfileVisibility.Serializer::class)
enum class ProfileVisibility(val serializedName: String, val label: String, val detail: String) {
    Everyone("everyone", "Everyone", "Anyone with PolyPlus"),
    Friends("friends", "Friends", "Only your friends"),
    Nobody("nobody", "Nobody", "Friends still see your name and status");

    internal object Serializer : KSerializer<ProfileVisibility> by ApiEnumSerializer(
        "ProfileVisibility",
        ProfileVisibility.entries,
        Everyone,
        ProfileVisibility::serializedName,
    )
}

@Serializable
data class MutualFriends(
    val count: Int = 0,
    val heads: List<String> = emptyList(),
)

@Serializable
data class SharedGroup(
    val id: Int,
    val name: String? = null,
)

@Serializable
data class Profile(
    val player: String,
    val name: String? = null,
    val pronouns: List<String> = emptyList(),
    val discord: String? = null,
    @SerialName("member_since") val memberSince: String? = null,
    val plus: Boolean = false,
    val staff: Boolean = false,
    val status: PlayerStatus? = null,
    @Serializable(with = ActivitySerializer::class) val activity: Activity? = null,
    @SerialName("custom_status") @Serializable(with = CustomStatusTextSerializer::class) val customStatus: String? = null,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("friends_since") val friendsSince: String? = null,
    @SerialName("friend_count") val friendCount: Int? = null,
    @SerialName("mutual_friends") val mutualFriends: MutualFriends? = null,
    @SerialName("shared_groups") val sharedGroups: List<SharedGroup> = emptyList(),
    @SerialName("accepts_friend_requests") val acceptsFriendRequests: Boolean = true,
)

@Serializable
data class ProfileSettings(
    val pronouns: List<String> = emptyList(),
    @SerialName("show_discord") val showDiscord: Boolean = false,
    val visibility: ProfileVisibility = ProfileVisibility.Everyone,
    @SerialName("friend_list_visibility") val friendListVisibility: ProfileVisibility = ProfileVisibility.Friends,
    @SerialName("show_in_mutual_friends") val showInMutualFriends: Boolean = true,
    @SerialName("show_recent_activity") val showRecentActivity: Boolean = true,
)
