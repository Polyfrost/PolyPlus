package org.polyfrost.polyplus.client.nameplate.render

//? if = 1.8.9 {
/*import dev.rdh.cera.api.render.shaders.ShaderPack
import dev.rdh.cera.ext.CeraMinecraftExtension
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import net.minecraft.entity.Entity

object LegacyCeraShaders {
    private val available = FabricLoader.getInstance().isModLoaded("cera") &&
        runCatching {
            Class.forName("dev.rdh.cera.api.render.shaders.ShaderPack", false, LegacyCeraShaders::class.java.classLoader)
        }.isSuccess

    @JvmStatic
    fun managed(): Boolean = available && ShaderPack.isActive()

    @JvmStatic
    fun shadowPass(): Boolean = available && ShaderPack.isShadowPass()

    // reflection: the pack api has no call for this, and the engine's superclass sits in a jar nested in Cera that Kotlin can't see
    private val entityHook by lazy {
        runCatching {
            val engine = CeraMinecraftExtension::class.java.getMethod("cera\$getShaderEngine")
            engine to engine.returnType.getMethod("nextEntity", Entity::class.java)
        }.getOrNull()
    }

    fun nextEntity(entity: Entity) {
        if (!managed()) return
        val (engine, next) = entityHook ?: return
        runCatching { next.invoke(engine.invoke(Minecraft.getInstance()), entity) }
    }

    @JvmStatic
    fun bindWhite() {
        if (available) ShaderPack.bindWhiteTexture()
    }
}
*///?}
