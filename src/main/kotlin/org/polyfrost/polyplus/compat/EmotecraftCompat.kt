package org.polyfrost.polyplus.compat

//? if > 1.8.9 {
import com.google.gson.JsonParser
import com.mojang.serialization.JsonOps
import net.minecraft.core.RegistryAccess
import net.minecraft.network.chat.ComponentSerialization
//?}
import org.apache.logging.log4j.LogManager
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.lang.reflect.Method

object EmotecraftCompat {
    private const val API = "io.github.kosmx.emotes.api.events.client.ClientEmoteAPI"
    private const val NAME_KEY = "name"
    private const val UNNAMED = "Unnamed emote"

    class Emote internal constructor(val name: String, internal val animation: Any)

    private class Api(val list: Method, val play: Method, val stop: Method)

    private val hook = ReflectiveHook(LogManager.getLogger("PolyPlus/EmotecraftCompat"))

    private val api: Api? by lazy {
        if (!Mods.emotecraft) return@lazy null
        hook.attempt("Emotecraft has no client emote API; its emotes won't show in the emote wheel", null) {
            val owner = Class.forName(API)
            Api(
                list = owner.getMethod("clientEmoteList"),
                play = Reflect.methodByArity(owner, "playEmote", 1),
                stop = owner.getMethod("stopEmote"),
            )
        }
    }

    fun emotes(): List<Emote> {
        val api = usable() ?: return emptyList()
        return hook.attempt("Could not read Emotecraft's emotes", emptyList()) {
            (api.list.invoke(null) as Collection<*>)
                .filterNotNull()
                .map { Emote(displayName(it), it) }
                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER, Emote::name))
        }
    }

    fun play(emote: Emote): Boolean {
        val api = usable() ?: return false
        if (!ClientPlatform.inWorld()) return false
        return hook.attempt("Could not play an Emotecraft emote", false) {
            api.play.invoke(null, emote.animation) == true
        }
    }

    fun stop() {
        val api = usable() ?: return
        if (!ClientPlatform.inWorld()) return
        hook.attempt("Could not stop the Emotecraft emote", Unit) { api.stop.invoke(null) }
    }

    private fun usable(): Api? = if (hook.broken) null else api

    private fun displayName(animation: Any): String = text(rawName(animation)).ifBlank { UNNAMED }

    private fun rawName(animation: Any): Any? {
        val data = Reflect.method(animation.javaClass, "data")?.invoke(animation)
        if (data != null) return Reflect.method(data.javaClass, "getRaw", String::class.java)?.invoke(data, NAME_KEY)
        return (Reflect.field(animation.javaClass, "extraData")?.get(animation) as? Map<*, *>)?.get(NAME_KEY)
    }

    private fun text(raw: Any?): String {
        val json = raw?.toString()?.takeIf { it.isNotBlank() } ?: return ""
        //? if > 1.8.9 {
        return runCatching {
            ComponentSerialization.CODEC
                .parse(RegistryAccess.EMPTY.createSerializationContext(JsonOps.INSTANCE), JsonParser.parseString(json))
                .getOrThrow()
                .string
        }.getOrDefault(json)
        //?} else {
        /*return json
        *///?}
    }
}
