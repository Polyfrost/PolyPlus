package org.polyfrost.polyplus.client.gui.screens.world

//? if = 1.8.9 {
/*import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import net.minecraft.SharedConstants
import net.minecraft.world.level.block.Blocks as VanillaBlocks
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screen.menu.world.CustomizeFlatWorldScreen
import net.minecraft.client.gui.screen.menu.world.CustomizeWorldScreen
import net.minecraft.client.gui.screen.menu.world.EditWorldScreen
import net.minecraft.client.resources.language.I18n
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.level.storage.LevelData
import net.minecraft.world.WorldSettings
import net.minecraft.world.level.GameType
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.gen.WorldGeneratorType
import net.minecraft.world.gen.chunk.FlatWorldGeneratorSettings
import net.minecraft.world.gen.chunk.FlatWorldLayer
import org.apache.commons.lang3.StringUtils
import org.polyfrost.oneconfig.api.platform.v1.DesktopHelper
import org.polyfrost.oneconfig.utils.v1.Multithreading
import org.polyfrost.polyplus.client.gui.pausescreen.PauseText
import org.polyfrost.polyplus.client.utils.ClientPlatform
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screen.menu.world.FlatWorldPresetsScreen
import net.minecraft.client.gui.screen.menu.world.FlatWorldPresetsScreen.FlatWorldPreset
import java.io.File
import java.util.Random

private val TYPE_IDS = mapOf(
    "default" to "minecraft:normal",
    "flat" to "minecraft:flat",
    "largeBiomes" to "minecraft:large_biomes",
    "amplified" to "minecraft:amplified",
    "customized" to "customized",
    "debug_all_block_states" to "minecraft:debug_all_block_states",
)

private fun typeOption(type: WorldGeneratorType): WorldTypeOption =
    WorldTypeOption(TYPE_IDS[type.getKey()] ?: type.getKey(), PauseText.translate(type.getTranslationKey()))

private object NoWorldRules : WorldRules {
    override val rules: List<WorldRule> = emptyList()
    override fun value(rule: WorldRule): String = rule.defaultValue
    override fun accepts(rule: WorldRule, value: String): Boolean = false
    override fun set(rule: WorldRule, value: String): Boolean = false
    override fun apply() {}
}

internal class WorldDraft189(private val screen: CreateWorldScreen) : WorldDraft {
    private val mc = Minecraft.getInstance()
    private var creating = false
    private var cheatsEnabled = false
    private var typeId by mutableIntStateOf(screen.generatorType)
    private var modeName by mutableStateOf(screen.gameModeName)
    private var commandsValue by mutableStateOf(screen.allowCommands)
    private var bonusChestValue by mutableStateOf(false)
    private var folderKey: String? = null
    private var folderValue = ""

    private val type: WorldGeneratorType get() = WorldGeneratorType.BY_ID[typeId] ?: WorldGeneratorType.DEFAULT

    private val debug: Boolean get() = type == WorldGeneratorType.DEBUG_ALL_BLOCK_STATES

    private val hardcore: Boolean get() = !debug && modeName == "hardcore"

    override val sections: Set<WorldSection> = setOf(
        WorldSection.Name,
        WorldSection.Seed,
        WorldSection.GameMode,
        WorldSection.AllowCommands,
        WorldSection.BonusChest,
        WorldSection.GenerateStructures,
        WorldSection.WorldType,
    )

    override val recreated: Boolean = screen.seed.isNotEmpty()

    override var name: String by mutableStateOf(readableDefaultName(screen.worldName))

    override val folder: String
        get() {
            val display = name
            if (display != folderKey) {
                folderKey = display
                folderValue = saveName(display)
            }
            return folderValue
        }

    private fun saveName(display: String): String {
        var folder = display.trim()
        for (c in SharedConstants.INVALID_FILE_CHARS) folder = folder.replace(c, '_')
        if (StringUtils.isEmpty(folder)) folder = readableDefaultName(I18n.get("selectWorld.newWorld"))
        return CreateWorldScreen.getWorldSaveName(mc.getWorldStorageSource(), folder)
    }

    override var seed: String by mutableStateOf(screen.seed)

    override val gameModes: List<WorldGameMode>
        get() = if (debug) listOf(WorldGameMode.Spectator) else listOf(WorldGameMode.Survival, WorldGameMode.Hardcore, WorldGameMode.Creative)

    override var gameMode: WorldGameMode
        get() = if (debug) {
            WorldGameMode.Spectator
        } else {
            when (modeName) {
                "hardcore" -> WorldGameMode.Hardcore
                "creative" -> WorldGameMode.Creative
                else -> WorldGameMode.Survival
            }
        }
        set(value) {
            if (debug) return
            val next = when (value) {
                WorldGameMode.Survival -> "survival"
                WorldGameMode.Hardcore -> "hardcore"
                WorldGameMode.Creative -> "creative"
                WorldGameMode.Spectator -> return
            }
            if (!cheatsEnabled) commandsValue = next == "creative"
            modeName = next
        }

    override val gameModeLocked: Boolean get() = debug

    override var difficulty: WorldDifficulty
        get() = WorldDifficulty.Normal
        set(_) {}

    override val difficultyLocked: Boolean get() = true

    override var allowCommands: Boolean
        get() = commandsValue && !hardcore
        set(value) {
            cheatsEnabled = true
            commandsValue = value
        }

    override val allowCommandsLocked: Boolean get() = debug || hardcore

    override var bonusChest: Boolean
        get() = bonusChestValue && !hardcore
        set(value) {
            bonusChestValue = value
        }

    override val bonusChestLocked: Boolean get() = debug || hardcore

    override var generateStructures: Boolean by mutableStateOf(screen.structures)

    override val generateStructuresLocked: Boolean get() = debug || type == WorldGeneratorType.CUSTOMIZED

    private fun shownTypes(): List<WorldGeneratorType> =
        WorldGeneratorType.BY_ID.filterNotNull().filter { it.isVisible() && it != WorldGeneratorType.DEBUG_ALL_BLOCK_STATES }

    override val worldTypes: List<WorldTypeOption>
        get() {
            val shown = shownTypes()
            val current = type
            val list = if (current !in shown && current != WorldGeneratorType.DEBUG_ALL_BLOCK_STATES) shown + current else shown
            return list.map(::typeOption)
        }

    override val extraWorldTypes: List<WorldTypeOption> = listOf(typeOption(WorldGeneratorType.DEBUG_ALL_BLOCK_STATES))

    override var worldType: WorldTypeOption
        get() = typeOption(type)
        set(value) {
            val next = WorldGeneratorType.BY_ID.filterNotNull().firstOrNull { typeOption(it).id == value.id } ?: return
            if (next.getId() == typeId) return
            typeId = next.getId()
            screen.generatorOptions = ""
        }

    override val worldTypeLocked: Boolean get() = false

    override val canCustomizeType: Boolean
        get() = type == WorldGeneratorType.FLAT || type == WorldGeneratorType.CUSTOMIZED

    override fun customizeType() {
        val options = screen.generatorOptions
        when (type) {
            WorldGeneratorType.FLAT -> ClientPlatform.setScreen(CustomizeFlatWorldScreen(screen, options))
            WorldGeneratorType.CUSTOMIZED -> ClientPlatform.setScreen(CustomizeWorldScreen(screen, options))
            else -> {}
        }
    }

    override fun editRules(): WorldRules = NoWorldRules

    override val dataPackCount: Int get() = 0

    override val experimental: Boolean get() = false

    override fun openDataPacks() {}

    override fun openExperiments() {}

    override fun create() {
        ClientPlatform.setScreen(null)
        if (creating) return
        creating = true
        var seedValue = Random().nextLong()
        val text = seed
        if (!StringUtils.isEmpty(text)) {
            try {
                val parsed = text.toLong()
                if (parsed != 0L) seedValue = parsed
            } catch (_: NumberFormatException) {
                seedValue = text.hashCode().toLong()
            }
        }
        val hardcore = hardcore
        val mode = GameType.byKey(if (debug) "spectator" else modeName)
        val settings = WorldSettings(seedValue, mode, generateStructures, hardcore, type)
        settings.setGeneratorOptions(screen.generatorOptions)
        if (bonusChestValue && !hardcore) settings.enableBonusChest()
        if (commandsValue && !hardcore) settings.enableCommands()
        mc.startGame(folder, name.trim().ifEmpty { folder }, settings)
    }

    override fun cancel() = ClientPlatform.setScreen(screen.parent)

    override fun useVanilla() {
        screen.worldName = name
        screen.seed = seed
        screen.structures = generateStructures
        screen.bonusChest = bonusChestValue
        screen.allowCommands = commandsValue
        screen.cheatsEnabled = cheatsEnabled
        if (!debug) {
            screen.generatorType = typeId
            screen.gameModeName = modeName
            screen.hardcore = hardcore
        }
        WorldRoutes.openVanilla(screen)
    }
}

internal class EditWorldDraft189(private val screen: EditWorldScreen) : EditWorldDraft {
    private val mc = Minecraft.getInstance()
    private val storage = mc.getWorldStorageSource()

    override val folder: String = screen.worldName

    private val data: LevelData? = runCatching { storage.getData(folder) }.getOrNull()

    private val rawName: String = data?.getName() ?: folder

    override val name: String = PauseText.worldName(rawName, folder)

    override val hasIcon: Boolean get() = false

    override val icon: ImageBitmap? get() = null

    override val lastPlayed: Long get() = data?.getLastPlayed() ?: 0L

    override val hardcore: Boolean get() = data?.isHardcore() == true

    override val mode: String?
        get() = data?.let {
            if (it.isHardcore()) PauseText.translate("selectWorld.gameMode.hardcore")
            else PauseText.translate("selectWorld.gameMode." + it.getDefaultGamemode().getKey())
        }

    override val version: String? get() = null

    override val commands: Boolean get() = data?.allowCommands() == true

    override val canResetIcon: Boolean get() = false

    override val canBackup: Boolean get() = false

    override val canOptimize: Boolean get() = false

    override fun save(name: String) {
        if (name.trim().isEmpty()) return
        storage.rename(folder, if (name == this.name) rawName.trim() else name.trim())
        ClientPlatform.setScreen(screen.parent)
    }

    override fun cancel() = ClientPlatform.setScreen(screen.parent)

    override fun resetIcon() {}

    override fun openFolder() {
        val dir = File(File(mc.gameDirectory, "saves"), folder)
        Multithreading.submit { DesktopHelper.open(dir) }
    }

    override fun backup() {}

    override fun openBackups() {}

    override fun optimize() {}

    override fun delete() {
        storage.flush()
        storage.delete(folder)
        ClientPlatform.setScreen(screen.parent)
    }
}

private fun itemId(item: Item?): String = item?.let { Item.REGISTRY.getKey(it)?.toString() } ?: "minecraft:air"

private fun biomeName(id: Int): String = Biome.byId(id)?.name ?: "Unknown"

internal class FlatWorldDraft189(private val screen: CustomizeFlatWorldScreen) : FlatWorldDraft {
    private val parent = screen.parent
    private val tick = mutableIntStateOf(0)
    private var settings = FlatWorldGeneratorSettings.of(screen.getGeneratorOptions())

    private inline fun <T> read(block: () -> T): T {
        tick.intValue
        return block()
    }

    override val layers: List<FlatLayer> get() = read { settings.getLayers().asReversed().map(::layer) }

    override val biome: String get() = read { biomeName(settings.getBiome()) }

    override val code: String get() = read { settings.toString() }

    override val presets: List<FlatPreset> by lazy {
        FlatWorldPresetsScreen.PRESETS.map { entry ->
            val preset = entry as FlatWorldPresetsScreen.FlatWorldPreset
            val parsed = FlatWorldGeneratorSettings.of(preset.presetLayers)
            FlatPreset(preset.presetName, itemId(preset.presetItem), biomeName(parsed.getBiome()), parsed.toString())
        }
    }

    private fun layer(layer: FlatWorldLayer): FlatLayer {
        val state = layer.getBlockState()
        val block = state.getBlock()
        val own: Item? = Item.byBlock(block)
        val item = when {
            own != null -> own
            block == VanillaBlocks.WATER || block == VanillaBlocks.FLOWING_WATER -> Items.WATER_BUCKET
            block == VanillaBlocks.LAVA || block == VanillaBlocks.FLOWING_LAVA -> Items.LAVA_BUCKET
            else -> null
        }
        val name = when {
            block == VanillaBlocks.AIR -> "Air"
            own != null -> ItemStack(own, 1, block.getMetadataFromState(state)).let { PauseText.of(own.getName(it), "${it.translationKey}.name") }
            else -> PauseText.of(block.getName(), "${block.translationKey}.name")
        }
        return FlatLayer(itemId(item), name, layer.getSize())
    }

    override fun removeLayer(index: Int) {
        val list = settings.getLayers()
        val at = list.size - 1 - index
        if (at !in list.indices) return
        list.removeAt(at)
        settings.processLayers()
        tick.intValue++
    }

    override fun usePreset(code: String) {
        settings = FlatWorldGeneratorSettings.of(code)
        tick.intValue++
    }

    override fun done() {
        parent.generatorOptions = settings.toString()
        ClientPlatform.setScreen(parent)
    }

    override fun cancel() = ClientPlatform.setScreen(parent)

    override fun useVanilla() {
        screen.setGeneratorOptions(settings.toString())
        WorldRoutes.openVanilla(screen)
    }
}
*///?}
