package org.polyfrost.polyplus.compat.capes

import com.mojang.authlib.GameProfile
import net.minecraft.resources.Identifier
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.cosmetics.capes.CapeLook
import org.polyfrost.polyplus.client.cosmetics.capes.CapeProvider
import org.polyfrost.polyplus.client.cosmetics.capes.CapeSource
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTarget
import org.polyfrost.polyplus.client.cosmetics.capes.CapeTier
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.compat.Reflect
import org.polyfrost.polyplus.compat.ReflectiveHook
import java.util.UUID
//? if >= 1.21.10 {
import net.minecraft.client.Minecraft
import net.minecraft.core.ClientAsset
//?} elif > 1.8.9 {
/*import net.minecraft.client.Minecraft
*///?}
//? if > 1.8.9 {
import net.minecraft.client.Options
import net.minecraft.client.gui.screens.Screen
import java.lang.reflect.Constructor
//?}

internal object OtherCapeModsSource : CapeSource {
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/OtherCapeMods"))

    override val provider = CapeProvider.OTHER
    override val tier = CapeTier.SHOW_HIDE

    private val capes by lazy { Mods.loaded("capes") }
    private val capeProvider by lazy { Mods.loaded("cape-provider") }

    private interface ModCapes {
        fun handler(playerId: UUID): Any?

        fun texture(handler: Any): Any?

        fun label(handler: Any): String?

        fun request(profile: GameProfile)
    }

    private class Found(val mod: ModCapes, val handler: Any, val texture: Identifier)

    @Volatile
    private var requested: UUID? = null

    private val mod: ModCapes? by lazy {
        when {
            capes -> hook.attempt("Capes changed, so PolyPlus can't show its capes", null) { capesAccess() }
            capeProvider -> hook.attempt("Cape Provider changed, so PolyPlus can't show its capes", null) { capeProviderAccess() }
            else -> null
        }
    }

    override fun available(): Boolean = capes || capeProvider

    //? if > 1.8.9 {
    private val menuHook = ReflectiveHook(LogManager.getLogger("PolyPlus/Capes"))

    private val capesMenu: Constructor<*>? by lazy {
        if (!capes) return@lazy null
        menuHook.attempt("Capes changed, so PolyPlus can't open its cape menu", null) {
            val menu = Reflect.find("me.cael.capes.menu.SelectorMenu") ?: error("Capes has no cape menu")
            menu.getConstructor(Screen::class.java, Options::class.java)
        }
    }

    override val editLabel: String?
        get() = if (capesMenu != null && !menuHook.broken) "Change in Capes" else null

    override suspend fun openEditor(): String? {
        val menu = capesMenu ?: return null
        ClientPlatform.runOnMain {
            val parent = ClientPlatform.currentScreen() ?: return@runOnMain
            menuHook.attempt("Could not open the Capes menu", Unit) {
                ClientPlatform.setScreen(menu.newInstance(parent, Minecraft.getInstance().options) as Screen)
            }
        }
        return null
    }
    //?}

    override fun capeFor(target: CapeTarget): CapeLook {
        if (target.below == provider) return CapeLook.Below
        return find(target.id, target.local)?.let { CapeLook.Texture(it.texture, raw = true) } ?: CapeLook.None
    }

    fun localCape(): Identifier? = find(ClientPlatform.localPlayerUuid(), local = true)?.texture

    fun localLabel(): String? {
        val found = find(ClientPlatform.localPlayerUuid(), local = true) ?: return null
        return hook.attempt("Could not tell where your cape comes from", null) { found.mod.label(found.handler) }
    }

    private fun find(playerId: UUID, local: Boolean): Found? {
        val mod = mod ?: return null
        if (hook.broken) return null
        return hook.attempt("Could not read a cape from another mod", null) {
            val handler = mod.handler(playerId)
            if (handler == null && local && requested != playerId) request(mod, playerId)
            handler?.let { found -> textureId(mod.texture(found))?.let { Found(mod, found, it) } }
        }
    }

    private fun request(mod: ModCapes, playerId: UUID) {
        requested = playerId
        localProfile()?.takeIf { it.id == playerId }?.let(mod::request)
    }

    private fun localProfile(): GameProfile? =
        //? if > 1.8.9 {
        Minecraft.getInstance().gameProfile
        //?} else {
        /*null
        *///?}

    private fun textureId(cape: Any?): Identifier? =
        //? if >= 1.21.10 {
        (cape as? ClientAsset.Texture)?.texturePath()
        //?} else {
        /*cape as? Identifier
        *///?}

    private fun capesAccess(): ModCapes {
        val player = Reflect.find("me.cael.capes.handler.PlayerHandler") ?: error("Capes has no player handler")
        val type = Reflect.find("me.cael.capes.CapeType") ?: error("Capes has no cape types")
        val companion = player.getField("Companion").get(null)
        val instances = companion.javaClass.getMethod("getInstances")
        val load = companion.javaClass.getMethod("onLoadTexture", GameProfile::class.java)
        val hasCape = player.getMethod("getHasCape")
        val cape = player.getMethod("getCape")
        val capeType = player.getMethod("getCapeType")
        val stylized = type.getMethod("getStylized")
        return object : ModCapes {
            override fun handler(playerId: UUID): Any? = (instances.invoke(companion) as Map<*, *>)[playerId]

            override fun texture(handler: Any): Any? = if (hasCape.invoke(handler) as Boolean) cape.invoke(handler) else null

            override fun label(handler: Any): String? {
                val source = capeType.invoke(handler) as? Enum<*> ?: return null
                return source.takeIf { it.name != "MINECRAFT" }?.let { through(stylized.invoke(it) as String, "Capes") }
            }

            override fun request(profile: GameProfile) {
                load.invoke(companion, profile)
            }
        }
    }

    private fun capeProviderAccess(): ModCapes {
        val main = Reflect.find("net.litetex.capes.Capes") ?: error("Cape Provider has no main class")
        val manager = Reflect.find("net.litetex.capes.handler.PlayerCapeHandlerManager") ?: error("Cape Provider has no handler manager")
        val player = Reflect.find("net.litetex.capes.handler.PlayerCapeHandler") ?: error("Cape Provider has no player handler")
        val source = Reflect.find("net.litetex.capes.provider.CapeProvider") ?: error("Cape Provider has no providers")
        val instance = main.getMethod("instance")
        val active = main.getMethod("activeCapeProviders")
        val handlers = main.getMethod("playerCapeHandlerManager")
        val instances = Reflect.declared(manager, "instances")
        val load = manager.getMethod("onLoadTexture", GameProfile::class.java)
        val cape = player.getMethod("getCape")
        val name = source.getMethod("name")
        return object : ModCapes {
            override fun handler(playerId: UUID): Any? {
                val mod = instance.invoke(null) ?: return null
                return (instances.get(handlers.invoke(mod)) as Map<*, *>)[playerId]
            }

            override fun texture(handler: Any): Any? = cape.invoke(handler)

            override fun label(handler: Any): String? {
                val only = instance.invoke(null)?.let { (active.invoke(it) as List<*>).singleOrNull() } ?: return null
                return through(name.invoke(only) as String, "Cape Provider")
            }

            override fun request(profile: GameProfile) {
                instance.invoke(null)?.let { load.invoke(handlers.invoke(it), profile) }
            }
        }
    }

    private fun through(source: String, mod: String): String = "$source cape, through $mod"
}
