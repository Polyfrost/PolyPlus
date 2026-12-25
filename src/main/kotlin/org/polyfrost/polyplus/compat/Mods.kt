package org.polyfrost.polyplus.compat

import net.fabricmc.loader.api.FabricLoader

object Mods {
    val cera: Boolean by lazy { loaded("cera") }
    val chatting: Boolean by lazy { loaded("chatting") }
    val distantHorizons: Boolean by lazy { loaded("distanthorizons") }
    val emotecraft: Boolean by lazy { loaded("emotecraft") }
    val entityModelFeatures: Boolean by lazy { loaded("entity_model_features") }
    val evergreenHud: Boolean by lazy { loaded("evergreenhud") }
    val exploitPreventer: Boolean by lazy { loaded("exploitpreventer") }
    val flashback: Boolean by lazy { loaded("flashback") }
    val genderMod: Boolean by lazy { loaded("female_gender_mod") || loaded("wildfire_gender") || loaded("feminine_gender_mod") }
    val guiSlider: Boolean by lazy { loaded("gui_slider") }
    val iris: Boolean by lazy { loaded("iris") }
    val keyframe: Boolean by lazy { loaded("keyframe") }
    val litematica: Boolean by lazy { loaded("litematica") }
    val notEnoughAnimations: Boolean by lazy { loaded("notenoughanimations") }
    val nuit: Boolean by lazy { loaded("nuit") }
    val overflowAnimations: Boolean by lazy { loaded("overflowanimations") }
    val replayMod: Boolean by lazy { loaded("replaymod") }
    val skyboxify: Boolean by lazy { loaded("skyboxify") }
    val soundTweaks: Boolean by lazy { loaded("soundtweaks") }
    val smoothLoadingScreen: Boolean by lazy { loaded("smoothloadingscreen") }
    val vulkanMod: Boolean by lazy { loaded("vulkanmod") }
    val wwaypoints: Boolean by lazy { loaded("wwaypoints") }

    fun loaded(id: String): Boolean = runCatching { FabricLoader.getInstance().isModLoaded(id) }.getOrDefault(false)
}
