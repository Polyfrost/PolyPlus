package org.polyfrost.polyplus.client.cosmetics.capes

enum class CapeProvider(val id: String, val displayName: String) {
    POLYPLUS("polyplus", "PolyPlus"),
    MOJANG("mojang", "Minecraft"),
    OPTIFINE("optifine", "OptiFine"),
    MINECRAFT_CAPES("minecraftcapes", "MinecraftCapes"),
    COSMETICA("cosmetica", "Cosmetica"),
    WYNNTILS("wynntils", "Wynntils"),
    OTHER("other", "Other cape mods");

    companion object {
        fun of(id: String?): CapeProvider? = entries.firstOrNull { it.id == id }
    }
}

enum class CapeTier { MANAGE, SHOW_HIDE, VIEW_ONLY }

data class CapeChoice(val provider: CapeProvider, val id: String?)
