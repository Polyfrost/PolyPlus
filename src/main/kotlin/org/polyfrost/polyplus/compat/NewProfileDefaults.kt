package org.polyfrost.polyplus.compat

import org.polyfrost.oneconfig.api.config.v1.ConfigManager

/** A new OneConfig profile starts from each mod's own defaults, so ours have to be put on top. */
object NewProfileDefaults : ConfigManager.ProfileChangeListener {

    fun initialize() = ConfigManager.addProfileChangeListener(this)

    override fun onProfileChanged(newProfile: String) = Unit

    // OneConfig saves every config right after this
    override fun onProfileCreated(profile: String) {
        val defaults = ModConfigDefaults.DEFAULTS.filter { it.perProfile }
        val root = ConfigManager.profileDir("")
        if (defaults.any { ModConfigDefaults.playerTurnedBackOn(root.resolve(it.file), it) }) return
        val trees = ConfigManager.active().trees().associateBy { it.id }
        defaults.forEach { default ->
            trees[default.file]?.getProp(*default.key.split('.').toTypedArray())?.setAs(default.value)
        }
    }

}
