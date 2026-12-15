package org.polyfrost.polyplus.client.social

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.PolyPlusClient
import org.polyfrost.polyplus.client.network.http.ProfileApi
import org.polyfrost.polyplus.client.network.http.SocialFailure
import org.polyfrost.polyplus.client.network.http.responses.Profile
import org.polyfrost.polyplus.client.network.http.socialFailure

internal sealed interface ProfileLoad {
    object Loading : ProfileLoad

    class Loaded(val profile: Profile) : ProfileLoad

    object Hidden : ProfileLoad

    object Failed : ProfileLoad
}

internal object ProfilesRepository {
    private val LOGGER = LogManager.getLogger()

    private val _profiles = MutableStateFlow<Map<String, ProfileLoad>>(emptyMap())
    val profiles: StateFlow<Map<String, ProfileLoad>> = _profiles.asStateFlow()

    fun keyOf(player: String): String = player.replace("-", "").lowercase()

    fun load(player: String, force: Boolean = false) {
        val key = keyOf(player)
        val current = _profiles.value[key]
        if (!force && current != null && current != ProfileLoad.Failed) return
        if (current == null || current == ProfileLoad.Failed) _profiles.update { it + (key to ProfileLoad.Loading) }
        PolyPlusClient.SCOPE.launch {
            val result = ProfileApi.profile(player)
            val next = result.fold(
                { ProfileLoad.Loaded(it) },
                { error ->
                    if (SocialFailure.isNotFound(error.socialFailure())) {
                        ProfileLoad.Hidden
                    } else {
                        LOGGER.warn("Failed to load profile for $player", error)
                        ProfileLoad.Failed
                    }
                },
            )
            _profiles.update { it + (key to next) }
        }
    }

    fun forget(player: String) {
        _profiles.update { it - keyOf(player) }
    }
}
