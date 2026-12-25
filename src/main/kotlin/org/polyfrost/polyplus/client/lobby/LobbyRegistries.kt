package org.polyfrost.polyplus.client.lobby

//? if > 1.8.9 {
import net.fabricmc.fabric.api.event.registry.DynamicRegistries
import net.minecraft.client.Minecraft
import net.minecraft.core.HolderLookup
//? if < 1.21.4 {
/*import net.minecraft.core.Holder
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.tags.TagKey
*///?}
import net.minecraft.core.Registry
import net.minecraft.core.RegistryAccess
import net.minecraft.core.registries.Registries
//? if >= 26.1
import net.minecraft.core.registries.BuiltInRegistries
//? if >= 26.1
import net.minecraft.world.item.Items
import net.minecraft.resources.RegistryDataLoader
//? if >= 26.1
import net.minecraft.resources.ResourceKey
import net.minecraft.server.RegistryLayer
import net.minecraft.server.packs.PackResources
import net.minecraft.server.packs.PackType
import net.minecraft.server.packs.repository.ServerPacksSource
import net.minecraft.server.packs.resources.MultiPackResourceManager
import net.minecraft.tags.TagLoader
//? if >= 26.1 {
import java.util.concurrent.CompletableFuture
import net.minecraft.util.Util
//?}

class LobbyRegistries private constructor(
    val access: RegistryAccess.Frozen,
    //? if >= 1.21.4 {
    private val staticTags: List<Registry.PendingTags<*>>,
    //?} else {
    /*private val staticTags: List<() -> Unit>,
    *///?}
) {
    fun bindStaticTags() {
        if (Minecraft.getInstance().level != null) return
        //? if >= 1.21.4 {
        staticTags.forEach { it.apply() }
        //?} else {
        /*staticTags.forEach { it() }
        *///?}
        //? if >= 26.1
        runCatching { toleratingComponentFailures { BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(access) } }.onSuccess { it.forEach { c -> c.apply() } }.onFailure { LOBBY_LOGGER.warn("Lobby item components did not bind", it) }
    }

    companion object {
        //? if >= 26.1 {
        @JvmStatic
        // Mojang marks this API deprecated without a replacement, and vanilla still uses it
        @Suppress("DEPRECATION")
        fun componentsBound(): Boolean = Items.AIR.builtInRegistryHolder().areComponentsBound()

        /** From 26.1 on, items can't be made before a world or the lobby has loaded; setup over the title screen has neither */
        fun readyItems() {
            if (componentsBound()) return
            val mc = Minecraft.getInstance()
            CompletableFuture.supplyAsync({ load() }, Util.ioPool()).whenCompleteAsync({ registries, error ->
                if (error != null) LOBBY_LOGGER.warn("Setup can't show items", error)
                else if (!componentsBound()) registries.bindStaticTags()
            }, LobbyCompat.mainExecutor(mc))
        }

        private var skipBrokenComponents = false

        // one mod item pointing at data the lobby lacks would otherwise leave every item unbound
        fun <T> toleratingComponentFailures(block: () -> T): T {
            skipBrokenComponents = true
            try {
                return block()
            } finally {
                skipBrokenComponents = false
            }
        }

        @JvmStatic
        fun tolerateComponentFailure(key: ResourceKey<*>, error: RuntimeException): Boolean {
            if (!skipBrokenComponents) return false
            LOBBY_LOGGER.warn("Lobby left out the components of {}: {}", key, error.toString())
            return true
        }
        //?} else {
        /*@JvmStatic
        fun componentsBound(): Boolean = true

        fun readyItems() = Unit
        *///?}

        @Volatile
        private var vanillaOnly = false

        private val PRESETS = setOf(
            Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST,
            Registries.WORLD_PRESET,
            Registries.FLAT_LEVEL_GENERATOR_PRESET,
        )

        fun load(): LobbyRegistries {
            if (!vanillaOnly) {
                try {
                    return load(trustedPacks(), true)
                } catch (error: Throwable) {
                    vanillaOnly = true
                    LOBBY_LOGGER.warn("Lobby registries failed to load with mod data, retrying with vanilla data only", error)
                }
            }
            //? if >= 26.3 {
            return load(listOf(ServerPacksSource.createVanillaPackSource().fullResources()), false)
            //?} else {
            /*return load(listOf<PackResources>(ServerPacksSource.createVanillaPackSource()), false)
            *///?}
        }

        private fun trustedPacks(): List<PackResources> {
            val mc = Minecraft.getInstance()
            val packs = ServerPacksSource.createPackRepository(mc.gameDirectory.toPath().resolve("polyplus/lobby/datapacks"), mc.directoryValidator())
            packs.reload()
            packs.setSelected(listOf("vanilla"))
            return packs.openAllSelected()
        }

        private fun load(sources: List<PackResources>, full: Boolean): LobbyRegistries {
            return MultiPackResourceManager(PackType.SERVER_DATA, sources).use { resources ->
                val layers = RegistryLayer.createRegistryAccess()
                //? if < 1.21.4 {
                /*// Fabric only swaps its modded registries into WorldLoader, so the lobby has to ask for them itself
                val allWorldgen = DynamicRegistries.getDynamicRegistries()
                val worldgen = if (full) allWorldgen else allWorldgen.filter { it.key() !in PRESETS }
                val world = RegistryDataLoader.load(resources, layers.getAccessForLoading(RegistryLayer.WORLDGEN), worldgen)
                val dimensions = RegistryDataLoader.load(resources, layers.getAccessForLoading(RegistryLayer.DIMENSIONS), if (full) RegistryDataLoader.DIMENSION_REGISTRIES else emptyList())
                val merged = layers.replaceFrom(RegistryLayer.WORLDGEN, world).replaceFrom(RegistryLayer.DIMENSIONS, dimensions)
                val access = merged.compositeAccess()
                val shared = if (full) emptySet() else layers.getLayer(RegistryLayer.STATIC).registries().map { it.key() }.toList().toSet()
                LobbyRegistries(access, access.registries().filter { it.key() !in shared }.map { binder(resources, it) }.toList())
                *///?} else {
                val staticTags = TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC))
                // Fabric only swaps its modded registries into WorldLoader, so the lobby has to ask for them itself
                //? if >= 26.3 {
                val worldLayer = RegistryLayer.WORLD
                val allWorld = DynamicRegistries.getWorldRegistries()
                //?} else {
                /*val worldLayer = RegistryLayer.WORLDGEN
                // its replacement is missing from older Fabric API builds for 26.1 and 26.2
                @Suppress("DEPRECATION")
                val allWorld = DynamicRegistries.getDynamicRegistries()
                *///?}
                val worldRegistries = if (full) allWorld else allWorld.filter { it.key() !in PRESETS }
                val dimensionRegistries = if (full) RegistryDataLoader.DIMENSION_REGISTRIES else emptyList()
                val worldContext = layers.getAccessForLoading(worldLayer)
                val lookups: List<HolderLookup.RegistryLookup<*>> = TagLoader.buildUpdatedLookups(worldContext, staticTags)
                //? if >= 26.1
                val executor = Util.backgroundExecutor()
                //? if >= 26.1 {
                val world = RegistryDataLoader.load(resources, lookups, worldRegistries, executor).join()
                val dimensionContext = lookups + world.listRegistries().toList()
                val dimensions = RegistryDataLoader.load(resources, dimensionContext, dimensionRegistries, executor).join()
                //?} else {
                /*val world = RegistryDataLoader.load(resources, lookups, worldRegistries)
                val dimensionContext = lookups + world.listRegistries().toList()
                val dimensions = RegistryDataLoader.load(resources, dimensionContext, dimensionRegistries)
                *///?}
                val merged = layers.replaceFrom(worldLayer, world, dimensions)
                LobbyRegistries(merged.compositeAccess(), if (full) staticTags else emptyList())
                //?}
            }
        }

        //? if < 1.21.4 {
        /*private fun <T> binder(resources: ResourceManager, entry: RegistryAccess.RegistryEntry<T>): () -> Unit {
            val registry = entry.value()
            val loaded = TagLoader<Holder<T>>({ registry.getHolder(it) }, Registries.tagsDirPath(entry.key())).loadAndBuild(resources)
            val tags = loaded.entries.associate { TagKey.create(entry.key(), it.key) to it.value.toList() }
            return { registry.bindTags(tags) }
        }
        *///?}
    }
}
//?}
