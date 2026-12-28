package org.polyfrost.polyplus.client.nameplate.render

//? if = 1.8.9 {
/*import dev.rdh.cera.api.render.shaders.ShaderPack
import net.fabricmc.loader.api.FabricLoader

object LegacyCeraShaders {
    private val available = FabricLoader.getInstance().isModLoaded("cera") &&
        runCatching {
            Class.forName("dev.rdh.cera.api.render.shaders.ShaderPack", false, LegacyCeraShaders::class.java.classLoader)
        }.isSuccess

    @JvmStatic
    fun managed(): Boolean = available && ShaderPack.isActive()

    @JvmStatic
    fun shadowPass(): Boolean = available && ShaderPack.isShadowPass()

    @JvmStatic
    fun bindWhite() {
        if (available) ShaderPack.bindWhiteTexture()
    }
}
*///?}
