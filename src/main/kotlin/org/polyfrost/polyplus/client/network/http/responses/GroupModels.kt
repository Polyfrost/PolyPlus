package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

@Serializable(with = GroupKind.Serializer::class)
enum class GroupKind(val serializedName: String) {
    Dm("dm"),
    Group("group"),
    Party("party"),
    Unknown("unknown");

    internal object Serializer : KSerializer<GroupKind> by ApiEnumSerializer(
        "GroupKind",
        GroupKind.entries,
        Unknown,
        GroupKind::serializedName,
    )
}

@Serializable
data class GroupLastMessage(
    val content: String,
    val sender: String,
    @SerialName("sent_at") val sentAt: String,
)

@Serializable
data class GroupSummary(
    val id: Int,
    val kind: GroupKind,
    val name: String? = null,
    val members: List<String> = emptyList(),
    @SerialName("last_message") val lastMessage: GroupLastMessage? = null,
    val unread: Boolean = false,
    @SerialName("unread_count") val unreadCount: Int? = null,
    val special: Boolean = false,
    val owner: String? = null,
    @SerialName("peer_unavailable") val peerUnavailable: Boolean = false,
    @SerialName("added_by") val addedBy: String? = null,
    @SerialName("muted_until") val mutedUntil: String? = null,
) {
    val hasUnread: Boolean get() = unreadCount?.let { it > 0 } ?: unread

    val mutedUntilInstant: Instant? get() = mutedUntil?.let { runCatching { Instant.parse(it) }.getOrNull() }

    val muted: Boolean get() = mutedUntilInstant?.isAfter(Instant.now()) == true

    val mutedForever: Boolean get() = mutedUntilInstant?.let { !it.isBefore(MUTED_FOREVER) } == true

    val lightsDots: Boolean get() = hasUnread && !muted

    companion object {
        val MUTED_FOREVER: Instant = Instant.parse("9999-12-31T23:59:59Z")
    }
}

@Serializable
data class GroupMessageSessionInvite(
    val id: Int,
    @SerialName("session_id") val sessionId: String,
    val status: String,
)

@Serializable
data class GroupMessage(
    val id: Long,
    val sender: String,
    val content: String = "",
    @SerialName("sent_at") val sentAt: String,
    @SerialName("edited_at") val editedAt: String? = null,
    @SerialName("session_invite") val sessionInvite: GroupMessageSessionInvite? = null,
    @SerialName("deleted_at") val deletedAt: String? = null,
    @SerialName("deleted_by") val deletedBy: MessageDeletedBy? = null,
    @SerialName("sent_by_staff") val sentByStaff: Boolean = false,
) {
    val deleted: Boolean
        get() = deletedAt != null || deletedBy != null
}

const val DEFAULT_EDIT_WINDOW_SECS = 900L

@Serializable
data class GroupHistory(
    val messages: List<GroupMessage> = emptyList(),
    @SerialName("edit_window_secs") val editWindowSecs: Long = DEFAULT_EDIT_WINDOW_SECS,
)

@Serializable(with = MessageDeletedBy.Serializer::class)
enum class MessageDeletedBy(val serializedName: String, val tombstone: String) {
    Sender("sender", "Message deleted"),
    Owner("owner", "Deleted by the group owner"),
    PartyLeader("party_leader", "Deleted by the party leader"),
    Staff("staff", "Removed by Polyfrost staff");

    internal object Serializer : KSerializer<MessageDeletedBy> by ApiEnumSerializer(
        "MessageDeletedBy",
        MessageDeletedBy.entries,
        Sender,
        MessageDeletedBy::serializedName,
    )
}

@Serializable
data class CreateGroupRequest(
    val name: String,
    val members: List<String> = emptyList(),
)

@Serializable
data class SendGroupMessageRequest(
    val content: String,
    @SerialName("idempotency_key") val idempotencyKey: String? = null,
)

@Serializable
data class EditGroupMessageRequest(
    val content: String,
)

@Serializable
data class MarkReadRequest(
    @SerialName("up_to_message_id") val upToMessageId: Long,
)

@Serializable
data class GroupUnread(
    @SerialName("group_id") val groupId: Int,
    val unread: Int = 0,
    val total: Int = 0,
    @SerialName("unmuted_total") val unmutedTotal: Int = 0,
)

@Serializable
data class RefusedGroupAdd(
    val player: String,
    @SerialName("group_adds_from") val groupAddsFrom: GroupAddsFrom = GroupAddsFrom.Friends,
    val message: String = "",
)

@Serializable
data class CreatedGroupRefusals(
    val refused: List<RefusedGroupAdd> = emptyList(),
)

@Serializable
data class GroupOwnerRequest(
    val player: String,
)

@Serializable(with = MuteDuration.Serializer::class)
enum class MuteDuration(val serializedName: String, val label: String) {
    OneHour("1h", "For 1 hour"),
    EightHours("8h", "For 8 hours"),
    Forever("forever", "Until I turn it back on");

    internal object Serializer : KSerializer<MuteDuration> by ApiEnumSerializer(
        "MuteDuration",
        MuteDuration.entries,
        Forever,
        MuteDuration::serializedName,
    )
}

@Serializable
data class GroupMuteRequest(
    val duration: MuteDuration,
)

@Serializable
data class GroupMuteState(
    @SerialName("group_id") val groupId: Int,
    @SerialName("muted_until") val mutedUntil: String? = null,
)
