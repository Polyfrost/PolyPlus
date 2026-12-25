package org.polyfrost.polyplus.compat

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.world.level.Level
import org.apache.logging.log4j.LogManager
import java.lang.reflect.Constructor
import java.lang.reflect.Method

// Cera only applies resource pack lightmaps while a player exists, which the lobby never has
object CeraCompat {
    const val SHADER_PACKS_BUTTON_ID = 0x504C5555
    private const val SHADER_PACKS_SCREEN = "dev.rdh.cera.modules.shaders.ShaderPacksScreen"

    private val logger = LogManager.getLogger("PolyPlus/CeraCompat")
    private val hook = ReflectiveHook(logger)

    private val shaderPacks: Constructor<*>? by lazy {
        if (!Mods.cera) return@lazy null
        Reflect.find(SHADER_PACKS_SCREEN)?.let { runCatching { it.getConstructor(Screen::class.java) }.getOrNull() }
    }

    @JvmStatic
    fun hasShaderPacks(): Boolean = shaderPacks != null

    @JvmStatic
    fun shaderPacksScreen(parent: Screen?): Screen? {
        val constructor = shaderPacks ?: return null
        return runCatching { constructor.newInstance(parent) as? Screen }
            .onFailure { logger.warn("Could not open Cera's shader packs", it) }
            .getOrNull()
    }

    private val lightMaps: Pair<Method, Method>? by lazy {
        if (!Mods.cera) return@lazy null
        hook.attempt("Cera has no lightmap hook; the lobby will ignore resource pack lightmaps", null) {
            val getter = Minecraft::class.java.getMethod("cera\$getLightMaps")
            getter to getter.returnType.getMethod(
                "apply", IntArray::class.java, Level::class.java, Float::class.java, Float::class.java, Boolean::class.java, Float::class.java,
            )
        }
    }

    @JvmStatic
    fun applyLightmap(level: Level, pixels: IntArray, flicker: Float, tickDelta: Float, gamma: Float) {
        val (getter, apply) = lightMaps ?: return
        if (hook.broken) return
        val nightVision = false
        hook.attempt("Could not apply Cera's lightmap to the lobby", Unit) {
            apply.invoke(getter.invoke(Minecraft.getInstance()), pixels, level, flicker, tickDelta, nightVision, gamma)
        }
    }
}
*///?}
