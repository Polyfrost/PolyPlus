package org.polyfrost.polyplus.client.gui.screens.settings

import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.nio.file.Path

//? if > 1.8.9 {
internal typealias Shaders = org.polyfrost.polyplus.compat.iris.IrisShaderBackend
//?} else {
/*internal typealias Shaders = CeraShaderBridge
*///?}

internal const val SHADERS_OFF = "(disabled)"

private val formattingCode = Regex("§.")
private val numericLabel = Regex(
    """[+−-]?(?:\p{Nd}+(?:[.,]\p{Nd}+)*|[.,]\p{Nd}+)(?:[eE][+−-]?\p{Nd}+)?(?:\s*(?:[%°×]\p{L}*|\p{L}+))?(?:\s*\[[+×−-]+])?""",
)

internal fun isNumericShaderLabel(label: String): Boolean = numericLabel.matches(formattingCode.replace(label, "").trim())

internal interface ShaderBackend {
    fun shaderPacksDir(): Path?
    fun refresh()
    fun packNames(): List<String>
    fun currentPackName(): String
    fun isReferencePack(name: String): Boolean = false
    fun setShaderPack(name: String)
    fun loadFailed(): Boolean = false
    fun install(files: List<Path>): List<Path> = files
    fun rootOptionsScreen(): ShaderConfigScreen?
    fun readEntries(screenRaw: Any): List<ShaderConfigEntry>
    fun saveRootScreen(rootRaw: Any)
    fun fullResetRootScreen(rootRaw: Any)
    fun cancelRootScreen(rootRaw: Any)
    fun isRootModified(rootRaw: Any): Boolean
}

internal sealed interface ShaderConfigEntry {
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
    private val bridge: ShaderBackend,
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
