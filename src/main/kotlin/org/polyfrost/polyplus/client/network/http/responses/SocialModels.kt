package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable(with = RelationshipKind.Serializer::class)
enum class RelationshipKind(val serializedName: String) {
    Friend("friend"),
    BestFriend("best_friend"),
    Unknown("unknown");

    internal object Serializer : KSerializer<RelationshipKind> by ApiEnumSerializer(
        "RelationshipKind",
        RelationshipKind.entries,
        Unknown,
        RelationshipKind::serializedName,
    )
}

@Serializable(with = PlayerStatus.Serializer::class)
enum class PlayerStatus(val serializedName: String) {
    Online("online"),
    Offline("offline"),
    Busy("busy"),
    Mobile("mobile"),
    Away("away"),
    Unknown("unknown");

    val isOnline: Boolean
        get() = this == Online || this == Busy || this == Mobile || this == Away

    internal object Serializer : KSerializer<PlayerStatus> by ApiEnumSerializer(
        "PlayerStatus",
        PlayerStatus.entries,
        Unknown,
        PlayerStatus::serializedName,
    )
}

@Serializable
data class PlayerStatusBody(val status: PlayerStatus)

@Serializable
data class CustomStatusBody(@Serializable(with = CustomStatusTextSerializer::class) val text: String? = null)

@Serializable
data class LinkedAccountInfo(
    val provider: String,
    @SerialName("provider_user_id") val providerUserId: String,
    val username: String? = null,
    @SerialName("linked_at") val linkedAt: String,
)

@Serializable
data class StartLinkResponse(val url: String)

@Serializable
data class Friend(
    val player: String,
    val kind: RelationshipKind,
    val since: String,
    val online: Boolean = false,
    val status: PlayerStatus = PlayerStatus.Unknown,
    @SerialName("notify_online") val notifyOnline: Boolean = true,
    @SerialName("best_friend") val bestFriend: Boolean = false,
    @Serializable(with = ActivitySerializer::class) val activity: Activity? = null,
    @SerialName("custom_status") @Serializable(with = CustomStatusTextSerializer::class) val customStatus: String? = null,
    @SerialName("last_seen_at") val lastSeenAt: String? = null,
    @SerialName("accepts_group_adds") val acceptsGroupAdds: Boolean = true,
)

@Serializable
data class FriendRequest(
    val id: Int,
    val player: String,
    @SerialName("created_at") val createdAt: String,
)

@Serializable
data class BlockedPlayer(
    val player: String,
    val since: String,
)

@Serializable
data class ReferralInfo(
    val code: String,
    val referrals: Long = 0,
    @SerialName("referred_by") val referredBy: String? = null,
    /** ISO-8601; null once the player has used a code, or if they can't. */
    @SerialName("redeemable_until") val redeemableUntil: String? = null,
)

@Serializable
data class RedeemReferralRequest(val code: String)

@Serializable
data class ReferralRedeemed(val player: String)

@Serializable(with = FriendRequestsFrom.Serializer::class)
enum class FriendRequestsFrom(val serializedName: String, val label: String) {
    Everyone("everyone", "Everyone"),
    FriendsOfFriends("friends_of_friends", "Friends of friends"),
    Nobody("nobody", "Nobody");

    internal object Serializer : KSerializer<FriendRequestsFrom> by ApiEnumSerializer(
        "FriendRequestsFrom",
        FriendRequestsFrom.entries,
        Everyone,
        FriendRequestsFrom::serializedName,
    )
}

@Serializable(with = GroupAddsFrom.Serializer::class)
enum class GroupAddsFrom(val serializedName: String, val label: String) {
    Friends("friends", "Friends"),
    FriendsOfFriends("friends_of_friends", "Friends of friends"),
    Nobody("nobody", "Nobody");

    internal object Serializer : KSerializer<GroupAddsFrom> by ApiEnumSerializer(
        "GroupAddsFrom",
        GroupAddsFrom.entries,
        Friends,
        GroupAddsFrom::serializedName,
    )
}

@Serializable
data class SocialSettings(
    @SerialName("notify_friends_online") val notifyFriendsOnline: Boolean = true,
    @SerialName("notify_best_friends_only") val notifyBestFriendsOnly: Boolean = false,
    @SerialName("record_encounters") val recordEncounters: Boolean = true,
    @SerialName("friend_requests_from") val friendRequestsFrom: FriendRequestsFrom = FriendRequestsFrom.Everyone,
    @SerialName("group_adds_from") val groupAddsFrom: GroupAddsFrom = GroupAddsFrom.Friends,
)

@Serializable
data class SocialSettingsPatch(
    @SerialName("notify_friends_online") val notifyFriendsOnline: Boolean? = null,
    @SerialName("notify_best_friends_only") val notifyBestFriendsOnly: Boolean? = null,
    @SerialName("record_encounters") val recordEncounters: Boolean? = null,
    @SerialName("friend_requests_from") val friendRequestsFrom: FriendRequestsFrom? = null,
    @SerialName("group_adds_from") val groupAddsFrom: GroupAddsFrom? = null,
) {
    fun applyTo(settings: SocialSettings): SocialSettings = SocialSettings(
        notifyFriendsOnline ?: settings.notifyFriendsOnline,
        notifyBestFriendsOnly ?: settings.notifyBestFriendsOnly,
        recordEncounters ?: settings.recordEncounters,
        friendRequestsFrom ?: settings.friendRequestsFrom,
        groupAddsFrom ?: settings.groupAddsFrom,
    )

    companion object {
        fun between(before: SocialSettings, after: SocialSettings): SocialSettingsPatch = SocialSettingsPatch(
            after.notifyFriendsOnline.takeIf { it != before.notifyFriendsOnline },
            after.notifyBestFriendsOnly.takeIf { it != before.notifyBestFriendsOnly },
            after.recordEncounters.takeIf { it != before.recordEncounters },
            after.friendRequestsFrom.takeIf { it != before.friendRequestsFrom },
            after.groupAddsFrom.takeIf { it != before.groupAddsFrom },
        )
    }
}

@Serializable
data class FriendNotifyBody(@SerialName("notify_online") val notifyOnline: Boolean)

@Serializable
data class BestFriendBody(@SerialName("best_friend") val bestFriend: Boolean)

@Serializable(with = EncounterContext.Serializer::class)
enum class EncounterContext(val serializedName: String, val label: String) {
    Nearby("nearby", "Nearby"),
    Party("party", "In your party"),
    HostedWorld("hosted_world", "In a hosted world"),
    Unknown("unknown", "Played together");

    internal object Serializer : KSerializer<EncounterContext> by ApiEnumSerializer(
        "EncounterContext",
        EncounterContext.entries,
        Unknown,
        EncounterContext::serializedName,
    )
}

@Serializable(with = EncounterRelationship.Serializer::class)
enum class EncounterRelationship(val serializedName: String) {
    None("none"),
    Friend("friend"),
    RequestSent("request_sent"),
    RequestReceived("request_received");

    internal object Serializer : KSerializer<EncounterRelationship> by ApiEnumSerializer(
        "EncounterRelationship",
        EncounterRelationship.entries,
        None,
        EncounterRelationship::serializedName,
    )
}

@Serializable(with = RelationshipStatus.Serializer::class)
enum class RelationshipStatus(val serializedName: String) {
    Friend("friend"),
    Blocked("blocked"),
    IncomingRequest("incoming_request"),
    OutgoingRequest("outgoing_request"),
    None("none");

    internal object Serializer : KSerializer<RelationshipStatus> by ApiEnumSerializer(
        "RelationshipStatus",
        RelationshipStatus.entries,
        None,
        RelationshipStatus::serializedName,
    )
}

@Serializable
data class Relationship(
    val relationship: RelationshipStatus = RelationshipStatus.None,
    @SerialName("request_id") val requestId: Int? = null,
)

@Serializable
data class RecentPlayer(
    val player: String,
    @SerialName("last_at") val lastAt: String,
    val context: EncounterContext = EncounterContext.Unknown,
    val relationship: EncounterRelationship = EncounterRelationship.None,
    @SerialName("accepts_friend_requests") val acceptsFriendRequests: Boolean = true,
    @SerialName("accepts_group_adds") val acceptsGroupAdds: Boolean = true,
    @SerialName("group_adds_from") val groupAddsFrom: GroupAddsFrom? = null,
)

@Serializable
data class SocialErrorBody(
    val error: String,
    val message: String? = null,
    @SerialName("retry_after") val retryAfter: Long? = null,
    val max: Int? = null,
    @SerialName("window_minutes") val windowMinutes: Long? = null,
    val player: String? = null,
    @SerialName("group_adds_from") val groupAddsFrom: GroupAddsFrom? = null,
)

@Serializable
enum class ReportReason(val label: String) {
    @SerialName("harassment")
    Harassment("Harassment or bullying"),

    @SerialName("hate_speech")
    HateSpeech("Hate speech"),

    @SerialName("spam")
    Spam("Spam or scams"),

    @SerialName("inappropriate_profile")
    InappropriateProfile("Inappropriate name, profile or skin"),

    @SerialName("other")
    Other("Something else"),
}

@Serializable
data class ReportBody(
    @SerialName("target_player") val targetPlayer: String? = null,
    @SerialName("group_id") val groupId: Int? = null,
    @SerialName("message_ids") val messageIds: List<Long> = emptyList(),
    val reason: ReportReason,
    val note: String = "",
)
