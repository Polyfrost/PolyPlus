package org.polyfrost.polyplus.client.gui.onboarding.live

//? if > 1.8.9 {
import com.mojang.realmsclient.RealmsAvailability
import com.mojang.realmsclient.RealmsMainScreen
import com.mojang.realmsclient.dto.RealmsServer
import net.minecraft.SharedConstants
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.ConnectScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen
import net.minecraft.client.gui.screens.worldselection.WorldCreationContext
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.server.WorldLoader
import net.minecraft.server.packs.repository.PackRepository
import net.minecraft.server.packs.repository.ServerPacksSource
import net.minecraft.world.level.WorldDataConfiguration
import net.minecraft.world.level.levelgen.WorldGenSettings
import net.minecraft.world.level.levelgen.WorldOptions
import net.minecraft.world.level.levelgen.presets.WorldPresets
import org.polyfrost.polyplus.client.utils.ClientPlatform
import org.polyfrost.polyplus.mixin.client.access.RealmsMainScreenAccessor
import java.lang.ref.SoftReference
import java.lang.reflect.Field
import java.lang.reflect.Modifier
import java.util.Optional
import java.util.OptionalLong
import java.util.concurrent.CompletableFuture
//? if >= 1.21.4 {
import net.minecraft.client.gui.screens.worldselection.CreateWorldCallback
//?}
//? if >= 1.21.11 {
import net.minecraft.server.permissions.LevelBasedPermissionSet
import net.minecraft.util.Util
//?} else {
/*import net.minecraft.Util
*///?}

// Vanilla's own numbers for the pause menu and the inventory
internal const val FULL_WIDTH = 204
internal const val HALF_WIDTH = 98
internal const val GAME_MENU_PADDING_TOP = 50
internal const val GAME_MENU_TITLE_Y = 40
internal const val LINE_HEIGHT = 9
internal const val VERTICAL_ANCHOR = 0.25f
internal const val INVENTORY_TITLE_X = 97
internal const val LABEL_COLOR = -12566464
internal const val ATLAS_SIZE = 256
internal const val RECIPE_BUTTON_X = 104
internal const val RECIPE_BUTTON_Y = 22
internal const val RECIPE_BUTTON_WIDTH = 20
internal const val RECIPE_BUTTON_HEIGHT = 18
internal const val PLAYER_X0 = 26
internal const val PLAYER_Y0 = 8
internal const val PLAYER_X1 = 75
internal const val PLAYER_Y1 = 78
internal const val PLAYER_OFFSET_Y = 0.0625f
internal const val SWAY_SPEED = 0.9
internal const val SWAY_REACH = 1.2
internal const val NOD_SPEED = 0.6
internal const val NOD_BASE = -0.35
internal const val NOD_REACH = 0.25
internal const val NANOS_PER_SECOND = 1_000_000_000.0

internal val INWORLD_MENU_BACKGROUND = Identifier.withDefaultNamespace("textures/gui/inworld_menu_background.png")

@Suppress("UNCHECKED_CAST")
internal fun <T> absent(): T = null as T

internal object RenderScreenVanilla {
    // Holds a whole set of world registries, only worth keeping while there is room for it
    private var worldContext: SoftReference<CompletableFuture<WorldCreationContext>>? = null

    /** Starts loading what the create world screen needs, so its picture is ready when it's asked for */
    fun prepareWorlds(mc: Minecraft): CompletableFuture<WorldCreationContext> =
        worldContext?.get() ?: CompletableFuture.supplyAsync({ loadWorldContext(mc) }, Util.backgroundExecutor())
            .thenCompose { it }
            .also { worldContext = SoftReference(it) }

    fun worlds(mc: Minecraft): Screen? {
        val context = prepareWorlds(mc)
        if (!context.isDone || context.isCompletedExceptionally) return null
        return runCatching {
            val constructor = CreateWorldScreen::class.java.declaredConstructors
                .first { WorldCreationContext::class.java in it.parameterTypes }
                .apply { isAccessible = true }
            val args = constructor.parameterTypes.map { type -> worldArgument(type, mc, context.join()) }
            constructor.newInstance(*args.toTypedArray()) as Screen
        }.onFailure { RENDER_SCREEN_LOG.warn("[render-screen] could not build the create world screen", it) }.getOrNull()
    }

    private fun worldArgument(type: Class<*>, mc: Minecraft, context: WorldCreationContext): Any? = when (type) {
        Minecraft::class.java -> mc
        WorldCreationContext::class.java -> context
        Optional::class.java -> Optional.of(WorldPresets.NORMAL)
        OptionalLong::class.java -> OptionalLong.empty()
        Runnable::class.java -> Runnable {}
        //? if >= 26.1 {
        CreateWorldCallback::class.java -> CreateWorldCallback { _, _, _, _, _ -> false }
        //?} elif >= 1.21.4 {
        /*CreateWorldCallback::class.java -> CreateWorldCallback { _, _, _, _ -> false }
        *///?}
        else -> null
    }

    private fun loadWorldContext(mc: Minecraft): CompletableFuture<WorldCreationContext> = runCatching {
        val repository = PackRepository(ServerPacksSource(mc.directoryValidator()))
        val packs = WorldLoader.PackConfig(repository, WorldDataConfiguration.DEFAULT, false, true)
        //? if >= 1.21.11 {
        val config = WorldLoader.InitConfig(packs, Commands.CommandSelection.INTEGRATED, LevelBasedPermissionSet.GAMEMASTER)
        //?} else {
        /*val config = WorldLoader.InitConfig(packs, Commands.CommandSelection.INTEGRATED, GAMEMASTER_LEVEL)
        *///?}
        WorldLoader.load(
            config,
            { context ->
                //? if >= 26.3 {
                val dimensions = WorldPresets.createNormalWorldDimensions(context.datapackWorldRegistries())
                //?} else
                /*val dimensions = WorldPresets.createNormalWorldDimensions(context.datapackWorldgen())*/
                val settings = WorldGenSettings(WorldOptions.defaultWithRandomSeed(), dimensions)
                WorldLoader.DataLoadOutput(settings to context.dataConfiguration(), context.datapackDimensions())
            },
            { resources, reloadable, registries, cookie: Pair<WorldGenSettings, WorldDataConfiguration> ->
                resources.close()
                WorldCreationContext(cookie.first, registries, reloadable, cookie.second)
            },
            Util.backgroundExecutor(),
            mc,
        )
    }.getOrElse { CompletableFuture.failedFuture(it) }

    fun connecting(): Screen? = runCatching {
        val constructor = ConnectScreen::class.java.declaredConstructors
            .first { it.parameterTypes.contentEquals(arrayOf(Screen::class.java, Component::class.java)) }
            .apply { isAccessible = true }
        val screen = constructor.newInstance(null, Component.translatable("connect.failed")) as ConnectScreen
        ConnectScreen::class.java.declaredFields
            .firstOrNull { it.type == Long::class.javaPrimitiveType && !Modifier.isStatic(it.modifiers) }
            ?.apply { isAccessible = true }
            ?.setLong(screen, Long.MAX_VALUE)
        screen
    }.onFailure { RENDER_SCREEN_LOG.warn("[render-screen] could not build the connect screen", it) }.getOrNull()

    fun realms(): Screen? = runCatching { RenderScreenRealms.create() }
        .onFailure { RENDER_SCREEN_LOG.warn("[render-screen] could not build the Realms screen", it) }
        .getOrNull()

    private const val GAMEMASTER_LEVEL = 2
}

private class RenderScreenParent : Screen(Component.empty())

internal class RenderScreenRealms private constructor() : RealmsMainScreen(RenderScreenParent()) {
    override fun init() {
        super.init()
        val access = this as RealmsMainScreenAccessor
        access.`polyplus$serverList`().updateServersList(placeholderRealms())
        access.`polyplus$refreshListAndLayout`()
    }

    override fun triggerImmediateNarration(onlyChanged: Boolean) = Unit

    companion object {
        private val availabilityField: Field by lazy {
            RealmsAvailability::class.java.declaredFields
                .first { Modifier.isStatic(it.modifiers) && it.type == CompletableFuture::class.java }
                .apply { isAccessible = true }
        }

        fun create(): RenderScreenRealms {
            val field = availabilityField
            val saved = field.get(null)
            field.set(null, CompletableFuture<RealmsAvailability.Result>())
            return try {
                RenderScreenRealms()
            } finally {
                field.set(null, saved)
            }
        }

        private fun placeholderRealms(): List<RealmsServer> = listOf(
            realm(1L, "Weekend survival", "Back at the base by nine", RealmsServer.State.OPEN),
            realm(2L, "Skyblock with friends", "New islands every season", RealmsServer.State.OPEN),
            realm(3L, "Creative builds", "City project, plot 14", RealmsServer.State.CLOSED),
        )

        private fun realm(id: Long, name: String, motd: String, state: RealmsServer.State) = RealmsServer().apply {
            this.id = id
            this.name = name
            this.motd = motd
            owner = ClientPlatform.localPlayerName()
            ownerUUID = ClientPlatform.localPlayerUuid()
            this.state = state
            players = emptyList()
            slots = emptyMap()
            worldType = RealmsServer.WorldType.NORMAL
            compatibility = RealmsServer.Compatibility.COMPATIBLE
            //? if >= 1.21.8 {
            activeVersion = SharedConstants.getCurrentVersion().name()
            //?} else {
            /*activeVersion = SharedConstants.getCurrentVersion().name
            *///?}
            daysLeft = DAYS_LEFT
        }

        private const val DAYS_LEFT = 24
    }
}
//?}
