package org.polyfrost.polyplus.compat

import net.minecraft.client.Minecraft
import org.apache.logging.log4j.LogManager
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.polyplus.client.lobby.LobbyAvatar
import org.polyfrost.polyplus.client.lobby.LobbyScene
import java.lang.ref.WeakReference
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.util.Collections
import java.util.UUID
import java.util.WeakHashMap

object GenderModCompat {
    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/GenderModCompat"))
    private val loaded: MutableSet<Any> = Collections.newSetFromMap(WeakHashMap())
    private var adopted = WeakReference<Any>(null)

    private val api: Api? by lazy {
        hook.attempt("Couldn't hook the gender mod; lobby players won't show its settings", null) { resolve() }
    }

    fun tick(avatars: List<LobbyAvatar>) {
        if (!Mods.genderMod || hook.broken) return
        val api = api ?: return
        hook.attempt("Couldn't load gender mod settings for lobby players", Unit) {
            for (avatar in avatars) api.tick(avatar)
        }
    }

    fun initialize() {
        if (Mods.genderMod) eventHandler { _: TickEvent.End -> adopt() }.register()
    }

    private fun adopt() {
        val mc = Minecraft.getInstance()
        val player = mc.player ?: return
        //? if > 1.8.9 {
        if (adopted.get() === player || LobbyScene.isSceneLevel(mc.level)) return
        //?} else {
        /*if (adopted.get() === player || LobbyScene.isSceneLevel(mc.world)) return
        *///?}
        adopted = WeakReference(player)
        if (hook.broken) return
        val players = api as? Players ?: return
        hook.attempt("Couldn't hand gender mod settings back to the game", Unit) { players.adopt(player.uuid) }
    }

    private fun loadOnce(holder: Any, load: Method) {
        if (loaded.add(holder)) load.invoke(null, holder, true, true)
    }

    private interface Api {
        fun tick(avatar: LobbyAvatar)
    }

    private class Players(
        private val players: Method,
        private val getOrCreate: Method,
        private val get: Method,
        private val invalidate: Method,
        private val uuid: Field,
    ) : Api {
        override fun tick(avatar: LobbyAvatar) {
            getOrCreate.invoke(players.invoke(null), avatar.uuid)
        }

        fun adopt(player: UUID) {
            val cache = players.invoke(null)
            val holder = get.invoke(cache, player) ?: return
            if (uuid.get(holder) !== player) invalidate.invoke(cache, player)
        }
    }

    private class Cached(private val holder: (UUID) -> Any?, private val load: Method) : Api {
        override fun tick(avatar: LobbyAvatar) {
            holder(avatar.uuid)?.let { loadOnce(it, load) }
        }
    }

    private class Legacy(private val loadIfMissing: Method) : Api {
        override fun tick(avatar: LobbyAvatar) {
            loadIfMissing.invoke(null, avatar.uuid, avatar.isLocal)
        }
    }

    private class Feminine(
        private val getOrLoad: Method,
        private val load: Method,
        private val settings: Method,
        private val gender: Method,
        private val canHaveBreasts: Method,
        private val physics: Method,
        private val tickPhysics: Method,
    ) : Api {
        override fun tick(avatar: LobbyAvatar) {
            val data = getOrLoad.invoke(null, avatar.uuid) ?: return
            loadOnce(data, load)
            if (canHaveBreasts.invoke(gender.invoke(settings.invoke(data))) == true) tickPhysics.invoke(physics.invoke(data), avatar)
        }
    }

    private fun resolve(): Api = feminine() ?: players() ?: cached() ?: legacy() ?: error("No known player settings API")

    private fun feminine(): Api? {
        val state = Reflect.find("com.feminine.gender.client.ClientGenderState") ?: return null
        val getOrLoad = state.getMethod("getOrLoad", UUID::class.java)
        val data = getOrLoad.returnType
        val settings = data.getMethod("settings")
        val gender = settings.returnType.getMethod("getGender")
        val physics = data.getMethod("physics")
        return Feminine(
            getOrLoad = getOrLoad,
            load = state.getMethod("loadGenderInfo", data, Boolean::class.javaPrimitiveType, Boolean::class.javaPrimitiveType),
            settings = settings,
            gender = gender,
            canHaveBreasts = gender.returnType.getMethod("canHaveBreasts"),
            physics = physics,
            tickPhysics = Reflect.methodByArity(physics.returnType, "tick", 1),
        )
    }

    private fun players(): Api? {
        val players = Reflect.find("com.wildfire.api.client.WildfireClientAPI")?.getMethod("players") ?: return null
        val cache = players.returnType
        val getOrCreate = cache.getMethod("getOrCreate", UUID::class.java)
        return Players(
            players = players,
            getOrCreate = getOrCreate,
            get = cache.getMethod("get", UUID::class.java),
            invalidate = cache.getMethod("invalidate", UUID::class.java),
            uuid = getOrCreate.returnType.getField("uuid"),
        )
    }

    private fun cached(): Api? {
        val client = Reflect.find("com.wildfire.client.WildfireGenderClient") ?: Reflect.find("com.wildfire.main.WildfireGenderClient") ?: return null
        val load = client.methods.firstOrNull { it.name == "loadGenderInfo" && it.parameterCount == 3 && it.parameterTypes[0] != UUID::class.java } ?: return null
        val owner = Reflect.find("com.wildfire.common.WildfireGender") ?: Reflect.find("com.wildfire.main.WildfireGender") ?: return null
        val getOrAdd = owner.getMethod("getOrAddPlayerById", UUID::class.java)
        return Cached({ getOrAdd.invoke(null, it) }, load)
    }

    private fun legacy(): Api? {
        val client = Reflect.find("com.wildfire.main.WildfireGenderClient") ?: return null
        return Reflect.method(client, "loadPlayerIfMissing", UUID::class.java, Boolean::class.javaPrimitiveType!!)?.let(::Legacy)
    }
}
