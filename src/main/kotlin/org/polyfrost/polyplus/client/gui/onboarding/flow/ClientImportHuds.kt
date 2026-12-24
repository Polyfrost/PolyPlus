package org.polyfrost.polyplus.client.gui.onboarding.flow

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import org.apache.logging.log4j.LogManager
import org.polyfrost.compose.backend.drawPoly
import org.polyfrost.compose.host.LocalContentScale
import org.polyfrost.compose.runtime.PolyComposeHost
import org.polyfrost.compose.runtime.PolyComposeRuntime
import org.polyfrost.oneconfig.api.hud.v1.Hud
import org.polyfrost.oneconfig.api.hud.v1.HudManager
import java.lang.reflect.Method
import java.lang.reflect.Modifier as JvmModifier

private val LOGGER = LogManager.getLogger("PolyPlus/ClientImport")

/**
 * A OneClient HUD as the import will leave it, drawn on its own runtime. [width] and [height]
 * are its size at scale 1, in GUI pixels
 */
internal class ImportedHud(val runtime: PolyComposeRuntime, private val update: () -> Unit) {
    // State, so a HUD that measures empty at first (nothing to show yet) is pictured once it isn't
    var width by mutableFloatStateOf(0f)
        private set
    var height by mutableFloatStateOf(0f)
        private set

    /** Takes in values that changed and measures again; never shrinks, so it doesn't jitter */
    fun refresh() {
        runCatching(update)
        runtime.frame(MEASURE_BOUNDS, MEASURE_BOUNDS)
        width = maxOf(width, runtime.root.width)
        height = maxOf(height, runtime.root.height)
    }

    val visible: Boolean get() = width > 0f && height > 0f

    fun dispose() {
        runCatching { runtime.dispose() }
    }
}

/**
 * Every HUD the import page pictures, made once and kept while the page is open so switching
 * profiles doesn't build them again. The ones on screen move at up to 60 frames a second, as the
 * game would draw them
 */
internal class ImportedHudCache {
    private val made = HashMap<Pair<String, JsonObject?>, ImportedHud?>()
    private val shown = LinkedHashMap<ImportedHud, Int>()
    private var lastFrame = 0L

    /** Moves on each refresh, for canvases to redraw */
    var frame by mutableIntStateOf(0)
        private set

    fun get(hudClass: String, settings: JsonObject?): ImportedHud? =
        made.getOrPut(hudClass to settings) { make(hudClass, settings) }

    fun vanillaHud(): ImportedHud? = made.getOrPut(VANILLA_HUD to null) {
        runCatching { picture({}) { VanillaHudStandIn() } }
            .onFailure { LOGGER.warn("Could not picture the vanilla HUD for the import", it) }
            .getOrNull()
    }

    fun show(hud: ImportedHud) {
        shown[hud] = (shown[hud] ?: 0) + 1
    }

    fun hide(hud: ImportedHud) {
        val left = (shown[hud] ?: return) - 1
        if (left <= 0) shown.remove(hud) else shown[hud] = left
    }

    fun tick(nanos: Long) {
        if (nanos - lastFrame < FRAME_NANOS) return
        lastFrame = nanos
        shown.keys.forEach { it.refresh() }
        frame++
    }

    fun dispose() {
        made.values.forEach { it?.dispose() }
        made.clear()
        shown.clear()
    }
}

@Composable
internal fun rememberImportedHudCache(): ImportedHudCache {
    val cache = remember { ImportedHudCache() }
    DisposableEffect(cache) { onDispose { cache.dispose() } }
    LaunchedEffect(cache) {
        while (true) withFrameNanos(cache::tick)
    }
    return cache
}

/** Keeps [hud] moving while it's composed, even before it has anything to show */
@Composable
internal fun ShowImportedHud(cache: ImportedHudCache, hud: ImportedHud) {
    DisposableEffect(cache, hud) {
        cache.show(hud)
        onDispose { cache.hide(hud) }
    }
}

private fun make(hudClass: String, settings: JsonObject?): ImportedHud? = try {
    val standIn = STAND_INS[hudClass]
    val made = if (standIn != null) {
        picture({}) { standIn(settings) }
    } else {
        val template = HudManager.providers().firstOrNull { it.javaClass.name == hudClass }
        // Public on the JVM, but Kotlin sees Object's protected clone
        (template?.let { HUD_CLONE.invoke(it) } as Hud?)?.let { hud ->
            settings?.let { applySettings(hud, it) }
            if (hudClass == ARMOR_HUD) wearSampleArmor(hud.javaClass)
            if (hudClass == PING_HUD) showSamplePing(hud)
            picture({ hud.update() }) { hud.Content() }
        }
    }
    LOGGER.debug("Pictured {} for the import at {}x{}", hudClass, made?.width, made?.height)
    made
} catch (e: Throwable) {
    if (e is VirtualMachineError) throw e
    LOGGER.warn("Could not picture {} for the import", hudClass, e)
    null
}

private fun picture(update: () -> Unit, content: @Composable () -> Unit): ImportedHud {
    runCatching(update).onFailure { LOGGER.debug("A pictured HUD failed to update", it) }
    val runtime = PolyComposeRuntime(PolyComposeHost.previews)
    runtime.setContent { CompositionLocalProvider(LocalContentScale provides CONTENT_SCALE, content = content) }
    runtime.frame(MEASURE_BOUNDS, MEASURE_BOUNDS)
    return ImportedHud(runtime, update).also { it.refresh() }
}

/** Draws [imported] at [scale] canvas pixels per GUI pixel, redrawn on each of [cache]'s frames */
@Composable
internal fun ImportedHudCanvas(cache: ImportedHudCache, imported: ImportedHud, scale: Float, modifier: Modifier) {
    Canvas(modifier) {
        cache.frame
        val w = size.width
        val h = size.height
        drawPoly { ctx ->
            val r = ctx.renderer
            r.save()
            r.clipRect(0f, 0f, w, h)
            r.scale(scale, scale)
            Snapshot.withoutReadObservation { imported.runtime.root.render(ctx) }
            r.restore()
        }
    }
}

/**
 * The armor HUD shows sample diamond armor when it isn't on a player; worn down, it shows what
 * its durability readout and bars look like. The samples are the HUD's own, shared with its editor
 */
private fun wearSampleArmor(type: Class<*>) {
    if (!armorWorn) {
        armorWorn = true
        var piece = 0
        for (field in type.declaredFields) {
            if (!JvmModifier.isStatic(field.modifiers) || !field.name.startsWith("example") || !field.name.endsWith("\$delegate")) continue
            runCatching {
                field.isAccessible = true
                wear((field.get(null) as? Lazy<*>)?.value, ARMOR_WEAR[piece % ARMOR_WEAR.size])
                piece++
            }
        }
    }
}

private var armorWorn = false

/** The ping HUD reads -1 outside a server; a picture shows what a good connection would */
private fun showSamplePing(hud: Hud) {
    runCatching {
        val format = hud.javaClass.getDeclaredField("formatString").apply { isAccessible = true }
        format.set(hud, PING_TOKENS.replace(format.get(hud) as String, SAMPLE_PING))
    }
}

/**
 * Sets each of the HUD's settings that [settings] names (as its saved file does) through the
 * HUD's own setter, so its look follows: scale, background, corners, colours, its options.
 * Where it sits is the preview's business, not the HUD's
 */
private fun applySettings(hud: Hud, settings: JsonObject) {
    for ((key, value) in settings.entrySet()) {
        if (key in PLACEMENT_KEYS) continue
        val setter = setterFor(hud.javaClass, key) ?: continue
        val arg = settingValue(value, setter.parameterTypes[0]) ?: continue
        runCatching { setter.invoke(hud, arg) }
    }
}

private fun setterFor(type: Class<*>, key: String): Method? {
    val name = "set" + key.replaceFirstChar { it.uppercaseChar() }
    var current: Class<*>? = type
    while (current != null && current != Any::class.java) {
        current.declaredMethods.firstOrNull { it.name == name && it.parameterCount == 1 }?.let {
            it.isAccessible = true
            return it
        }
        current = current.superclass
    }
    return null
}

internal fun settingValue(value: JsonElement, type: Class<*>): Any? = runCatching {
    when (type) {
        // Like the rows Keystrokes shows
        Array<String>::class.java -> value.asJsonArray.map { it.asString }.toTypedArray()
        java.lang.Boolean.TYPE, java.lang.Boolean::class.java -> value.asBoolean
        Integer.TYPE, Integer::class.java -> value.asInt
        java.lang.Float.TYPE, java.lang.Float::class.java -> value.asFloat
        java.lang.Double.TYPE, java.lang.Double::class.java -> value.asDouble
        java.lang.Long.TYPE, java.lang.Long::class.java -> value.asLong
        String::class.java -> value.asString
        else -> null
    }
}.getOrNull()

/** Settings about where a HUD sits or how it was saved, which a picture leaves alone */
private val PLACEMENT_KEYS = setOf(
    "hudClass", "relativeX", "relativeY", "posSchema", "movedByPlayer", "hidden", "hiddenMigrated",
    "section", "growthAnchor", "anchorTargetId", "anchorPoint", "selfAnchorPoint", "useGuiScale", "fixedGuiScale",
)

private val HUD_CLONE: Method = Hud::class.java.getMethod("clone")

private const val ARMOR_HUD = "org.polyfrost.evergreenhud.client.hud.ArmorHud"
private const val PING_HUD = "org.polyfrost.evergreenhud.client.hud.PingHud"
private const val SAMPLE_PING = "24"
private val PING_TOKENS = Regex("#(ping|avg|high)")
private const val VANILLA_HUD = "polyplus:vanilla_hud"
/** How worn each sample piece is, helmet first */
private val ARMOR_WEAR = floatArrayOf(0.35f, 0.15f, 0.6f, 0.8f, 0.25f, 0.5f)
private const val MEASURE_BOUNDS = 2000f
private const val CONTENT_SCALE = 2f
private const val FRAME_NANOS = 1_000_000_000L / 60
