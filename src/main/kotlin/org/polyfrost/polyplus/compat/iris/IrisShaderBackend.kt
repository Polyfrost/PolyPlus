package org.polyfrost.polyplus.compat.iris

import net.irisshaders.iris.Iris
import net.irisshaders.iris.api.v0.IrisApi
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuBooleanOptionElement
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuElementScreen
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuLinkElement
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuProfileElement
import net.irisshaders.iris.shaderpack.option.menu.OptionMenuStringOptionElement
import net.minecraft.client.gui.screens.Screen
import net.minecraft.locale.Language
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.client.gui.screens.settings.SHADERS_OFF
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderBackend
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderConfigEntry
import org.polyfrost.polyplus.client.gui.screens.settings.ShaderConfigScreen
import org.polyfrost.polyplus.client.gui.screens.settings.isNumericShaderLabel
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.compat.Mods
import org.slf4j.LoggerFactory
import java.nio.file.Path
import kotlin.math.roundToInt

internal class IrisShaderBackend private constructor() : ShaderBackend {
    private val queue: MutableMap<String, String> get() = Iris.getShaderPackOptionQueue()

    override fun shaderPacksDir(): Path = Iris.getShaderpacksDirectory()

    override fun refresh() {}

    override fun packNames(): List<String> = Iris.getShaderpacksDirectoryManager().enumerate()

    override fun currentPackName(): String {
        val config = Iris.getIrisConfig()
        return if (config.areShadersEnabled()) config.shaderPackName.orElse(SHADERS_OFF) else SHADERS_OFF
    }

    override fun setShaderPack(name: String) {
        Iris.clearShaderPackOptionQueue()
        if (name != SHADERS_OFF) Iris.getIrisConfig().setShaderPackName(name)
        IrisApi.getInstance().config.setShadersEnabledAndApply(name != SHADERS_OFF)
    }

    override fun loadFailed(): Boolean =
        Iris.getIrisConfig().areShadersEnabled() && (Iris.isFallback() || Iris.getStoredError().isPresent)

    override fun install(files: List<Path>): List<Path> = files.filterNot { file ->
        Iris.isValidShaderpack(file) && runCatching {
            Iris.getShaderpacksDirectoryManager().copyPackIntoDirectory(file.fileName.toString(), file)
        }.isSuccess
    }

    fun parentOf(screen: Screen): Screen? =
        screen.javaClass.getDeclaredField("parent").apply { isAccessible = true }.get(screen) as? Screen

    override fun rootOptionsScreen(): ShaderConfigScreen? {
        val main = Iris.getCurrentPack().orElse(null)?.menuContainer?.mainScreen ?: return null
        if (main.elements.isEmpty()) return null
        return ShaderConfigScreen("Shader options", main.columnCount, main, isRoot = true, bridge = this)
    }

    override fun readEntries(screenRaw: Any): List<ShaderConfigEntry> =
        (screenRaw as OptionMenuElementScreen).elements.mapNotNull { element ->
            when (element) {
                is OptionMenuLinkElement -> link(element)
                is OptionMenuBooleanOptionElement -> toggle(element)
                is OptionMenuStringOptionElement -> choice(element)
                is OptionMenuProfileElement -> profile(element)
                else -> null
            }
        }

    private fun link(element: OptionMenuLinkElement): ShaderConfigEntry? {
        val id = element.targetScreenId
        val target = Iris.getCurrentPack().orElse(null)?.menuContainer?.subScreens?.get(id) ?: return null
        val name = translate("screen.$id", id)
        return ShaderConfigEntry.SubScreen(
            name = name,
            description = comment("screen.$id.comment"),
            raw = element,
            screen = ShaderConfigScreen(name, target.columnCount, target, isRoot = false, bridge = this),
        )
    }

    private fun toggle(element: OptionMenuBooleanOptionElement): ShaderConfigEntry {
        val id = element.optionId
        val default = element.option.defaultValue
        val pending = element.pendingOptionValues.getBooleanValueOrDefault(id)
        return ShaderConfigEntry.Toggle(
            name = translate("option.$id", id),
            description = comment("option.$id.comment"),
            raw = element,
            isDefault = pending == default,
            isModified = pending != element.appliedOptionValues.getBooleanValueOrDefault(id),
            checked = pending,
            onSet = { queue[id] = it.toString() },
            onReset = { queue[id] = default.toString() },
        )
    }

    private fun choice(element: OptionMenuStringOptionElement): ShaderConfigEntry {
        val id = element.optionId
        val values: List<String> = element.option.allowedValues
        val default = element.option.defaultValue
        val pending = element.pendingOptionValues.getStringValueOrDefault(id)
        val prefix = translate("prefix.$id", "")
        val suffix = translate("suffix.$id", "")
        fun label(value: String) = prefix + translate("value.$id.$value", value) + suffix
        val labels = values.map(::label)
        val name = translate("option.$id", id)
        val description = comment("option.$id.comment")
        val modified = pending != element.appliedOptionValues.getStringValueOrDefault(id)
        if (values.size == 1) return ShaderConfigEntry.Fixed(name, labels.single(), description, element)
        val reset = { queue[id] = default }
        if (element.slider && labels.all(::isNumericShaderLabel)) {
            val last = (values.size - 1).toFloat()
            return ShaderConfigEntry.Slider(
                name, label(pending), description, element,
                isDefault = pending == default,
                isModified = modified,
                progress = values.indexOf(pending).coerceAtLeast(0) / last,
                onSet = { progress ->
                    val index = (progress.coerceIn(0f, 1f) * last).roundToInt()
                    queue[id] = values[index]
                    index / last
                },
                onReset = reset,
            )
        }
        return ShaderConfigEntry.Switch(
            name, label(pending), description, element,
            isDefault = pending == default,
            isModified = modified,
            isProfile = false,
            choices = ShaderConfigEntry.Choices(labels, values.indexOf(pending)) { queue[id] = values[it] },
            onNext = {},
            onPrev = {},
            onReset = reset,
        )
    }

    private fun profile(element: OptionMenuProfileElement): ShaderConfigEntry {
        val profiles = buildList { element.profiles.forEach { name, profile -> add(name to profile) } }
        val current = element.profiles.scan(element.options, element.pendingOptionValues).current.orElse(null)
        val labels = profiles.map { (name, _) -> translate("profile.$name", name) }
        val selected = profiles.indexOfFirst { it.second === current }
        return ShaderConfigEntry.Switch(
            translate("options.iris.profile", "Profile"),
            labels.getOrNull(selected) ?: translate("options.iris.profile.custom", "Custom"),
            comment("profile.comment"),
            element,
            isDefault = true,
            isModified = false,
            isProfile = true,
            choices = ShaderConfigEntry.Choices(labels, selected) { Iris.queueShaderPackOptionsFromProfile(profiles[it].second) },
            onNext = {},
            onPrev = {},
            onReset = {},
        )
    }

    private fun translate(key: String, fallback: String): String =
        Language.getInstance().let { if (it.has(key)) it.getOrDefault(key) else fallback }

    private fun comment(key: String): List<String> = listOf(translate(key, "")).filter { it.isNotBlank() }

    override fun saveRootScreen(rootRaw: Any) = Iris.reload()

    override fun fullResetRootScreen(rootRaw: Any) {
        Iris.resetShaderPackOptionsOnNextReload()
        Iris.reload()
    }

    override fun cancelRootScreen(rootRaw: Any) = Iris.clearShaderPackOptionQueue()

    override fun isRootModified(rootRaw: Any): Boolean {
        val options = Iris.getCurrentPack().orElse(null)?.shaderPackOptions ?: return false
        val applied = options.optionValues
        return queue.any { (id, value) ->
            if (options.optionSet.isBooleanOption(id)) {
                value.toBoolean() != applied.getBooleanValueOrDefault(id)
            } else {
                value != applied.getStringValueOrDefault(id)
            }
        }
    }

    companion object {
        const val SHADER_PACKS_SCREEN = "net.irisshaders.iris.gui.screen.ShaderPackScreen"
        private val logger = LoggerFactory.getLogger("${PolyPlusConstants.ID}/iris-shaders")

        private var failed = false

        private val instance: IrisShaderBackend? by lazy { if (Mods.iris) IrisShaderBackend() else null }

        val blocked: Boolean
            get() = Mods.iris && Iris.getIrisConfig() == null

        val available: Boolean
            get() = get() != null

        fun get(): IrisShaderBackend? = if (failed || blocked) null else instance

        fun openBackendPrompt(parent: Screen?) = ClientPlatform.setScreen(
            Class.forName("net.irisshaders.iris.compat.sodium.config.ShaderPackScreenPlaceholder")
                .getConstructor(Screen::class.java)
                .newInstance(parent) as Screen,
        )

        fun <T> guard(fallback: T, block: (IrisShaderBackend) -> T): T {
            val backend = get() ?: return fallback
            return try {
                block(backend)
            } catch (t: Throwable) {
                failed = true
                logger.warn("Could not inspect Iris shader support", t)
                fallback
            }
        }
    }
}
