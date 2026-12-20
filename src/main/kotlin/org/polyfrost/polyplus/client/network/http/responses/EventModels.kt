package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.OffsetDateTime

internal object ApiInstantSerializer : KSerializer<Instant> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("ApiInstant", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Instant) = encoder.encodeString(value.toString())

    override fun deserialize(decoder: Decoder): Instant = OffsetDateTime.parse(decoder.decodeString()).toInstant()
}

@Serializable(with = SlotStatus.Serializer::class)
enum class SlotStatus(val serializedName: String) {
    Upcoming("upcoming"),
    Claimable("claimable"),
    Claimed("claimed"),
    Missed("missed"),
    Unknown("unknown");

    internal object Serializer : KSerializer<SlotStatus> by ApiEnumSerializer(
        "SlotStatus",
        SlotStatus.entries,
        Unknown,
        SlotStatus::serializedName,
    )
}

@Serializable(with = RewardType.Serializer::class)
enum class RewardType(val serializedName: String) {
    Cosmetic("cosmetic"),
    Coupon("coupon"),
    External("external"),
    Unknown("unknown");

    internal object Serializer : KSerializer<RewardType> by ApiEnumSerializer(
        "RewardType",
        RewardType.entries,
        Unknown,
        RewardType::serializedName,
    )
}

@Serializable(with = RequirementType.Serializer::class)
enum class RequirementType(val serializedName: String) {
    Playtime("playtime"),
    ChatMessages("chat_messages"),
    Friends("friends"),
    HostWorld("host_world"),
    LinkedAccount("linked_account"),
    Referrals("referrals"),
    TotalReferrals("total_referrals"),
    Unknown("unknown");

    internal object Serializer : KSerializer<RequirementType> by ApiEnumSerializer(
        "RequirementType",
        RequirementType.entries,
        Unknown,
        RequirementType::serializedName,
    )
}

@Serializable
data class PlayerEvent(
    val id: Int,
    val name: String,
    @SerialName("starts_at") @Serializable(with = ApiInstantSerializer::class) val startsAt: Instant,
    @SerialName("ends_at") @Serializable(with = ApiInstantSerializer::class) val endsAt: Instant,
    val slots: List<EventSlot> = emptyList(),
    val slug: String? = null,
)

@Serializable
data class EventSlot(
    val slot: String,
    @SerialName("opens_at") @Serializable(with = ApiInstantSerializer::class) val opensAt: Instant,
    @SerialName("closes_at") @Serializable(with = ApiInstantSerializer::class) val closesAt: Instant,
    val status: SlotStatus = SlotStatus.Unknown,
    val reward: EventReward? = null,
    val granted: EventGrant? = null,
    val requirements: List<RequirementProgress> = emptyList(),
) {
    val requirementsMet: Boolean get() = requirements.all { it.met }
}

@Serializable
data class EventReward(
    val type: RewardType = RewardType.Unknown,
    @SerialName("cosmetic_id") val cosmeticId: Int? = null,
    val name: String? = null,
    val message: String? = null,
    @SerialName("preview_url") val previewUrl: String? = null,
    @SerialName("percent_off") val percentOff: Int? = null,
    @SerialName("amount_off_minor") val amountOffMinor: Long? = null,
    val currency: String? = null,
    @SerialName("valid_days") val validDays: Int? = null,
)

@Serializable
data class EventGrant(
    val type: RewardType = RewardType.Unknown,
    @SerialName("cosmetic_ids") val cosmeticIds: List<Int> = emptyList(),
    @SerialName("emote_ids") val emoteIds: List<Int> = emptyList(),
    val code: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    val name: String? = null,
    val message: String? = null,
    @SerialName("preview_url") val previewUrl: String? = null,
)

@Serializable
data class RedeemGiftCodeRequest(val code: String)

@Serializable
data class RequirementProgress(
    val type: RequirementType = RequirementType.Unknown,
    val target: Long = 0,
    val current: Long? = null,
    val met: Boolean = false,
    val provider: String? = null,
)
