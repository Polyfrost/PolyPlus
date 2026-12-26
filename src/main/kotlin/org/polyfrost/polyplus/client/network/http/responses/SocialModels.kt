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
    Unknown("unknown");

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
data class LinkedAccountInfo(
    val provider: String,
    @SerialName("provider_user_id") val providerUserId: String,
    val username: String? = null,
    @SerialName("linked_at") val linkedAt: String,
)

@Serializable
data class StartLinkResponse(val url: String, val state: String? = null)

@Serializable
data class Friend(
    val player: String,
    val kind: RelationshipKind,
    val since: String,
    val online: Boolean = false,
    val status: PlayerStatus = PlayerStatus.Unknown,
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
