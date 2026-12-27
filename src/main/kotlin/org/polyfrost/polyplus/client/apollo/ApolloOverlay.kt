package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.ApolloLocation
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Team
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** What the server sent for Apollo holograms and team markers; [ApolloWorldRenderer] draws it in the world like Lunar. */
object ApolloOverlay {
    private const val MAX_HOLOGRAMS = 256

    private val holograms = ConcurrentHashMap<String, Hologram.Display>()

    @Volatile
    private var team: List<Team.Member> = emptyList()

    /** Where a member out of sight was at the last two updates, so the marker glides between them like Lunar's. */
    private class Track(val from: ApolloLocation, val to: ApolloLocation, val at: Long, val interval: Long)

    private val tracks = ConcurrentHashMap<UUID, Track>()

    /** World units per text pixel for hologram lines. */
    const val HOLOGRAM_SCALE = 1.6f / 60f

    fun initialize() {
        ApolloFeatures.on<Hologram.Display> {
            if (holograms.size >= MAX_HOLOGRAMS && !holograms.containsKey(it.id)) return@on
            holograms[it.id] = it
        }
        ApolloFeatures.on<Hologram.Remove> { holograms.remove(it.id) }
        ApolloFeatures.on<Hologram.Reset> { holograms.clear() }
        ApolloFeatures.on<Team.Update> { updateTeam(it.members, System.currentTimeMillis()) }
        ApolloFeatures.on<Team.Reset> { updateTeam(emptyList(), 0) }
        ApolloFeatures.onReset {
            holograms.clear()
            updateTeam(emptyList(), 0)
        }
    }

    fun hologramCount() = holograms.size

    fun teamSize() = team.size

    fun holograms(): Collection<Hologram.Display> = holograms.values

    fun team(): List<Team.Member> = team

    internal fun updateTeam(members: List<Team.Member>, now: Long) {
        val next = HashMap<UUID, Track>()
        for (member in members) {
            val location = member.location ?: continue
            val last = tracks[member.player]
            next[member.player] = Track(last?.to ?: location, location, now, if (last == null) 0 else now - last.at)
        }
        tracks.clear()
        tracks.putAll(next)
        // like Lunar Client, an update that leaves out a member's name or colour keeps the last one
        val last = team.associateBy { it.player }
        team = members.map { member ->
            val previous = last[member.player] ?: return@map member
            member.copy(nameJson = member.nameJson ?: previous.nameJson, markerArgb = member.markerArgb ?: previous.markerArgb)
        }
    }

    /** A member's position at [now], part way from the previous update to the last one over the time between them. */
    fun memberLocation(player: UUID, now: Long): ApolloLocation? {
        val track = tracks[player] ?: return null
        val progress = if (track.interval <= 0) 1.0 else ((now - track.at).toDouble() / track.interval).coerceIn(0.0, 1.0)
        val from = track.from
        val to = track.to
        return ApolloLocation(
            to.world,
            from.x + (to.x - from.x) * progress,
            from.y + (to.y - from.y) * progress,
            from.z + (to.z - from.z) * progress,
        )
    }

    /** Hologram line [index] of [count], in blocks above the spot: the last line 1 up, earlier ones 0.25 apart above it. */
    fun hologramLineY(index: Int, count: Int): Double = 1.0 + (count - 1 - index) * 0.25

    /**
     * World units per pixel for a team marker [distance] blocks away: Lunar's (1 + min(d, 128) * 0.15) / 60, kept the
     * same size on screen past 128 blocks.
     */
    fun teamScale(distance: Double): Float =
        ((1.0 + minOf(distance, 128.0) * 0.15) / 60.0 * maxOf(1.0, distance / 128.0)).toFloat()
}

/**
 * The server's name for the world the player is in, from Apollo's UpdatePlayerWorldMessage. Apollo names worlds the
 * server's way; the client can't map that to a dimension, so world-bound things match against this name.
 */
object ApolloWorld {
    @Volatile
    @JvmStatic
    var current: String = ""

    /** True when something sent for [world] belongs in the current world (or either name is unknown). */
    fun matches(world: String) = world.isEmpty() || current.isEmpty() || world == current
}
