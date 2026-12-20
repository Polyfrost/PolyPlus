package org.polyfrost.polyplus.client.apollo

import org.polyfrost.polyplus.server.apollo.ApolloFeatures
import org.polyfrost.polyplus.server.apollo.Hologram
import org.polyfrost.polyplus.server.apollo.Team
import java.util.concurrent.ConcurrentHashMap

/** What the server sent for Apollo holograms and team markers; [ApolloOverlayRenderer] draws it on the HUD. */
object ApolloOverlay {
    private const val MAX_HOLOGRAMS = 256

    private val holograms = ConcurrentHashMap<String, Hologram.Display>()

    @Volatile
    private var team: List<Team.Member> = emptyList()

    fun initialize() {
        ApolloFeatures.on<Hologram.Display> {
            if (holograms.size >= MAX_HOLOGRAMS && !holograms.containsKey(it.id)) return@on
            holograms[it.id] = it
        }
        ApolloFeatures.on<Hologram.Remove> { holograms.remove(it.id) }
        ApolloFeatures.on<Hologram.Reset> { holograms.clear() }
        ApolloFeatures.on<Team.Update> { team = it.members }
        ApolloFeatures.on<Team.Reset> { team = emptyList() }
        ApolloFeatures.onReset {
            holograms.clear()
            team = emptyList()
        }
    }

    fun hologramCount() = holograms.size

    fun teamSize() = team.size

    fun holograms(): Collection<Hologram.Display> = holograms.values

    fun team(): List<Team.Member> = team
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
