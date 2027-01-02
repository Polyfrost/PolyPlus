package org.polyfrost.polyplus.client.utils

//? if > 1.8.9 {
import com.google.gson.JsonPrimitive
import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.serialization.JsonOps
//?}
//? if = 1.8.9 {
/*import net.minecraft.client.Options
*///?}
//? if = 1.8.9
//import org.polyfrost.polyplus.client.render.PoseStack
import androidx.compose.runtime.mutableIntStateOf
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.player.AbstractClientPlayer
import net.minecraft.resources.Identifier
import org.joml.Quaternionf
import org.polyfrost.compose.minecraft.mc.McPlayerFaces
import org.polyfrost.compose.minecraft.mc.McSkinLayers
import org.polyfrost.compose.minecraft.mc.McSkinLayersResult
import org.polyfrost.oneconfig.api.event.v1.eventHandler
import org.polyfrost.oneconfig.api.event.v1.events.TickEvent
import org.polyfrost.oneconfig.api.platform.v1.DesktopHelper
import org.polyfrost.oneconfig.api.platform.v1.Platform
import org.polyfrost.oneconfig.utils.v1.Multithreading
import org.polyfrost.polyplus.client.cosmetics.LocalAccountSkin
import org.polyfrost.polyplus.client.cosmetics.LocalSkinOverride
import org.polyfrost.polyplus.client.cosmetics.MojangSkinService
import org.polyfrost.polyplus.client.cosmetics.outfits.SkinModel
import org.polyfrost.polyplus.client.gui.preview.PreviewSkin
import java.net.URI
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.delay

//? if > 1.8.9 {
import net.minecraft.client.resources.DefaultPlayerSkin
//?}
//? if >= 1.21.10 {
import net.minecraft.world.entity.player.PlayerModelType
//?}

//? if < 1.21.10 && > 1.8.9 {
/*import net.minecraft.client.resources.PlayerSkin
*///?}

//? if >= 26.3 {
import org.lwjgl.sdl.SDLVideo
//?} elif > 1.8.9 {
/*import org.lwjgl.glfw.GLFW
*///?} else {
/*import org.lwjgl.opengl.Display
*///?}

object ClientPlatform {
    private const val MAIN_SYNC_PROBE_SECONDS = 5L
    private const val VANILLA_UNLIMITED_FRAMERATE = 260
    private const val MAX_UNLIMITED_FRAMERATE = 10_000
    private const val MINIMIZED_FRAME_LIMIT = 10
    private const val SKIN_MODEL_WAIT_MS = 3_000L
    private const val SKIN_MODEL_POLL_MS = 100L

    val isWindows: Boolean
        get() = System.getProperty("os.name").lowercase().contains("windows")

    val isMac: Boolean
        get() = System.getProperty("os.name").lowercase().contains("mac")

    val unlimitedFramerate: Int by lazy {
        //? if > 1.8.9 {
        val codec = Minecraft.getInstance().options.framerateLimit().codec()
        highestAccepted(VANILLA_UNLIMITED_FRAMERATE, MAX_UNLIMITED_FRAMERATE) { codec.parse(JsonOps.INSTANCE, JsonPrimitive(it)).result().isPresent }
        //?} else {
        /*// Mods like Argentum raise the slider's top, and with it the value that means Unlimited, above vanilla's 260
        maxOf(VANILLA_UNLIMITED_FRAMERATE, Options.Option.FRAMERATE_LIMIT.getMax().toInt())
        *///?}
    }

    internal fun highestAccepted(floor: Int, ceiling: Int, accepts: (Int) -> Boolean): Int {
        var low = floor
        var high = ceiling
        while (low < high) {
            val mid = low + (high - low + 1) / 2
            if (accepts(mid)) low = mid else high = mid - 1
        }
        return low
    }

    fun monitorRefreshRate(): Int =
        //? if >= 26.3 {
        Minecraft.getInstance().window.activeVideoMode?.refreshRate?.toInt() ?: 0
        //?} else {
        /*Minecraft.getInstance().window.refreshRate
        *///?}

    fun windowMinimized(): Boolean =
        //? if >= 1.21.4 {
        Minecraft.getInstance().window.isIconified
        //?} elif > 1.8.9 {
        /*GLFW.glfwGetWindowAttrib(Minecraft.getInstance().window.window, GLFW.GLFW_ICONIFIED) == GLFW.GLFW_TRUE
        *///?} else {
        /*!Display.isVisible()
        *///?}

    fun focusWindow() {
        //? if >= 26.3 {
        SDLVideo.SDL_RaiseWindow(Minecraft.getInstance().window.handle())
        //?} elif >= 1.21.10 {
        /*GLFW.glfwFocusWindow(Minecraft.getInstance().window.handle())
        *///?} elif > 1.8.9 {
        /*GLFW.glfwFocusWindow(Minecraft.getInstance().window.window)
        *///?}
    }

    fun menuFrameLimit(limit: Int): Int =
        if (!inWorld() && windowMinimized()) minOf(limit, MINIMIZED_FRAME_LIMIT) else limit

    fun inWorld(): Boolean =
        //? if > 1.8.9 {
        Minecraft.getInstance().level != null
        //?} else {
        /*Minecraft.getInstance().level != null
        *///?}

    fun runOnMain(action: () -> Unit) {
        val client = Minecraft.getInstance()
        if (client.isSameThread) {
            action()
        } else {
            client.execute(action)
        }
    }

    fun <T> runOnMainSync(action: () -> T): T {
        val client = Minecraft.getInstance()
        if (client.isSameThread) {
            return action()
        }
        val result = AtomicReference<T>()
        val error = AtomicReference<Throwable>()
        // whichever side claims it first decides, so a task never runs after its caller has given up on it
        val claimed = AtomicBoolean()
        val latch = CountDownLatch(1)
        client.execute {
            if (!claimed.compareAndSet(false, true)) return@execute
            try {
                result.set(action())
            } catch (t: Throwable) {
                error.set(t)
            } finally {
                latch.countDown()
            }
        }
        // Minecraft#disconnect drops queued tasks, which would otherwise leave this waiting forever
        while (!latch.await(MAIN_SYNC_PROBE_SECONDS, TimeUnit.SECONDS)) {
            client.execute {
                if (claimed.compareAndSet(false, true)) {
                    error.set(IllegalStateException("Main thread dropped the task before running it"))
                    latch.countDown()
                }
            }
        }
        error.get()?.let { throw it }
        return result.get()
    }

    fun windowFocused(): Boolean = runCatching {
        //? if > 1.8.9 {
        Minecraft.getInstance().isWindowActive
        //?} else {
        /*Display.isActive()
        *///?}
    }.getOrDefault(true)

    fun currentScreen(): Screen? {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        return mc.gui.screen()
        //?} else {
        /*return mc.screen
        *///?}
    }

    fun setScreen(screen: Screen?) {
        val mc = Minecraft.getInstance()
        //? if >= 26.2 {
        mc.gui.setScreen(screen)
        //?} else {
        /*mc.setScreen(screen)
        *///?}
    }

    fun openUri(uri: URI) {
        // TODO: remove Multithreading.submit after OneConfig 1.10.0 is out
        Multithreading.submit { DesktopHelper.browse(uri) }
    }

    fun openUri(uri: String) {
        openUri(URI(uri))
    }

    @Volatile
    private var offlineUuid: Pair<String, UUID>? = null

    fun localPlayerUuid(): UUID {
        val user = Minecraft.getInstance().user
        val id: UUID? = user.profileId
        return id ?: offlineUuidFor(user.name)
    }

    private fun offlineUuidFor(name: String): UUID {
        offlineUuid?.let { (cachedName, uuid) -> if (cachedName == name) return uuid }
        return UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(Charsets.UTF_8))
            .also { offlineUuid = name to it }
    }

    fun localPlayerName(): String = Minecraft.getInstance().user.name

    private val displayRevision = mutableIntStateOf(0)

    init {
        eventHandler<TickEvent.End> {
            val revision = Platform.player().revision()
            if (displayRevision.intValue != revision) displayRevision.intValue = revision
        }
    }

    fun localPlayerDisplayName(): String {
        displayRevision.intValue
        return Platform.player().displayName()
    }

    fun displaySkin(playerId: UUID): PreviewSkin? {
        displayRevision.intValue
        val player = Platform.player()
        if (!player.overridesSkin(playerId)) return null
        val location = player.displaySkinTexture(playerId) ?: return null
        //? if > 1.8.9 {
        val texture = Identifier.tryParse(location) ?: return null
        //?} else
        //val texture = Identifier.fromNamespaceAndPath(location)
        return PreviewSkin(texture, player.displaySlimSkin(playerId))
    }

    /** Head layers for the skin shown in place of [playerId]'s own, or null when they show their own */
    fun displaySkinLayers(playerId: UUID): McSkinLayers? {
        displayRevision.intValue
        val player = Platform.player()
        if (!player.overridesSkin(playerId)) return null
        val texture = player.displaySkinTexture(playerId) ?: return McPlayerFaces.defaultLayers(playerId)
        return (McPlayerFaces.layers(texture) as? McSkinLayersResult.Loaded)?.layers ?: McPlayerFaces.defaultLayers(playerId)
    }

    fun previewSkinSlim(): Boolean {
        val id = localPlayerUuid()
        (displaySkin(id) ?: LocalSkinOverride.forPlayer(id))?.let { return it.slim }
        //? if > 1.8.9 && < 1.21.8 {
        /*return LocalAccountSkin.slim()
        *///?} elif > 1.8.9 {
        return Minecraft.getInstance().player?.takeIf { it.uuid == LocalAccountSkin.profile().id }?.let(::hasSlimArms)
            ?: LocalAccountSkin.slim()
        //?} else
        //return Minecraft.getInstance().player?.let(::hasSlimArms) ?: LocalAccountSkin.slim()
    }

    fun localSkinSlim(): Boolean = knownLocalSkinSlim() ?: LocalAccountSkin.slim()

    suspend fun awaitLocalSkinSlim(): Boolean? {
        val deadline = System.currentTimeMillis() + SKIN_MODEL_WAIT_MS
        while (true) {
            runOnMainSync { knownLocalSkinSlim() }?.let { return it }
            if (System.currentTimeMillis() >= deadline) return null
            delay(SKIN_MODEL_POLL_MS)
        }
    }

    fun knownLocalSkinSlim(): Boolean? =
        MojangSkinService.localSkinModel(localPlayerUuid())?.let { it == SkinModel.Slim } ?: worldSkinSlim() ?: LocalAccountSkin.knownSlim()

    fun hasSlimArms(player: AbstractClientPlayer): Boolean {
        //? if >= 1.21.10 {
        return player.skin.model() == PlayerModelType.SLIM
        //?} elif > 1.8.9 {
        /*return player.skin.model() == PlayerSkin.Model.SLIM
        *///?} else
        //return player.modelType == "slim"
    }

    private fun worldSkinSlim(): Boolean? {
        val player = Minecraft.getInstance().player ?: return null
        //? if >= 1.21.10 {
        val skin = player.skin
        if (skin.body() == DefaultPlayerSkin.get(player.uuid).body()) return null
        return skin.model() == PlayerModelType.SLIM
        //?} elif > 1.8.9 {
        /*val skin = player.skin
        if (skin.texture() == DefaultPlayerSkin.get(player.uuid).texture()) return null
        return skin.model() == PlayerSkin.Model.SLIM
        *///?} else {
        /*if (!player.hasSkinTexture()) return null
        return player.modelType == "slim"
        *///?}
    }
}

//? if = 1.8.9 {
/*private fun Minecraft.execute(task: () -> Unit) { submit(Runnable(task)) }
*///?}

//? if > 1.8.9 {
fun PoseStack.rotateBy(rotation: Quaternionf) {
    //? if >= 26.3 {
    rotate(rotation)
    //?} else {
    /*mulPose(rotation)
    *///?}
}
//?} else {
/*fun PoseStack.rotateBy(rotation: Quaternionf) = mulPose(rotation)
*///?}
