@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.gui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import net.fabricmc.loader.api.FabricLoader
import net.fabricmc.loader.api.metadata.CustomValue
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.apache.logging.log4j.LogManager
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.host.OversampledSvgPainter
import org.polyfrost.compose.render.PolyBitmap
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.components.Badge
import org.polyfrost.design.ui.components.BadgeStyle
import org.polyfrost.design.ui.components.BadgeTone
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.nio.file.Files
import java.util.function.Function
import java.util.function.IntSupplier

//? if > 1.8.9 {
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import org.polyfrost.polyplus.client.lobby.StartupOverlay
import org.polyfrost.polyplus.compat.MercurizerCompat
import org.polyfrost.polyplus.compat.Mods
import java.lang.ref.WeakReference
//?}

internal data class MenuEntrySpec(
    val modId: String,
    val id: String,
    val tooltip: String,
    val icon: String,
    val screen: String,
    val badge: String?,
    val prompt: String?,
)

internal fun parseMenuEntries(
    modId: String,
    entries: List<Map<String, String>>,
    taken: MutableSet<String>,
    onInvalid: (String) -> Unit = {},
): List<MenuEntrySpec> = entries.mapNotNull { fields ->
    val missing = listOf("id", "tooltip", "icon", "screen").filter { fields[it].isNullOrBlank() }
    val id = fields["id"].orEmpty()
    when {
        missing.isNotEmpty() -> onInvalid("entry ${id.ifEmpty { "?" }} is missing $missing")

        !id.startsWith("$modId:") || id.length == modId.length + 1 -> onInvalid("id $id must look like $modId:<name>")

        !taken.add(id) -> onInvalid("id $id is already used")

        else -> return@mapNotNull MenuEntrySpec(
            modId, id, fields.getValue("tooltip"), fields.getValue("icon"), fields.getValue("screen"),
            fields["badge"]?.takeIf { it.isNotBlank() }, fields["prompt"]?.takeIf { it.isNotBlank() },
        )
    }
    null
}

internal object MenuIntegrations {
    private const val KEY = "polyplus:menu"
    private const val BADGE_POLL_MILLIS = 1000L
    private const val SVG_OVERSAMPLE = 2f

    private val logger = LogManager.getLogger("PolyPlus/MenuIntegrations")

    private class Entry(val spec: MenuEntrySpec, val iconBytes: ByteArray) {
        @Volatile var broken = false
        private var screenFactory: Function<Any?, Any?>? = null
        private var badgeSupplier: IntSupplier? = null
        private var badgeCount = 0
        private var badgePolledAt = 0L

        val painter: Painter? by lazy {
            guard("icon") {
                if (spec.icon.endsWith(".svg", ignoreCase = true)) OversampledSvgPainter(iconBytes, SVG_OVERSAMPLE, "polyplus-menu:${spec.id}")
                else BitmapPainter(checkNotNull(PolyBitmap.decode(iconBytes)) { "unreadable icon" }.asComposeImageBitmap())
            }
        }

        val button get() = ModIntegrationButton(
            icon = spec.icon,
            tooltip = Component.translatableWithFallback(spec.tooltip, spec.tooltip).string,
            isPresent = { !broken },
            onClick = ::open,
            painter = { painter },
            badge = ::badge,
        )

        fun open(parent: Screen) {
            val screen = guard("screen") {
                val factory = screenFactory ?: instance<Function<Any?, Any?>>(spec.screen).also { screenFactory = it }
                factory.apply(parent) as Screen?
            } ?: return
            ClientPlatform.setScreen(screen)
        }

        fun badge(): Int {
            val name = spec.badge ?: return 0
            if (broken) return 0
            val now = System.currentTimeMillis()
            if (now - badgePolledAt < BADGE_POLL_MILLIS) return badgeCount
            badgePolledAt = now
            badgeCount = guard("badge") {
                val supplier = badgeSupplier ?: instance<IntSupplier>(name).also { badgeSupplier = it }
                supplier.asInt
            } ?: 0
            return badgeCount
        }

        fun prompt(menu: Screen): Screen? {
            val name = spec.prompt ?: return null
            if (broken) return null
            return guard("prompt") { instance<Function<Any?, Any?>>(name).apply(menu) as Screen? }
        }

        private fun <T> guard(what: String, block: () -> T): T? = try {
            block()
        } catch (e: VirtualMachineError) {
            throw e
        } catch (e: Throwable) {
            if (!broken) {
                broken = true
                logger.warn("Dropping menu entry {} from {}: its {} failed", spec.id, spec.modId, what, e)
            }
            null
        }
    }

    private val instances = HashMap<String, Any>()

    // callers name a class that implements the type they ask for, and a wrong one fails where it's used
    @Suppress("UNCHECKED_CAST")
    private fun <T> instance(className: String): T = instances.getOrPut(className) {
        val type = Class.forName(className, true, MenuIntegrations::class.java.classLoader)
        type.constructors.find { it.parameterCount == 0 }?.newInstance() ?: type.getField("INSTANCE").get(null)
    } as T

    private val entries: List<Entry> by lazy {
        runCatching(::load).onFailure { logger.warn("Couldn't read other mods' menu entries", it) }.getOrDefault(emptyList())
    }

    private fun load(): List<Entry> {
        val taken = HashSet<String>()
        return FabricLoader.getInstance().allMods.sortedBy { it.metadata.id }.flatMap { mod ->
            val modId = mod.metadata.id
            val value = mod.metadata.getCustomValue(KEY) ?: return@flatMap emptyList()
            val raw = runCatching { value.asArray.map(::stringFields) }.getOrElse {
                logger.warn("{} declares {} but it is not an array of objects", modId, KEY)
                return@flatMap emptyList()
            }
            parseMenuEntries(modId, raw, taken) { logger.warn("Ignoring a {} entry from {}: {}", KEY, modId, it) }.mapNotNull { spec ->
                val bytes = runCatching { mod.findPath(spec.icon).orElse(null)?.let(Files::readAllBytes) }.getOrNull()
                if (bytes == null) logger.warn("Ignoring menu entry {}: icon {} is not in {}", spec.id, spec.icon, modId)
                bytes?.let { Entry(spec, it) }
            }
        }
    }

    private fun stringFields(value: CustomValue): Map<String, String> =
        value.asObject.filter { it.value.type == CustomValue.CvType.STRING }.associate { it.key to it.value.asString }

    fun buttons(): List<ModIntegrationButton> = entries.filterNot { it.broken }.map { it.button }

    //? if > 1.8.9 {
    private var promptTarget: WeakReference<Screen>? = null
    private var prompted = false

    fun onMenuInit(menu: Screen) {
        val mercurizer = Mods.mercurizer && MainMenuReplacement.isMenu(menu)
        if (!mercurizer && entries.none { it.spec.prompt != null }) return
        if (promptTarget?.get() !== menu) {
            promptTarget = WeakReference(menu)
            prompted = false
        }
        ScreenEvents.remove(menu).register { if (promptTarget?.get() === it) promptTarget = null }
        if (prompted) return
        ScreenEvents.afterTick(menu).register {
            if (prompted || promptTarget?.get() !== it || !readyForPrompt(it)) return@register
            prompted = true
            val prompt = entries.firstNotNullOfOrNull { entry -> entry.prompt(it) }
                ?: if (mercurizer) MercurizerCompat.startupScreen(it) else null
            prompt?.let(ClientPlatform::setScreen)
        }
    }

    private fun readyForPrompt(menu: Screen): Boolean =
        !StartupOverlay.active && (menu !is PolyPlusLobbyScreen || menu.lobby.calm())
    //?}
}

internal fun badgeLabel(count: Int): String? = when {
    count <= 0 -> null
    count > 9 -> "9+"
    else -> count.toString()
}

@Composable
internal fun ModIntegrationBadge(button: ModIntegrationButton, content: @Composable () -> Unit) {
    val count by produceState(0, button) {
        while (true) {
            withFrameMillis { value = button.badge() }
            delay(1000)
        }
    }
    Box {
        content()
        badgeLabel(count)?.let { label ->
            Badge(
                label,
                Modifier.align(Alignment.TopEnd).offset(4.dp, (-4).dp),
                tone = BadgeTone.Danger,
                style = BadgeStyle.Solid,
            )
        }
    }
}
