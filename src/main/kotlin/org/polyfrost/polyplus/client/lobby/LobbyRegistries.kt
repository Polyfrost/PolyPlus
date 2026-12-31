package org.polyfrost.polyplus.client.lobby

//? if > 1.8.9 {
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
//? if >= 26.1
import net.minecraft.util.Util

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
        *///?}

        @Volatile
        private var vanillaOnly = false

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

        // a client only ever gets the synchronized registries, so the lobby skips the far larger worldgen data of every mod
        private fun load(sources: List<PackResources>, full: Boolean): LobbyRegistries {
            return MultiPackResourceManager(PackType.SERVER_DATA, sources).use { resources ->
                val layers = RegistryLayer.createRegistryAccess()
                //? if < 1.21.4 {
                /*val world = RegistryDataLoader.load(resources, layers.getAccessForLoading(RegistryLayer.WORLDGEN), RegistryDataLoader.SYNCHRONIZED_REGISTRIES)
                val access = layers.replaceFrom(RegistryLayer.WORLDGEN, world).compositeAccess()
                val shared = if (full) emptySet() else layers.getLayer(RegistryLayer.STATIC).registries().map { it.key() }.toList().toSet()
                LobbyRegistries(access, access.registries().filter { it.key() !in shared }.map { binder(resources, it) }.toList())
                *///?} else {
                val staticTags = TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC))
                //? if >= 26.3 {
                val worldLayer = RegistryLayer.WORLD
                //?} else {
                /*val worldLayer = RegistryLayer.WORLDGEN
                *///?}
                val lookups: List<HolderLookup.RegistryLookup<*>> = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(worldLayer), staticTags)
                //? if >= 26.1 {
                val world = RegistryDataLoader.load(resources, lookups, RegistryDataLoader.SYNCHRONIZED_REGISTRIES, Util.backgroundExecutor()).join()
                //?} else {
                /*val world = RegistryDataLoader.load(resources, lookups, RegistryDataLoader.SYNCHRONIZED_REGISTRIES)
                *///?}
                val merged = layers.replaceFrom(worldLayer, world)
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
