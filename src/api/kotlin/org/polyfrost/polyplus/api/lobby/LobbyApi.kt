package org.polyfrost.polyplus.api.lobby

import net.minecraft.world.level.Level
import org.jetbrains.annotations.ApiStatus
import java.util.Optional
import java.util.ServiceLoader

/**
 * Tells other mods what PolyPlus's lobby is doing, the 3D scene behind the main menu, and lets them run a scene
 * themselves.
 *
 * It works from any client entrypoint on, even if PolyPlus's own hasn't run yet. [phase], [isLobbyLevel],
 * [isRendering], [isBuilding], [addListener], and [removeListener] can be called from any thread, everything else only
 * from the render thread.
 */
@ApiStatus.Experimental
public object LobbyApi {
    /**
     * The version of this API. It's a constant, so the compiler copies it into your mod. [LobbyState.apiVersion] has
     * the version that is installed.
     */
    public const val API_VERSION: Int = 1

    // not set by the entrypoint, because other mods' entrypoints can run first
    private val implementation: LobbyImplementation =
        ServiceLoader.load(LobbyImplementation::class.java, LobbyApi::class.java.classLoader).first()

    /**
     * Whether PolyPlus comes with scenes for this Minecraft version. This doesn't mean that a scene is running, or that
     * the player's graphics card can draw one.
     */
    @JvmStatic
    public fun isAvailable(): Boolean = implementation.isAvailable()

    /**
     * What the lobby is doing now, no matter who started the scene.
     */
    @JvmStatic
    public fun phase(): LobbyPhase = implementation.phase()

    /**
     * Calls [listener] for every scene from now on. Adding the same listener twice has no effect.
     *
     * An exception from a listener is logged the first time and doesn't stop the scene.
     */
    @JvmStatic
    public fun addListener(listener: LobbyListener) {
        implementation.addListener(listener)
    }

    /**
     * Stops calling [listener]. Does nothing if it wasn't added.
     */
    @JvmStatic
    public fun removeListener(listener: LobbyListener) {
        implementation.removeListener(listener)
    }

    /**
     * Whether [level] is the level of the current scene. Null never is.
     *
     * It's false while the level is still being constructed. Use [isBuilding] there.
     */
    @JvmStatic
    public fun isLobbyLevel(level: Level?): Boolean = implementation.isLobbyLevel(level)

    /**
     * Whether the scene is in place of the player's world right now, so that the level, player, and camera in
     * `Minecraft` are the lobby's. That is the case while the scene is drawn and while it ticks, not in between.
     *
     * Cheap enough to call for every block or entity.
     */
    @JvmStatic
    public fun isRendering(): Boolean = implementation.isRendering()

    /**
     * Whether the render thread is constructing the level of a scene right now. Hooks on new levels, loaded chunks, or
     * added entities can use it to leave the lobby alone.
     *
     * Cheap enough to call for every block or entity.
     */
    @JvmStatic
    public fun isBuilding(): Boolean = implementation.isBuilding()

    /**
     * A snapshot of the scene, or empty if none is on the screen. Every call makes a new one.
     */
    @JvmStatic
    public fun state(): Optional<LobbyState> = Optional.ofNullable(implementation.state())

    /**
     * Whether [start] would find a scene with this ID. It can be one that comes with PolyPlus, one the player captured
     * with this Minecraft version, or one that a party member shares.
     *
     * Looks for the file on the disk, so don't call it every frame.
     */
    @JvmStatic
    public fun isSceneAvailable(sceneId: String): Boolean = implementation.isSceneAvailable(sceneId)

    /**
     * Loads a scene that [inputs] controls instead of the clock, the mouse, and the player's friends.
     *
     * Ends the scene that is running, including the player's own lobby and one that another mod started. Loading goes on
     * in the background after this returns, see [LobbyHandle.onBuilt].
     *
     * @param sceneId the ID of the scene, as in [LobbyState.sceneId]
     * @param inputs what the scene reads for every frame
     * @param mode where the scene is shown
     * @return the handle of the new scene, or empty if there is no scene with this ID. In that case, nothing changes.
     */
    @JvmStatic
    public fun start(sceneId: String, inputs: LobbyInputs, mode: LobbyMode): Optional<LobbyHandle> =
        Optional.ofNullable(implementation.start(sceneId, inputs, mode))
}
