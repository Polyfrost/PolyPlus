package org.polyfrost.polyplus.client.network.http.responses

import kotlinx.serialization.Serializable

@Serializable
data class MclogsUpload(
    val success: Boolean,
    val id: String? = null,
    val url: String? = null,
    val error: String? = null,
)
