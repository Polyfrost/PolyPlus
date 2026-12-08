package org.polyfrost.polyplus.client.lobby

enum class LobbyEffects(private val label: String) {
    AUTO("Auto"),
    FULL("Full"),
    REDUCED("Reduced"),
    OFF("Off");

    override fun toString(): String = label
}
