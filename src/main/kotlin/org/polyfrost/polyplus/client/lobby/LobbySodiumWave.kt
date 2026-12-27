package org.polyfrost.polyplus.client.lobby

import net.fabricmc.loader.api.FabricLoader
import org.polyfrost.polyplus.client.PolyPlusSentry
//? if = 1.8.9
//import org.polyfrost.polyplus.client.nameplate.render.LegacyCeraShaders
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.libs.sentry.SentryLevel
import org.polyfrost.polyplus.mixin.PolyPlusMixinPlugin
import java.lang.reflect.Method
import java.util.Optional
import java.util.concurrent.ConcurrentHashMap

object LobbySodiumWave {
    enum class Flavour(val declarations: String, val fragmentAnchor: String, val color: String, val fallbackAnchor: String? = null) {
        GL("gl", "color *= v_Color;", "color"),
        GL_DIFFUSE("gl", "diffuseColor *= v_Color;", "diffuseColor"),
        PIPELINE("pipeline", "color *= v_Color;", "color"),
        CELERITAS("gl", "diffuseColor.rgb *= m_color.a;\n#endif", "diffuseColor", "diffuseColor *= m_color;"),
    }

    private const val ROOT = "/assets/polyplus/shaders/sodium/"
    private const val MAIN = "void main()"
    private const val MARKER = "polyplus_waveFront"
    private val VERTEX_ANCHORS = listOf(
        "vec3 position = _vert_position + translation;",
        // Sodium 0.9.4+
        "vec3 position = (_vert_position + translation) - u_CameraOffset;",
    )
    private const val VERTEX_CALL = "    position = polyplus_lobbyWave(position);"
    private const val LOCATED_VERTEX = "layout(location = 0) out vec4 v_Color;"
    private const val LOCATED_FRAGMENT = "layout(location = 0) in vec4 v_Color;"
    private const val IRIS_API = "net.irisshaders.iris.api.v0.IrisApi"
    private const val VITRAIL_PACKS = "dev.vitrail.render.PackChoice"
    private const val SULKAN_RUNTIME = "com.sulkan.shaders.runtime.ShaderRuntime"
    private const val MAX_UNSENT_NANOS = 10_000_000_000L

    //? if > 1.8.9 {
    private val RENDERERS = listOf("sodium")
    //?} else {
    /*private val RENDERERS = listOf("argentum", "org_embeddedt_celeritas_celeritas-common")
    *///?}

    private val snippets = ConcurrentHashMap<String, String>()
    private val reported = ConcurrentHashMap.newKeySet<String>()

    @Volatile
    private var broken = false
    private var sent = false
    private var unsentSince = 0L
    private val rendererHooked by lazy { Mods.loaded(RENDERERS.first()) && PolyPlusMixinPlugin.compatEnabled(RENDERERS.first()) }

    private val irisPack: Pair<Any, Method>? by lazy {
        runCatching {
            val api = Class.forName(IRIS_API)
            requireNotNull(api.getMethod("getInstance").invoke(null)) to api.getMethod("isShaderPackInUse")
        }.getOrNull()
    }

    private val vitrailSession: Method? by lazy {
        runCatching { Class.forName(VITRAIL_PACKS).getMethod("session") }.getOrNull()
    }

    private val sulkanShaders: Method? by lazy {
        runCatching { Class.forName(SULKAN_RUNTIME).getMethod("shadersEnabled") }.getOrNull()
    }

    @JvmStatic
    fun active(): Boolean = LobbyWaveState.active() && !broken && !packInUse()

    private fun packInUse(): Boolean {
        //? if = 1.8.9
        //if (LegacyCeraShaders.managed()) return true
        return irisPackInUse() || vitrailPackInUse() || sulkanPackInUse()
    }

    private fun irisPackInUse(): Boolean {
        val (api, query) = irisPack ?: return false
        return runCatching { query.invoke(api) == true }.getOrDefault(false)
    }

    private fun vitrailPackInUse(): Boolean {
        val query = vitrailSession ?: return false
        return runCatching { (query.invoke(null) as Optional<*>).isPresent }.getOrDefault(false)
    }

    private fun sulkanPackInUse(): Boolean {
        val query = sulkanShaders ?: return false
        return runCatching { query.invoke(null) == true }.getOrDefault(false)
    }

    @JvmStatic
    fun seconds(): Float = LobbyWaveState.seconds()

    @JvmStatic
    fun aim(): Float = LobbyWaveState.aim()

    @JvmStatic
    fun fail(what: String, error: Throwable?) {
        broken = true
        if (reported.add("fail/$what")) report("Lobby reveal disabled: $what", error)
    }

    @JvmStatic
    fun sent() {
        sent = true
    }

    @JvmStatic
    fun check() {
        if (sent || !rendererHooked) return
        if (!LobbyScene.revealStarted() || !active()) {
            unsentSince = 0L
            return
        }
        val now = System.nanoTime()
        if (unsentSince == 0L) unsentSince = now
        if (now - unsentSince > MAX_UNSENT_NANOS) fail("the terrain shader never got the wave's time", null)
    }

    private fun report(message: String, error: Throwable?) {
        val versions = RENDERERS.mapNotNull { id ->
            FabricLoader.getInstance().getModContainer(id).map { "${it.metadata.name} ${it.metadata.version.friendlyString}" }.orElse(null)
        }.joinToString(", ")
        LOBBY_LOGGER.warn("{} ({})", message, versions, error)
        runCatching {
            PolyPlusSentry.activeHub()?.captureMessage(
                if (error == null) message else "$message: ${error.javaClass.name}: ${error.message}",
                SentryLevel.WARNING,
            ) { it.setTag("terrain_renderer", versions) }
        }.onFailure { LOBBY_LOGGER.debug("Could not report to Sentry", it) }
    }

    @JvmStatic
    fun patchVertex(source: String, flavour: Flavour): String? {
        val text = source.replace("\r\n", "\n")
        if (MARKER in text) return text
        val located = flavour == Flavour.PIPELINE && LOCATED_VERTEX in text
        val declarations = declarations(flavour, "vertex", located) ?: return miss(flavour, "vertex snippet")
        return VERTEX_ANCHORS.firstNotNullOfOrNull { splice(text, declarations, it, VERTEX_CALL) } ?: miss(flavour, "vertex anchor")
    }

    @JvmStatic
    fun patchFragment(source: String, flavour: Flavour): String? {
        val text = source.replace("\r\n", "\n")
        if (MARKER in text) return text
        val located = flavour == Flavour.PIPELINE && LOCATED_FRAGMENT in text
        val declarations = declarations(flavour, "fragment", located) ?: return miss(flavour, "fragment snippet")
        val call = "    ${flavour.color} = polyplus_lobbyReveal(${flavour.color});"
        return splice(text, declarations, flavour.fragmentAnchor, call)
            ?: flavour.fallbackAnchor?.let { splice(text, declarations, it, call) }
            ?: miss(flavour, "fragment anchor")
    }

    private fun declarations(flavour: Flavour, stage: String, located: Boolean): String? {
        val head = snippet("${flavour.declarations}_$stage${if (located) "_located" else ""}") ?: return null
        val body = snippet("wave_$stage") ?: return null
        return head + body
    }

    private fun splice(text: String, declarations: String, anchor: String, call: String): String? {
        val at = text.indexOf(anchor)
        val main = text.indexOf(MAIN)
        val unique = at >= 0 && text.indexOf(anchor, at + anchor.length) < 0
        if (!unique || main !in 0..at) return null
        val lineEnd = text.indexOf('\n', at + anchor.length).takeIf { it >= 0 } ?: text.length
        return buildString(text.length + declarations.length + call.length + 2) {
            append(text, 0, main)
            append(declarations)
            append('\n')
            append(text, main, lineEnd)
            append('\n')
            append(call)
            append(text, lineEnd, text.length)
        }
    }

    private fun snippet(name: String): String? = snippets[name] ?: LobbySodiumWave::class.java
        .getResourceAsStream("$ROOT$name.glsl")
        ?.use { it.readBytes().decodeToString().replace("\r\n", "\n") }
        ?.also { snippets[name] = it }

    private fun miss(flavour: Flavour, what: String): String? {
        broken = true
        if (reported.add("$flavour/$what")) report("Lobby reveal disabled: $flavour $what not found", null)
        return null
    }
}
