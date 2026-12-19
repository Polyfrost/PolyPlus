package org.polyfrost.polyplus.client.ping

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.polyfrost.polyplus.client.PolyPlusPartyConfig
import org.polyfrost.polyplus.compat.replay.KeyframeChannel

internal object PingReplay {
    private const val CHANNEL = "polyplus:pings"
    private val JSON = Json { ignoreUnknownKeys = true }

    @Serializable
    private class Recorded(
        val id: String,
        val from: String,
        val own: Boolean,
        val kind: PingKind,
        val dimension: String,
        val x: Double,
        val y: Double,
        val z: Double,
        val target: PingTarget? = null,
        val label: String? = null,
        val age: Long,
        val replies: List<RecordedReply> = emptyList(),
    )

    @Serializable
    private class RecordedReply(val from: String, val reply: PingReply)

    private var replayedValue: String? = null
    private var replayed: List<Ping> = emptyList()

    val active: Boolean get() = KeyframeChannel.replaying

    fun register() = KeyframeChannel.register(CHANNEL, ::sample)

    fun now(): Long = if (active) KeyframeChannel.nanos()?.div(1_000_000L) ?: System.currentTimeMillis() else System.currentTimeMillis()

    private fun sample(): String? {
        if (!PolyPlusPartyConfig.pingsEnabled) return null
        val pings = PartyPings.pings.value.let { all -> if (PolyPlusPartyConfig.pingsShowOthers) all else all.filter { it.own } }
        if (pings.isEmpty()) return null
        val now = System.currentTimeMillis()
        return JSON.encodeToString(pings.map {
            Recorded(
                it.id, it.from, it.own, it.kind, it.dimension, it.x, it.y, it.z, it.target, it.label,
                now - (it.expiresAt - PartyPings.LIFETIME_MS),
                it.replies.map { reply -> RecordedReply(reply.from, reply.reply) },
            )
        })
    }

    fun pings(): List<Ping> {
        val value = KeyframeChannel.replayed(CHANNEL)
        if (value == replayedValue) return replayed
        replayedValue = value
        val now = now()
        replayed = value?.let { runCatching { JSON.decodeFromString<List<Recorded>>(it) }.getOrNull() }.orEmpty().map {
            val start = now - it.age
            Ping(
                it.id, it.from, it.own, it.kind, it.dimension, it.x, it.y, it.z, it.target, it.label,
                start, start + PartyPings.LIFETIME_MS,
                it.replies.map { reply -> PingResponse(reply.from, reply.reply, start) },
            )
        }
        return replayed
    }
}
