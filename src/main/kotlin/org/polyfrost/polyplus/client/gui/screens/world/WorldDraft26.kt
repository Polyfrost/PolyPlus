package org.polyfrost.polyplus.client.gui.screens.world

//? if > 1.8.9 {
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
//? if >= 26.3 {
import com.mojang.blaze3d.Blaze3D
//?} elif >= 1.21.11 {
/*import net.minecraft.util.Util
*///?} else {
/*import net.minecraft.Util
*///?}
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.AlertScreen
import net.minecraft.client.gui.screens.BackupConfirmScreen
import net.minecraft.client.gui.screens.ConfirmScreen
import net.minecraft.client.gui.screens.CreateFlatWorldScreen
import net.minecraft.client.gui.screens.DirectJoinServerScreen
import net.minecraft.client.gui.screens.PresetFlatWorldScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.components.toasts.SystemToast
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.EditWorldScreen
import net.minecraft.client.gui.screens.worldselection.OptimizeWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState
import net.minecraft.client.multiplayer.resolver.ServerAddress
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.FlatLevelGeneratorPresetTags
import net.minecraft.world.Difficulty
import net.minecraft.world.flag.FeatureFlags
import net.minecraft.world.item.Items
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings
//? if >= 1.21.11 {
import net.minecraft.util.FileUtil
import net.minecraft.world.level.gamerules.GameRule
import net.minecraft.world.level.gamerules.GameRuleType
import net.minecraft.world.level.gamerules.GameRules
//?} else {
/*import net.minecraft.FileUtil
import net.minecraft.world.level.GameRules
*///?}
import net.minecraft.world.level.storage.LevelResource
import net.minecraft.world.level.storage.LevelSummary
import org.apache.logging.log4j.LogManager
import org.polyfrost.compose.backend.asComposeImageBitmap
import org.polyfrost.compose.render.PolyBitmap
import org.apache.commons.io.FileUtils
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import org.polyfrost.polyplus.client.utils.ClientPlatform
import java.io.IOException
import java.nio.file.Files
import java.nio.file.Path

private val LOGGER = LogManager.getLogger("PolyPlus/WorldDraft")
private const val VANILLA_PACK = "vanilla"

internal fun bindVanilla(screen: Screen) {
    //? if < 1.21.11 {
    /*val mc = Minecraft.getInstance()
    screen.minecraft = mc
    screen.font = mc.font
    *///?}
}

private fun openPath(path: Path) {
    //? if >= 26.3 {
    Blaze3D.openPath(path)
    //?} else {
    /*Util.getPlatform().openPath(path)
    *///?}
}

internal class WorldDraft26(private val screen: CreateWorldScreen) : WorldDraft {
    private val ui: WorldCreationUiState = screen.uiState
    private val tick = mutableIntStateOf(0)

    init {
        bindVanilla(screen)
        val name = readableDefaultName(ui.name)
        if (name != ui.name) ui.setName(name)
        ui.addListener { tick.intValue++ }
    }

    private inline fun <T> read(block: () -> T): T {
        tick.intValue
        return block()
    }

    override val sections: Set<WorldSection> = WorldSection.entries.toSet()

    override val recreated: Boolean get() = screen.recreated

    override var name: String
        get() = read { ui.name }
        set(value) = ui.setName(value)

    override val folder: String get() = read { ui.targetFolder }

    override var seed: String
        get() = read { ui.seed }
        set(value) = ui.setSeed(value)

    override val gameModes: List<WorldGameMode>
        get() = read { if (ui.isDebug) listOf(WorldGameMode.Spectator) else listOf(WorldGameMode.Survival, WorldGameMode.Hardcore, WorldGameMode.Creative) }

    override var gameMode: WorldGameMode
        get() = read {
            when (ui.gameMode) {
                WorldCreationUiState.SelectedGameMode.HARDCORE -> WorldGameMode.Hardcore
                WorldCreationUiState.SelectedGameMode.CREATIVE -> WorldGameMode.Creative
                WorldCreationUiState.SelectedGameMode.DEBUG -> WorldGameMode.Spectator
                else -> WorldGameMode.Survival
            }
        }
        set(value) {
            val mode = when (value) {
                WorldGameMode.Survival -> WorldCreationUiState.SelectedGameMode.SURVIVAL
                WorldGameMode.Hardcore -> WorldCreationUiState.SelectedGameMode.HARDCORE
                WorldGameMode.Creative -> WorldCreationUiState.SelectedGameMode.CREATIVE
                WorldGameMode.Spectator -> return
            }
            ui.setGameMode(mode)
        }

    override val gameModeLocked: Boolean get() = read { ui.isDebug }

    override var difficulty: WorldDifficulty
        get() = read { if (ui.isDebug) WorldDifficulty.Peaceful else WorldDifficulty.entries[ui.difficulty.ordinal.coerceIn(0, WorldDifficulty.entries.size - 1)] }
        set(value) = ui.setDifficulty(Difficulty.entries[value.ordinal])

    override val difficultyLocked: Boolean get() = read { ui.isHardcore || ui.isDebug }

    override val gameRulesLocked: Boolean get() = read { ui.isDebug }

    override var allowCommands: Boolean
        get() = read { ui.isAllowCommands }
        set(value) = ui.setAllowCommands(value)

    override val allowCommandsLocked: Boolean get() = read { ui.isDebug || ui.isHardcore }

    override var bonusChest: Boolean
        get() = read { ui.isBonusChest }
        set(value) = ui.setBonusChest(value)

    override val bonusChestLocked: Boolean get() = read { ui.isHardcore || ui.isDebug }

    override var generateStructures: Boolean
        get() = read { ui.isGenerateStructures }
        set(value) = ui.setGenerateStructures(value)

    override val generateStructuresLocked: Boolean get() = read { ui.isDebug }

    private fun option(entry: WorldCreationUiState.WorldTypeEntry): WorldTypeOption {
        //? if >= 1.21.11 {
        val id = entry.preset()?.unwrapKey()?.map { it.identifier().toString() }?.orElse(null) ?: "custom"
        //?} else {
        /*val id = entry.preset()?.unwrapKey()?.map { it.location().toString() }?.orElse(null) ?: "custom"
        *///?}
        return WorldTypeOption(id, PauseText.of(entry.describePreset()))
    }

    private fun entries(): List<WorldCreationUiState.WorldTypeEntry> {
        val list = ui.normalPresetList.toMutableList()
        if (ui.worldType !in list) list.add(ui.worldType)
        return list
    }

    private fun extraEntries(): List<WorldCreationUiState.WorldTypeEntry> {
        val normal = entries()
        return ui.altPresetList.filter { it !in normal }
    }

    override val worldTypes: List<WorldTypeOption> get() = read { entries().map(::option) }

    override val extraWorldTypes: List<WorldTypeOption> get() = read { extraEntries().map(::option) }

    override var worldType: WorldTypeOption
        get() = read { option(ui.worldType) }
        set(value) {
            val entry = (entries() + extraEntries()).firstOrNull { option(it).id == value.id } ?: return
            if (entry.preset() != null) ui.setWorldType(entry)
        }

    override val worldTypeLocked: Boolean get() = read { ui.worldType.preset() == null }

    override val canCustomizeType: Boolean get() = read { !ui.isDebug && ui.presetEditor != null }

    override fun customizeType() {
        val editor = ui.presetEditor ?: return
        ClientPlatform.setScreen(editor.createEditScreen(screen, ui.settings))
    }

    override fun editRules(): WorldRules = WorldRules26(ui)

    override val dataPackCount: Int
        get() = read { ui.settings.dataConfiguration().dataPacks().enabled.count { it != VANILLA_PACK } }

    override val experimental: Boolean
        get() = read { FeatureFlags.isExperimental(ui.settings.dataConfiguration().enabledFeatures()) }

    override fun openDataPacks() = screen.openDataPackSelectionScreen(ui.settings.dataConfiguration())

    override fun openExperiments() = screen.openExperimentsScreen(ui.settings.dataConfiguration())

    override fun create() = screen.onCreate()

    override fun cancel() = screen.popScreen()

    override fun useVanilla() = WorldRoutes.openVanilla(screen)
}

//? if >= 1.21.11 {
private class WorldRules26(private val ui: WorldCreationUiState) : WorldRules {
    private val copy: GameRules = ui.gameRules.copy(ui.settings.dataConfiguration().enabledFeatures())
    private val byId = LinkedHashMap<String, GameRule<Any>>()

    override val rules: List<WorldRule>

    init {
        // each rule is only read and written with values of its own type
        @Suppress("UNCHECKED_CAST")
        val all = copy.availableRules().toList().map { it as GameRule<Any> }
        rules = all
            .sortedWith(compareBy({ it.category().descriptionId.toString() }, { PauseText.translate(it.descriptionId) }))
            .map { rule ->
                byId[rule.id()] = rule
                val description = Component.translatable(rule.descriptionId + ".description")
                WorldRule(
                    id = rule.id(),
                    label = PauseText.translate(rule.descriptionId),
                    description = if (ComponentUtils.isTranslationResolvable(description)) PauseText.of(description) else null,
                    category = PauseText.of(rule.category().label()),
                    kind = if (rule.gameRuleType() == GameRuleType.BOOL) WorldRuleKind.Toggle else WorldRuleKind.Number,
                    defaultValue = rule.serialize(rule.defaultValue()),
                )
            }
    }

    override fun value(rule: WorldRule): String = byId[rule.id]?.let { copy.getAsString(it) } ?: rule.defaultValue

    override fun accepts(rule: WorldRule, value: String): Boolean =
        byId[rule.id]?.deserialize(value)?.result()?.isPresent == true

    override fun set(rule: WorldRule, value: String): Boolean {
        val key = byId[rule.id] ?: return false
        val parsed = key.deserialize(value).result().orElse(null) ?: return false
        copy.set(key, parsed, null)
        return true
    }

    override fun apply() = ui.setGameRules(copy)
}
//?} else {
/*private class WorldRules26(private val ui: WorldCreationUiState) : WorldRules {
    private val copy: GameRules = ui.gameRules.copy()
    private val toggles = HashMap<String, GameRules.Key<GameRules.BooleanValue>>()
    private val numbers = HashMap<String, Pair<GameRules.Key<GameRules.IntegerValue>, GameRules.Type<GameRules.IntegerValue>>>()

    override val rules: List<WorldRule>

    init {
        val found = ArrayList<WorldRule>()
        fun add(key: GameRules.Key<*>, kind: WorldRuleKind, defaultValue: String) {
            val description = Component.translatable(key.descriptionId + ".description")
            found += WorldRule(
                id = key.id,
                label = PauseText.translate(key.descriptionId),
                description = if (ComponentUtils.isTranslationResolvable(description)) PauseText.of(description) else null,
                category = PauseText.translate(key.category.descriptionId),
                kind = kind,
                defaultValue = defaultValue,
            )
        }
        val visitor = object : GameRules.GameRuleTypeVisitor {
            override fun visitBoolean(key: GameRules.Key<GameRules.BooleanValue>, type: GameRules.Type<GameRules.BooleanValue>) {
                toggles[key.id] = key
                add(key, WorldRuleKind.Toggle, type.createRule().serialize())
            }

            override fun visitInteger(key: GameRules.Key<GameRules.IntegerValue>, type: GameRules.Type<GameRules.IntegerValue>) {
                numbers[key.id] = key to type
                add(key, WorldRuleKind.Number, type.createRule().serialize())
            }
        }
        GameRules.visitGameRuleTypes(visitor)
        val categories = HashMap<String, String>()
        (toggles.values + numbers.values.map { it.first }).forEach { categories[it.id] = it.category.descriptionId }
        rules = found.sortedWith(compareBy({ categories[it.id] }, { it.label }))
    }

    override fun value(rule: WorldRule): String =
        toggles[rule.id]?.let { copy.getRule(it).serialize() }
            ?: numbers[rule.id]?.let { copy.getRule(it.first).serialize() }
            ?: rule.defaultValue

    override fun accepts(rule: WorldRule, value: String): Boolean {
        if (rule.id in toggles) return value.toBooleanStrictOrNull() != null
        val type = numbers[rule.id]?.second ?: return false
        return type.createRule().tryDeserialize(value)
    }

    override fun set(rule: WorldRule, value: String): Boolean {
        toggles[rule.id]?.let { key ->
            val parsed = value.toBooleanStrictOrNull() ?: return false
            copy.getRule(key).set(parsed, null)
            return true
        }
        val key = numbers[rule.id]?.first ?: return false
        return copy.getRule(key).tryDeserialize(value)
    }

    override fun apply() = ui.setGameRules(copy)
}
*///?}

internal class EditWorldDraft26(private val screen: EditWorldScreen) : EditWorldDraft {
    private val mc = Minecraft.getInstance()
    private val level = screen.levelAccess

    init {
        bindVanilla(screen)
    }

    //? if >= 26.1 {
    private val summary: LevelSummary? = runCatching { level.fixAndGetSummary() }.getOrNull()
    //?} else {
    /*private val summary: LevelSummary? = runCatching { level.getSummary(level.getDataTag()) }.getOrNull()
    *///?}

    private val rawName: String = summary?.levelName?.takeIf { it.isNotEmpty() } ?: screen.nameEdit.value

    override val name: String = PauseText.worldName(rawName, level.levelId)

    override val folder: String get() = level.levelId

    override val hasIcon: Boolean get() = level.iconFile.filter { Files.isRegularFile(it) }.isPresent

    override val icon: ImageBitmap? by lazy {
        val path = level.iconFile.filter { Files.isRegularFile(it) }.orElse(null) ?: return@lazy null
        try {
            PolyBitmap.decode(Files.readAllBytes(path))?.asComposeImageBitmap()
        } catch (error: IOException) {
            LOGGER.warn("Couldn't read icon for world {}", level.levelId, error)
            null
        }
    }

    override val lastPlayed: Long get() = summary?.lastPlayed ?: 0L

    override val hardcore: Boolean get() = summary?.isHardcore == true

    override val mode: String?
        get() = summary?.let {
            if (it.isHardcore) PauseText.translate("selectWorld.gameMode.hardcore")
            else PauseText.translate("selectWorld.gameMode.${it.gameMode.getName()}")
        }

    override val version: String? get() = summary?.worldVersionName?.let(PauseText::of)?.takeIf { it.isNotBlank() }

    override val commands: Boolean get() = summary?.hasCommands() == true

    override fun save(name: String) {
        if (name.isBlank()) return
        screen.onRename(if (name == this.name) rawName else name)
    }

    override fun cancel() = screen.callback.accept(false)

    override fun resetIcon() {
        level.iconFile.ifPresent { FileUtils.deleteQuietly(it.toFile()) }
    }

    override fun openFolder() = openPath(level.getLevelPath(LevelResource.ROOT))

    override fun backup() {
        val callback = screen.callback
        //? if >= 26.1 {
        EditWorldScreen.makeBackupAndShowToast(level).thenAcceptAsync({ callback.accept(!it) }, mc)
        //?} else {
        /*callback.accept(!EditWorldScreen.makeBackupAndShowToast(level))
        *///?}
    }

    override fun delete() {
        val callback = screen.callback
        try {
            level.deleteLevel()
        } catch (error: IOException) {
            SystemToast.onWorldDeleteFailure(mc, level.levelId)
            LOGGER.error("Failed to delete world {}", level.levelId, error)
        }
        callback.accept(true)
    }

    override fun openBackups() {
        val path = mc.levelSource.backupPath
        try {
            FileUtil.createDirectoriesSafe(path)
        } catch (_: IOException) {
            return
        }
        openPath(path)
    }

    override fun optimize() {
        val callback = screen.callback
        //? if >= 26.1 {
        val listener = BackupConfirmScreen.Listener { backup, eraseCache ->
            EditWorldScreen.conditionallyMakeBackupAndShowToast(backup, level).thenAcceptAsync({
                ClientPlatform.setScreen(OptimizeWorldScreen.create(mc, callback, mc.fixerUpper, level, eraseCache))
            }, mc)
        }
        //?} else {
        /*val listener = BackupConfirmScreen.Listener { backup, eraseCache ->
            if (backup) EditWorldScreen.makeBackupAndShowToast(level)
            ClientPlatform.setScreen(OptimizeWorldScreen.create(mc, callback, mc.fixerUpper, level, eraseCache))
        }
        *///?}
        ClientPlatform.setScreen(
            BackupConfirmScreen(
                { ClientPlatform.setScreen(screen) },
                listener,
                Component.translatable("optimizeWorld.confirm.title"),
                Component.translatable("optimizeWorld.confirm.description"),
                //? if >= 1.21.4
                Component.translatable("optimizeWorld.confirm.proceed"),
                true,
            ),
        )
    }
}

internal class DirectJoinDraft26(private val screen: DirectJoinServerScreen) : DirectJoinDraft {
    private val mc = Minecraft.getInstance()

    override val lastAddress: String get() = mc.options.lastMpIp

    override fun isValid(address: String): Boolean = ServerAddress.isValidAddress(address)

    override fun join(address: String) {
        screen.serverData.ip = address
        mc.options.lastMpIp = address
        mc.options.save()
        screen.callback.accept(true)
    }

    override fun cancel() = screen.callback.accept(false)
}

private fun keyId(key: ResourceKey<*>): String {
    //? if >= 1.21.11 {
    return key.identifier().toString()
    //?} else {
    /*return key.location().toString()
    *///?}
}

private fun keyName(key: ResourceKey<*>, prefix: String): String {
    //? if >= 1.21.11 {
    return PauseText.translate(key.identifier().toLanguageKey(prefix))
    //?} else {
    /*return PauseText.translate(key.location().toLanguageKey(prefix))
    *///?}
}

internal class FlatWorldDraft26(private val screen: CreateFlatWorldScreen) : FlatWorldDraft {
    private val parent: CreateWorldScreen = screen.parent
    private val registries = parent.uiState.settings.worldgenLoadContext()
    private val features = parent.uiState.settings.dataConfiguration().enabledFeatures()
    private var settings by mutableStateOf(screen.settings())

    private val visible by lazy {
        //? if >= 1.21.4 {
        val tagged = registries.lookupOrThrow(Registries.FLAT_LEVEL_GENERATOR_PRESET).getTagOrEmpty(FlatLevelGeneratorPresetTags.VISIBLE)
        //?} else {
        /*val tagged = registries.registryOrThrow(Registries.FLAT_LEVEL_GENERATOR_PRESET).getTagOrEmpty(FlatLevelGeneratorPresetTags.VISIBLE)
        *///?}
        tagged.filter { holder -> holder.value().settings().layersInfo.all { it.blockState.block.isEnabled(features) } }
    }

    private val presetSettings: Map<String, FlatLevelGeneratorSettings> by lazy {
        visible.map { it.value().settings() }.associateBy(::encode)
    }

    override val presets: List<FlatPreset> by lazy {
        visible.map { holder ->
            val preset = holder.value()
            FlatPreset(
                name = holder.unwrapKey().map { keyName(it, "flat_world_preset") }.orElse(PauseText.of(PresetFlatWorldScreen.UNKNOWN_PRESET)),
                item = BuiltInRegistries.ITEM.getKey(preset.displayItem().value()).toString(),
                biome = biomeName(preset.settings()),
                code = encode(preset.settings()),
            )
        }
    }

    override val layers: List<FlatLayer> get() = settings.layersInfo.asReversed().map { layer(it.blockState, it.height) }

    override val biome: String get() = biomeName(settings)

    override val code: String get() = encode(settings)

    private fun layer(state: BlockState, height: Int): FlatLayer {
        val item = when {
            state.block.asItem() != Items.AIR -> state.block.asItem()
            state.`is`(Blocks.WATER) -> Items.WATER_BUCKET
            state.`is`(Blocks.LAVA) -> Items.LAVA_BUCKET
            else -> Items.AIR
        }
        return FlatLayer(BuiltInRegistries.ITEM.getKey(item).toString(), PauseText.of(state.block.name), height)
    }

    private fun biomeName(source: FlatLevelGeneratorSettings): String =
        source.biome.unwrapKey().map { keyName(it, "biome") }.orElse("Unknown")

    private fun encode(source: FlatLevelGeneratorSettings): String {
        val layers = source.layersInfo.joinToString(",")
        val biome = source.biome.unwrapKey().map { keyId(it) }.orElse(null) ?: return layers
        return "$layers;$biome"
    }

    override fun removeLayer(index: Int) {
        val current = settings
        val list = current.layersInfo.toMutableList()
        val at = list.size - 1 - index
        if (at !in list.indices) return
        list.removeAt(at)
        settings = current.withBiomeAndLayers(list, current.structureOverrides(), current.biome).also { it.updateLayers() }
    }

    override fun usePreset(code: String) {
        settings = PresetFlatWorldScreen.fromString(
            registries.lookupOrThrow(Registries.BLOCK).filterFeatures(features),
            registries.lookupOrThrow(Registries.BIOME),
            registries.lookupOrThrow(Registries.STRUCTURE_SET),
            registries.lookupOrThrow(Registries.PLACED_FEATURE),
            code,
            presetSettings[code] ?: settings,
        )
    }

    override fun done() {
        screen.applySettings.accept(settings)
        ClientPlatform.setScreen(parent)
    }

    override fun cancel() = ClientPlatform.setScreen(parent)

    override fun useVanilla() {
        screen.setConfig(settings)
        WorldRoutes.openVanilla(screen)
    }
}

private val DANGER_TITLES = setOf("selectWorld.deleteQuestion", "selectServer.deleteQuestion")

internal fun confirmSpec(screen: ConfirmScreen): DialogSpec {
    val screen = screen
    val key = (screen.title.contents as? TranslatableContents)?.key
    val callback = screen.callback
    return DialogSpec(
        title = PauseText.of(screen.title),
        message = PauseText.of(screen.message),
        //~ if < 1.21.11 'ButtonComponent' -> 'Button'
        confirmLabel = PauseText.of(screen.yesButtonComponent),
        //~ if < 1.21.11 'ButtonComponent' -> 'Button'
        dismissLabel = PauseText.of(screen.noButtonComponent),
        danger = key in DANGER_TITLES,
        onResult = { callback.accept(it) },
    )
}

internal fun alertSpec(screen: AlertScreen): DialogSpec {
    val screen = screen
    val callback = screen.callback
    return DialogSpec(
        title = PauseText.of(screen.title),
        message = PauseText.of(screen.messageText),
        confirmLabel = PauseText.of(screen.okButton),
        dismissLabel = null,
        danger = false,
        onResult = { callback.run() },
    )
}
//?}
