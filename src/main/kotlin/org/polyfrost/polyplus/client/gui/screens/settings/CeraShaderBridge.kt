package org.polyfrost.polyplus.client.gui.screens.settings

//? if = 1.8.9 {
/*import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screen.Screen
import net.minecraft.client.resource.language.I18n
import org.polyfrost.polyplus.PolyPlusConstants
import org.polyfrost.polyplus.compat.Mods
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.slf4j.LoggerFactory
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.nio.file.Path
import kotlin.math.abs
*///?}

internal const val SHADERS_ENTRY_ID = "minecraft:shaders"
internal const val CERA_SHADER_OPTIONS_ID = "argentum:cera/shader_options"
internal const val CERA_SHADER_PACKS_ID = "argentum:cera/shader_packs"

//? if = 1.8.9 {
/*internal sealed interface ShaderConfigEntry {
    val name: String
    val description: List<String>
    val raw: Any

    sealed interface MutableEntry : ShaderConfigEntry {
        val isDefault: Boolean
        val isModified: Boolean
        fun resetToDefault()
    }

    class SubScreen(
        override val name: String,
        override val description: List<String>,
        override val raw: Any,
        val screen: ShaderConfigScreen,
    ) : ShaderConfigEntry

    class Fixed(
        override val name: String,
        val valueText: String,
        override val description: List<String>,
        override val raw: Any,
    ) : ShaderConfigEntry

    class Switch(
        override val name: String,
        val valueText: String,
        override val description: List<String>,
        override val raw: Any,
        override val isDefault: Boolean,
        override val isModified: Boolean,
        val isProfile: Boolean,
        val choices: Choices?,
        private val onNext: () -> Unit,
        private val onPrev: () -> Unit,
        private val onReset: () -> Unit,
    ) : MutableEntry {
        fun next() = ClientPlatform.runOnMainSync(onNext)
        fun prev() = ClientPlatform.runOnMainSync(onPrev)
        override fun resetToDefault() = ClientPlatform.runOnMainSync(onReset)
    }

    class Choices(val labels: List<String>, val selected: Int, private val onSelect: (Int) -> Unit) {
        fun select(index: Int) = ClientPlatform.runOnMainSync {
            if (index in labels.indices && index != selected) onSelect(index)
        }
    }

    class Toggle(
        override val name: String,
        override val description: List<String>,
        override val raw: Any,
        override val isDefault: Boolean,
        override val isModified: Boolean,
        val checked: Boolean,
        private val onSet: (Boolean) -> Unit,
        private val onReset: () -> Unit,
    ) : MutableEntry {
        fun set(value: Boolean) = ClientPlatform.runOnMainSync { onSet(value) }
        override fun resetToDefault() = ClientPlatform.runOnMainSync(onReset)
    }

    class Slider(
        override val name: String,
        val valueText: String,
        override val description: List<String>,
        override val raw: Any,
        override val isDefault: Boolean,
        override val isModified: Boolean,
        val progress: Float,
        private val onSet: (Float) -> Float,
        private val onReset: () -> Unit,
    ) : MutableEntry {
        fun set(value: Float): Float = ClientPlatform.runOnMainSync { onSet(value) }
        override fun resetToDefault() = ClientPlatform.runOnMainSync(onReset)
    }
}

internal class ShaderConfigScreen(
    val title: String,
    val columnsHint: Int,
    private val raw: Any,
    private val isRoot: Boolean,
    private val bridge: CeraShaderBridge,
) {
    internal val identity: Any get() = raw

    fun sameRoot(other: ShaderConfigScreen?): Boolean = raw === other?.raw

    fun entries(): List<ShaderConfigEntry> = ClientPlatform.runOnMainSync { bridge.readEntries(raw) }

    fun save() {
        if (isRoot) ClientPlatform.runOnMainSync { bridge.saveRootScreen(raw) }
    }

    fun fullReset() {
        if (isRoot) ClientPlatform.runOnMainSync { bridge.fullResetRootScreen(raw) }
    }

    fun cancel() {
        if (isRoot) ClientPlatform.runOnMainSync { bridge.cancelRootScreen(raw) }
    }

    fun isModified(): Boolean = isRoot && ClientPlatform.runOnMainSync { bridge.isRootModified(raw) }
}

internal class CeraShaderBridge private constructor() {
    private val getShaderEngine: Method = Minecraft::class.java.getMethod("cera\$getShaderEngine")
    private val engineClass = Class.forName("dev.rdh.cera.modules.shaders.CeraShaderEngine")
    private val shaderPacksMethod: Method = engineClass.getMethod("shaderPacks")
    private val configScreenMethod: Method = engineClass.getMethod("configScreen")
    private val scheduleReloadMethod: Method = engineClass.getMethod("scheduleShaderPackReload")

    private val managerClass = Class.forName("com.ventooth.swansong.resources.ShaderPackManager")
    private val getShaderPacksDir: Method = managerClass.getMethod("getShaderPacksDir")
    private val refreshShaderPackNames: Method = managerClass.getMethod("refreshShaderPackNames")
    private val getShaderPackNames: Method = managerClass.getMethod("getShaderPackNames")
    private val getCurrentShaderPackName: Method = managerClass.getMethod("getCurrentShaderPackName")
    private val setShaderPackByName: Method = managerClass.getMethod("setShaderPackByName", String::class.java)
    private val isReferencePack: Method = managerClass.getMethod("isReferencePack", String::class.java)
    private val saveShaderSettings: Method = managerClass.getMethod("saveShaderSettings")

    private val ceraClass = Class.forName("dev.rdh.cera.Cera")
    private val ceraConfigField: Field = ceraClass.getField("CONFIG")
    private val ceraStorageField: Field = ceraClass.getField("CONFIG_STORAGE")
    private val storageSave: Method = Class.forName("dev.rdh.argentum.api.config.JsonOptionStorage").getMethod("save")

    private val configClass = Class.forName("dev.rdh.cera.CeraConfig")
    private val renderQualityField: Field = configClass.getField("renderQuality")
    private val shadowQualityField: Field = configClass.getField("shadowQuality")
    private val handDepthField: Field = configClass.getField("handDepth")

    private val shaderPacksScreenClass: Class<*>? = runCatching { Class.forName(SHADER_PACKS_SCREEN) }.getOrNull()
    private val shaderPacksParentField: Field? = shaderPacksScreenClass?.runCatching { getDeclaredField("parent").apply { isAccessible = true } }?.getOrNull()

    private val entryClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry")
    private val entryOptionName: Method = entryClass.getMethod("optionName")
    private val entryValueName: Method = entryClass.getMethod("valueName")
    private val entryDescription: Method = entryClass.getMethod("description")

    private val screenEntryClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Screen")
    private val screenTitle: Method = screenEntryClass.getMethod("screenTitle")
    private val screenEntries: Method = screenEntryClass.getMethod("entries")
    private val screenColumnsHint: Method = screenEntryClass.getMethod("columnsHint")

    private val rootScreenClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$RootScreen")
    private val rootSave: Method = rootScreenClass.getMethod("save")
    private val rootFullReset: Method = rootScreenClass.getMethod("fullReset")
    private val rootCancel: Method = rootScreenClass.getMethod("cancel")
    private val rootIsModified: Method = rootScreenClass.getMethod("isModified")

    private val mutableClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Mutable")
    private val mutableResetToDefault: Method = mutableClass.getMethod("resetToDefault")
    private val mutableIsDefault: Method = mutableClass.getMethod("isDefault")
    private val mutableIsModified: Method = mutableClass.getMethod("isModified")

    private val fixedClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Fixed")
    private val switchableClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Switchable")
    private val profileClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Profile")
    private val switchNext: Method = switchableClass.getMethod("nextValue")
    private val switchPrev: Method = switchableClass.getMethod("prevValue")

    private val toggleableClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Toggleable")
    private val toggleSet: Method = toggleableClass.getMethod("setValue", Boolean::class.javaPrimitiveType)
    private val toggleGet: Method = toggleableClass.getMethod("getValue")

    private val draggableClass = Class.forName("com.ventooth.swansong.shader.config.ConfigEntry\$Draggable")
    private val dragSet: Method = draggableClass.getMethod("setValue", Float::class.javaPrimitiveType)
    private val dragGet: Method = draggableClass.getMethod("getValue")

    private fun engine(): Any? = getShaderEngine.invoke(Minecraft.getInstance())

    private fun manager(): Any? = engine()?.let { shaderPacksMethod.invoke(it) }

    fun shaderPacksDir(): Path? = manager()?.let { getShaderPacksDir.invoke(it) as? Path }

    fun refresh() {
        manager()?.let { refreshShaderPackNames.invoke(it) }
    }

    fun packNames(): List<String> {
        val raw = manager()?.let { getShaderPackNames.invoke(it) as? List<*> }.orEmpty()
        return raw.filterIsInstance<String>().filter { it != DISABLED_NAME }
    }

    fun currentPackName(): String =
        (manager()?.let { getCurrentShaderPackName.invoke(it) as? String }) ?: DISABLED_NAME

    fun isReferencePack(name: String): Boolean =
        manager()?.let { isReferencePack.invoke(it, name) as? Boolean } ?: false

    fun setShaderPack(name: String) {
        manager()?.let { setShaderPackByName.invoke(it, name) }
    }

    fun rootOptionsScreen(): ShaderConfigScreen? {
        val root = engine()?.let { configScreenMethod.invoke(it) } ?: return null
        val title = (screenTitle.invoke(root) as? String)?.ifBlank { null }
            ?: translateOr("gui.swansong.shaders.root.title", "Shader Options")
        val cols = (screenColumnsHint.invoke(root) as? Int ?: 2).coerceAtLeast(1)
        return ShaderConfigScreen(title, cols, root, isRoot = true, bridge = this)
    }

    fun parentOf(screen: Screen): Screen? =
        if (shaderPacksScreenClass?.isInstance(screen) == true) {
            runCatching { shaderPacksParentField?.get(screen) as? Screen }.getOrNull()
        } else {
            null
        }

    fun qualityRows(): List<SettingRow> {
        val config = ceraConfigField.get(null) ?: return emptyList()
        return listOf(
            choiceRow(
                key = "cera.options.render_quality",
                label = translateOr("cera.options.render_quality.name", "Render Quality"),
                values = QUALITIES,
                current = renderQualityField.getFloat(config),
            ) { chosen ->
                renderQualityField.setFloat(config, chosen)
                saveCeraConfig()
            },
            choiceRow(
                key = "cera.options.shadow_quality",
                label = translateOr("cera.options.shadow_quality.name", "Shadow Quality"),
                values = QUALITIES,
                current = shadowQualityField.getFloat(config),
            ) { chosen ->
                shadowQualityField.setFloat(config, chosen)
                saveCeraConfig()
                engine()?.let { scheduleReloadMethod.invoke(it) }
            },
            choiceRow(
                key = "cera.options.hand_depth",
                label = translateOr("cera.options.hand_depth.name", "Hand Depth"),
                values = HAND_DEPTHS,
                current = handDepthField.getFloat(config),
            ) { chosen ->
                handDepthField.setFloat(config, chosen)
                saveCeraConfig()
            },
        )
    }

    private fun choiceRow(
        key: String,
        label: String,
        values: FloatArray,
        current: Float,
        onSelect: (Float) -> Unit,
    ): SettingRow {
        val labels = values.map { formatQuality(it) }
        val selected = values.indices.minByOrNull { abs(values[it] - current) } ?: 0
        return SettingRow(
            key = key,
            label = label,
            hint = "Applies immediately.",
            kind = SettingKind.Choice(labels, selected) { idx ->
                values.getOrNull(idx)?.let(onSelect)
            },
        )
    }

    private fun formatQuality(value: Float): String =
        if (value == value.toInt().toFloat()) "${value.toInt()}.0x" else "${value}x"

    private fun saveCeraConfig() {
        ceraStorageField.get(null)?.let { storageSave.invoke(it) }
    }

    internal fun readEntries(screenRaw: Any): List<ShaderConfigEntry> {
        val rawList = screenEntries.invoke(screenRaw) as? List<*> ?: return emptyList()
        return rawList.mapNotNull { entry ->
            if (entry == null) return@mapNotNull null
            val name = (entryOptionName.invoke(entry) as? String).orEmpty().packLabel()
            val desc = (entryDescription.invoke(entry) as? List<*>)?.filterIsInstance<String>().orEmpty()
            if (screenEntryClass.isInstance(entry)) {
                val title = (screenTitle.invoke(entry) as? String)?.packLabel()?.ifBlank { null } ?: name
                val cols = (screenColumnsHint.invoke(entry) as? Int ?: 2).coerceAtLeast(1)
                return@mapNotNull ShaderConfigEntry.SubScreen(
                    name = name,
                    description = desc,
                    raw = entry,
                    screen = ShaderConfigScreen(title, cols, entry, isRoot = false, bridge = this),
                )
            }
            fun valueText() = (entryValueName.invoke(entry) as? String).orEmpty().packLabel()
            val isSwitch = switchableClass.isInstance(entry)
            val isSlider = draggableClass.isInstance(entry)
            val choices = if (isSwitch || isSlider) {
                runCatching { switchChoices(entry) }.getOrNull()
            } else {
                null
            }
            val namedSlider = isSlider && choices?.labels?.any { !isNumericLabel(it) } == true
            when {
                fixedClass.isInstance(entry) -> ShaderConfigEntry.Fixed(name, valueText(), desc, entry)
                choices?.labels?.size == 1 -> ShaderConfigEntry.Fixed(name, choices.labels.single(), desc, entry)
                isSwitch || namedSlider -> ShaderConfigEntry.Switch(
                    name = name,
                    valueText = valueText(),
                    description = desc,
                    raw = entry,
                    isDefault = mutableIsDefault.invoke(entry) as Boolean,
                    isModified = mutableIsModified.invoke(entry) as Boolean,
                    isProfile = profileClass.isInstance(entry),
                    choices = choices,
                    onNext = { if (isSwitch) switchNext.invoke(entry) },
                    onPrev = { if (isSwitch) switchPrev.invoke(entry) },
                    onReset = { resetSwitch(entry, choices) },
                )
                toggleableClass.isInstance(entry) -> ShaderConfigEntry.Toggle(
                    name = name,
                    description = desc,
                    raw = entry,
                    isDefault = mutableIsDefault.invoke(entry) as Boolean,
                    isModified = mutableIsModified.invoke(entry) as Boolean,
                    checked = toggleGet.invoke(entry) as Boolean,
                    onSet = { toggleSet.invoke(entry, it) },
                    onReset = { mutableResetToDefault.invoke(entry) },
                )
                isSlider -> ShaderConfigEntry.Slider(
                    name = name,
                    valueText = valueText(),
                    description = desc,
                    raw = entry,
                    isDefault = mutableIsDefault.invoke(entry) as Boolean,
                    isModified = mutableIsModified.invoke(entry) as Boolean,
                    progress = (dragGet.invoke(entry) as Float).coerceIn(0f, 1f),
                    onSet = { (dragSet.invoke(entry, it.coerceIn(0f, 1f)) as Float).coerceIn(0f, 1f) },
                    onReset = { mutableResetToDefault.invoke(entry) },
                )
                else -> null
            }
        }
    }

    private val choiceClass by lazy { Class.forName("com.ventooth.swansong.shader.loader.config.ConfigChoice") }
    private val choiceOption by lazy { choiceClass.getDeclaredField("option").apply { isAccessible = true } }
    private val entryLocale by lazy {
        choiceClass.superclass.getDeclaredField("locale").apply { isAccessible = true }
    }
    private val localizedValues by lazy { entryLocale.type.getMethod("options") }
    private val optionClass by lazy { choiceOption.type }
    private val optionCount by lazy { optionClass.getMethod("getValueCount") }
    private val optionIndex by lazy { optionClass.getMethod("getValueIndex") }
    private val optionAt by lazy { optionClass.getMethod("getValueByIndex", Int::class.javaPrimitiveType) }
    private val setOptionIndex by lazy { optionClass.getMethod("setValueIndex", Int::class.javaPrimitiveType) }

    private val configProfile by lazy { Class.forName("com.ventooth.swansong.shader.loader.config.ConfigProfile") }
    private val profiles by lazy { configProfile.getDeclaredField("profiles").apply { isAccessible = true } }
    private val profileOptions by lazy { configProfile.getDeclaredField("allOptions").apply { isAccessible = true } }
    private val detectProfile by lazy {
        configProfile.getDeclaredMethod("detectProfile", Boolean::class.javaPrimitiveType).apply { isAccessible = true }
    }
    private val profileEntry by lazy { Class.forName(configProfile.name + "\$Profile") }
    private val profileLabel by lazy { profileEntry.getMethod("localizedName") }
    private val applyProfile by lazy { profileEntry.getMethod("apply", profileOptions.type) }

    private val optionFormatting = Regex("§.")
    private val numericOptionLabel = Regex(
        """[+−-]?(?:\p{Nd}+(?:[.,]\p{Nd}+)*|[.,]\p{Nd}+)(?:[eE][+−-]?\p{Nd}+)?(?:\s*(?:[%°×]\p{L}*|\p{L}+))?(?:\s*\[[+×−-]+])?""",
    )

    private fun isNumericLabel(label: String): Boolean =
        numericOptionLabel.matches(optionFormatting.replace(label, "").trim())

    private fun switchChoices(entry: Any): ShaderConfigEntry.Choices? {
        if (configProfile.isInstance(entry)) {
            val presets = profiles.get(entry) as? List<*> ?: return null
            val labels = presets.map { profileLabel.invoke(it).toString().packLabel() }
            return ShaderConfigEntry.Choices(labels, detectProfile.invoke(entry, false) as Int) { index ->
                applyProfile.invoke(presets[index], profileOptions.get(entry))
            }
        }
        if (!choiceClass.isInstance(entry)) return null
        val option = choiceOption.get(entry)
        val translations = localizedValues.invoke(entryLocale.get(entry)) as? Map<*, *>
        val labels = List(optionCount.invoke(option) as Int) { index ->
            val value = optionAt.invoke(option, index).toString()
            (translations?.get(value) as? String ?: value).packLabel()
        }
        return ShaderConfigEntry.Choices(labels, optionIndex.invoke(option) as Int) { index ->
            setOptionIndex.invoke(option, index)
        }
    }

    private fun resetSwitch(entry: Any, choices: ShaderConfigEntry.Choices?) {
        if (choices != null && configProfile.isInstance(entry)) {
            val index = detectProfile.invoke(entry, true) as Int
            if (index in choices.labels.indices) {
                choices.select(index)
                return
            }
        }
        mutableResetToDefault.invoke(entry)
    }

    private fun String.packLabel(): String {
        var label = this
        while (label.startsWith("Format error: ")) {
            label = label.removePrefix("Format error: ")
        }
        return label
    }

    internal fun saveRootScreen(rootRaw: Any) {
        rootSave.invoke(rootRaw)
        manager()?.let { saveShaderSettings.invoke(it) }
    }

    internal fun fullResetRootScreen(rootRaw: Any) {
        rootFullReset.invoke(rootRaw)
        saveRootScreen(rootRaw)
    }

    internal fun cancelRootScreen(rootRaw: Any) {
        rootCancel.invoke(rootRaw)
    }

    internal fun isRootModified(rootRaw: Any): Boolean =
        rootIsModified.invoke(rootRaw) as? Boolean ?: false

    companion object {
        const val DISABLED_NAME = "(disabled)"
        const val SHADER_PACKS_SCREEN = "dev.rdh.cera.modules.shaders.ShaderPacksScreen"
        private val QUALITIES = floatArrayOf(0.5f, 0.7f, 1.0f, 1.5f, 2.0f)
        private val HAND_DEPTHS = floatArrayOf(0.5f, 1.0f, 2.0f)
        private val logger = LoggerFactory.getLogger("${PolyPlusConstants.ID}/cera-shaders")

        private var failed = false

        private val instance: CeraShaderBridge? by lazy {
            if (!Mods.cera) return@lazy null
            runCatching { CeraShaderBridge() }.onFailure { fail(it) }.getOrNull()
        }

        val available: Boolean
            get() = get() != null

        fun get(): CeraShaderBridge? = if (failed) null else instance

        fun <T> guard(fallback: T, block: (CeraShaderBridge) -> T): T {
            val bridge = get() ?: return fallback
            return try {
                block(bridge)
            } catch (t: Throwable) {
                fail(t)
                fallback
            }
        }

        private fun fail(t: Throwable) {
            if (failed) return
            failed = true
            logger.warn("Could not inspect Cera shader support", t)
        }

        private fun translateOr(key: String, fallback: String): String {
            val translated = runCatching { I18n.translate(key) }.getOrNull()
            return if (translated.isNullOrBlank() || translated == key) fallback else translated
        }
    }
}
*///?} else {
internal object CeraShaderBridge {
    val available: Boolean get() = false
}
//?}
