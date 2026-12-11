package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

@Serializable
data class SupportTicketSummary(
    val id: String,
    val number: Long,
    val subject: String = "",
    val category: String? = null,
    val status: String,
    val resolution: String? = null,
    @SerialName("resolution_label") val resolutionLabel: String? = null,
    val slot: Int? = null,
    val source: String = "ingame",
    val unread: Long = 0,
    val rating: Int? = null,
    @SerialName("previous_ticket_id") val previousTicketId: String? = null,
    val solving: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("resolved_at") val resolvedAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("project_ids") val projectIds: List<String> = emptyList(),
    @SerialName("escalated_at") val escalatedAt: String? = null,
)

@Serializable
data class SupportTicketView(
    val id: String,
    val number: Long,
    val subject: String = "",
    val category: String? = null,
    val status: String,
    val resolution: String? = null,
    @SerialName("resolution_label") val resolutionLabel: String? = null,
    val slot: Int? = null,
    val source: String = "ingame",
    val unread: Long = 0,
    val rating: Int? = null,
    @SerialName("previous_ticket_id") val previousTicketId: String? = null,
    val solving: Boolean = false,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("resolved_at") val resolvedAt: String? = null,
    @SerialName("closed_at") val closedAt: String? = null,
    @SerialName("project_ids") val projectIds: List<String> = emptyList(),
    @SerialName("escalated_at") val escalatedAt: String? = null,
    val issues: List<SupportIssue> = emptyList(),
    val messages: List<SupportMessage> = emptyList(),
    @SerialName("has_more") val hasMore: Boolean = false,
) {
    fun summary(): SupportTicketSummary = SupportTicketSummary(
        id, number, subject, category, status, resolution, resolutionLabel, slot, source, unread, rating,
        previousTicketId, solving, createdAt, updatedAt, resolvedAt, closedAt, projectIds, escalatedAt,
    )
}

@Serializable
data class SupportIssue(
    val id: String = "",
    val repo: String = "",
    val number: Long? = null,
    val url: String? = null,
    val title: String = "",
    val state: String = "open",
    val progress: String? = null,
    @SerialName("fix_version") val fixVersion: String? = null,
    @SerialName("fixed_in_version") val fixedInVersion: String? = null,
    @SerialName("fixed_mod_id") val fixedModId: String? = null,
    @SerialName("message_id") val messageId: Long? = null,
)

@Serializable
data class SupportArticleRef(
    val id: String = "",
    val title: String = "",
    val category: String? = null,
    val url: String? = null,
)

@Serializable
data class SupportTicketPage(val items: List<SupportTicketSummary> = emptyList(), val next: String? = null)

@Serializable
data class SupportAttachment(
    val id: String,
    val kind: String = "file",
    @SerialName("file_name") val fileName: String = "",
    @SerialName("content_type") val contentType: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    val gone: Boolean = false,
)

@Serializable
data class SupportMessage(
    val id: Long,
    @SerialName("ticket_id") val ticketId: String,
    @SerialName("author_kind") val authorKind: String,
    @SerialName("author_name") val authorName: String? = null,
    val channel: String = "ingame",
    val content: String? = null,
    val deleted: Boolean = false,
    @SerialName("edited_at") val editedAt: String? = null,
    val attachments: List<SupportAttachment> = emptyList(),
    @SerialName("idempotency_key") val idempotencyKey: String? = null,
    @SerialName("merged_into_id") val mergedIntoId: String? = null,
    val article: SupportArticleRef? = null,
    @SerialName("created_at") val createdAt: String = "",
) {
    val fromContact: Boolean get() = authorKind == "contact"
    val fromTeam: Boolean get() = authorKind == "staff" || authorKind == "agent" || authorKind == "auto"
    val system: Boolean get() = authorKind == "system"
}

@Serializable
data class SupportPostedMessage(
    val message: SupportMessage,
    @SerialName("follow_up") val followUp: SupportTicketView? = null,
)

@Serializable
data class SupportQueued(val queued: Boolean = true, @SerialName("queue_id") val queueId: Long)

@Serializable
data class SupportIncidentChoice(@SerialName("incident_id") val incidentId: String, val mine: Boolean)

@Serializable
data class SupportCreateTicketRequest(
    val category: String,
    val content: String,
    @SerialName("attachment_ids") val attachmentIds: List<String>,
    @SerialName("client_info") val clientInfo: JsonObject,
    @SerialName("project_id") val projectId: String? = null,
    val language: String,
    @SerialName("incident_choice") val incidentChoice: SupportIncidentChoice? = null,
    @SerialName("idempotency_key") val idempotencyKey: String,
)

@Serializable
data class SupportPostMessageRequest(
    val content: String,
    @SerialName("attachment_ids") val attachmentIds: List<String>,
    @SerialName("idempotency_key") val idempotencyKey: String,
)

@Serializable
data class SupportContentRequest(val content: String)

@Serializable
data class SupportSolveRequest(@SerialName("self_resolved") val selfResolved: Boolean)

@Serializable
data class SupportRatingRequest(val up: Boolean)

@Serializable
data class SupportOpenInRequest(val client: String)

@Serializable
data class SupportCodeRequest(val code: String)

@Serializable
data class SupportUrl(val url: String)

@Serializable
data class SupportProject(
    val id: String,
    val slug: String = "",
    val name: String,
    @SerialName("mod_ids") val modIds: List<String> = emptyList(),
)

@Serializable
data class SupportLimit(val used: Long = 0, val max: Long = 0, @SerialName("resets_at") val resetsAt: String? = null)

@Serializable
data class SupportSettings(
    @SerialName("launcher_notifications") val launcherNotifications: Boolean = true,
    @SerialName("discord_bot_url") val discordBotUrl: String? = null,
)

@Serializable
data class SupportLimits(
    @SerialName("open_tickets") val openTickets: SupportLimit = SupportLimit(),
    @SerialName("new_tickets_per_day") val newTicketsPerDay: SupportLimit = SupportLimit(),
    @SerialName("cooldown_until") val cooldownUntil: String? = null,
    @SerialName("messages_per_minute") val messagesPerMinute: SupportLimit = SupportLimit(),
    @SerialName("messages_per_hour") val messagesPerHour: SupportLimit = SupportLimit(),
    val queued: SupportLimit = SupportLimit(),
    @SerialName("max_message_chars") val maxMessageChars: Int = DEFAULT_MAX_CHARS,
    @SerialName("attachments_per_message") val attachmentsPerMessage: Int = DEFAULT_FILES,
    @SerialName("max_file_bytes") val maxFileBytes: Long = DEFAULT_FILE_BYTES,
    @SerialName("daily_ticket_bytes") val dailyTicketBytes: Long = 0,
    val blocked: Boolean = false,
    @SerialName("blocked_until") val blockedUntil: String? = null,
    @SerialName("privacy_contact") val privacyContact: String? = null,
) {
    companion object {
        const val DEFAULT_MAX_CHARS = 4000
        const val DEFAULT_FILES = 5
        const val DEFAULT_FILE_BYTES = 8L * 1024 * 1024
    }
}

@Serializable
data class SupportArticle(
    val id: String = "",
    val title: String,
    val path: String = "",
    val category: String? = null,
    val url: String? = null,
    @SerialName("read_minutes") val readMinutes: Int? = null,
)

@Serializable
data class SupportArticles(val articles: List<SupportArticle> = emptyList())

@Serializable
data class SupportRedactionRule(val id: String, val pattern: String, val replacement: String)

@Serializable
data class SupportRedactionRules(val version: String, val rules: List<SupportRedactionRule> = emptyList())

@Serializable
data class SupportUploadRequest(
    val kind: String,
    @SerialName("file_name") val fileName: String,
    @SerialName("content_type") val contentType: String,
    @SerialName("size_bytes") val sizeBytes: Long,
    @SerialName("redaction_version") val redactionVersion: String?,
)

@Serializable
data class SupportUpload(val id: String, @SerialName("upload_url") val uploadUrl: String, val headers: Map<String, String> = emptyMap())

@Serializable
data class SupportLinkNotice(
    val kind: String,
    @SerialName("discord_name") val discordName: String,
    val text: String? = null,
    @SerialName("discord_avatar") val discordAvatar: String? = null,
    val at: String = "",
    @SerialName("not_me_url") val notMeUrl: String? = null,
)

@Serializable
data class SupportRequest(
    val id: String,
    @SerialName("ticket_id") val ticketId: String = "",
    @SerialName("ticket_number") val ticketNumber: Long? = null,
    val kind: String,
    val status: String = "open",
    @SerialName("spark_url") val sparkUrl: String? = null,
    @SerialName("message_id") val messageId: Long? = null,
    @SerialName("created_at") val createdAt: String = "",
)

@Serializable
data class SupportFulfilled(val request: SupportRequest, val message: SupportMessage? = null)

@Serializable
data class SupportFulfilRequest(
    @SerialName("attachment_ids") val attachmentIds: List<String> = emptyList(),
    @SerialName("spark_url") val sparkUrl: String? = null,
    @SerialName("client_info") val clientInfo: JsonObject? = null,
)

@Serializable
data class SupportTestBuild(
    val id: String,
    val label: String = "",
    val project: JsonElement? = null,
    @SerialName("file_name") val fileName: String = "",
    val sha256: String = "",
    @SerialName("size_bytes") val sizeBytes: Long = 0,
    val bad: Boolean = false,
    @SerialName("bad_reason") val badReason: String? = null,
    @SerialName("released_at") val releasedAt: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("page_url") val pageUrl: String? = null,
    @SerialName("uploaded_by_name") val uploadedByName: String? = null,
    @SerialName("target_version") val targetVersion: String? = null,
    val outcome: String? = null,
    @SerialName("asks_outcome") val asksOutcome: Boolean = false,
    @SerialName("sent_at") val sentAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("follow_up_ticket_id") val followUpTicketId: String? = null,
) {
    val projectName: String?
        get() = when (val value = project) {
            is JsonPrimitive -> value.contentOrNull
            is JsonObject -> (value["name"] as? JsonPrimitive)?.contentOrNull
            else -> null
        }
}

@Serializable
data class SupportIncident(
    val id: String,
    val title: String,
    @SerialName("public_message") val publicMessage: String? = null,
    val message: String? = null,
    @SerialName("status_url") val statusUrl: String? = null,
) {
    val text: String? get() = publicMessage ?: message
}

@Serializable
data class SupportKnownIncident(
    val id: String,
    val title: String,
    @SerialName("public_message") val publicMessage: String? = null,
    val project: String? = null,
    @SerialName("project_id") val projectId: String? = null,
    @SerialName("status_url") val statusUrl: String? = null,
    val outage: Boolean = false,
    @SerialName("affects_you") val affectsYou: Boolean = false,
)

@Serializable
data class SupportOutcomeRequest(val outcome: String)

@Serializable
data class SupportErrorBody(
    val error: String,
    val message: String? = null,
    @SerialName("retry_after") val retryAfter: Long? = null,
)
