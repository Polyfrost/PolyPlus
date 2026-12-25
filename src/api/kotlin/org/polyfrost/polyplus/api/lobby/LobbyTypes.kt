package org.polyfrost.polyplus.api.lobby

import net.minecraft.client.multiplayer.ClientLevel
import org.jetbrains.annotations.ApiStatus
import java.util.OptionalDouble
import java.util.UUID

/**
 * What the lobby is doing.
 */
@ApiStatus.Experimental
public enum class LobbyPhase {
    /**
     * No scene is loaded or loading.
     */
    IDLE,

    /**
     * A scene is loading. If its file is broken, PolyPlus may try others before it gives up.
     */
    LOADING,

    /**
     * A scene is loaded. It may still be hidden.
     */
    READY,

    /**
     * No scene could be loaded, or the last one was stopped by an error.
     */
    FAILED,
}

/**
 * Where a scene is shown.
 */
@ApiStatus.Experimental
public enum class LobbyMode {
    /**
     * Behind PolyPlus's main menu, like the player's own lobby. Only works while no world is loaded: if there is one when
     * the scene has loaded, the scene ends.
     */
    STANDALONE,

    /**
     * In place of the world the player is in, no matter which screen is open. The scene starts hidden. Call
     * [LobbyHandle.bind] before you show it with [LobbyHandle.setVisible].
     *
     * While no world is loaded, some Minecraft versions can't load the scene, 26.4 for example.
     */
    EMBEDDED,
}

/**
 * Why somebody is in a scene, which decides where they stand.
 */
@ApiStatus.Experimental
public enum class AvatarRole {
    /**
     * The player themselves.
     */
    SELF,

    /**
     * Next to the player, in one of the places for party members.
     */
    PARTY,

    /**
     * Further back, in one of the places for friends that are online.
     */
    BACKGROUND,
}

/**
 * Somebody in a scene.
 */
@ApiStatus.Experimental
@JvmRecord
public data class Avatar(
    /**
     * The UUID of the Minecraft account, which skin and cosmetics are loaded for.
     */
    val id: UUID,
    /**
     * The name shown above the avatar.
     */
    val name: String,
    /**
     * Where the avatar stands.
     */
    val role: AvatarRole,
)

/**
 * A snapshot of the scene on the screen, from [LobbyApi.state].
 */
@ApiStatus.Experimental
@JvmRecord
public data class LobbyState(
    /**
     * The [LobbyApi.API_VERSION] of the installed PolyPlus.
     */
    val apiVersion: Int,
    /**
     * The ID of the scene, which [LobbyApi.start] takes. Scenes that the player captured only exist on their computer.
     */
    val sceneId: String,
    /**
     * How the scene appears: `wave`, `focus`, or `light`.
     */
    val reveal: String,
    /**
     * Seconds since the scene started to appear, 0 before that.
     */
    val elapsedSeconds: Double,
    /**
     * The time of day in the scene in ticks, from 0 to 23999.
     */
    val clock: Long,
    /**
     * The player.
     */
    val self: Avatar,
    /**
     * Everybody else in the scene. Can't be modified.
     */
    val others: List<Avatar>,
)

/**
 * Gets told about every scene, no matter who started it. Add it with [LobbyApi.addListener].
 *
 * All functions are called on the render thread.
 */
@ApiStatus.Experimental
public interface LobbyListener {
    /**
     * A scene has loaded, and [level] has its blocks and avatars. Nothing of it has been drawn yet.
     */
    public fun onSceneBuilt(level: ClientLevel): Unit = Unit

    /**
     * [level] is about to take the place of the player's world in `Minecraft`, see [LobbyApi.isRendering].
     *
     * Called for every frame and every tick of a visible scene, so keep it fast.
     */
    public fun onSwapIn(level: ClientLevel): Unit = Unit

    /**
     * The player's world, if there is one, is back in `Minecraft`. Comes after every [onSwapIn].
     */
    public fun onSwapOut(level: ClientLevel): Unit = Unit

    /**
     * The scene is gone. Let go of its level, so that it can be garbage collected.
     *
     * Not called if a scene ends before [onSceneBuilt].
     */
    public fun onSceneEnded(): Unit = Unit
}

/**
 * Controls a scene that was started with [LobbyApi.start].
 *
 * The scene reads it on the render thread while it loads and then for every frame, so return stored values. If a
 * function throws, the values of the last frame are used again.
 */
@ApiStatus.Experimental
public interface LobbyInputs {
    /**
     * Seconds since the scene started to appear. The whole animation follows from it. Going back in time works, but
     * starts the simulation over. After a jump of more than two minutes, the avatars need several frames to catch up.
     * Negative and non-finite values count as 0.
     */
    public fun elapsedSeconds(): Double

    /**
     * The time of day in ticks. Values outside 0 to 23999 wrap around.
     */
    public fun clock(): Long

    /**
     * The mouse position from 0 at the left edge to 1 at the right edge. The camera and the avatars follow it.
     */
    public fun mouseX(): Float

    /**
     * The mouse position from 0 at the top edge to 1 at the bottom edge.
     */
    public fun mouseY(): Float

    /**
     * Width divided by height of the area the scene is drawn to. The window's is used if it's not a positive number.
     */
    public fun aspect(): Float

    /**
     * Who is in the scene besides the player. Avatars walk in and leave when the list changes.
     *
     * [AvatarRole.SELF] is ignored, and so is everybody there is no place for in the scene. List everybody only once: an
     * ID that repeats with the same role is ignored, but one with two roles is there twice.
     */
    public fun others(): List<Avatar>

    /**
     * How the scene appears: `wave`, `focus`, or `light`. Anything else counts as `wave`.
     */
    public fun reveal(): String
}

/**
 * A scene that was started with [LobbyApi.start]. PolyPlus or another mod can end it at any time.
 *
 * Use it only on the render thread.
 */
@ApiStatus.Experimental
public interface LobbyHandle {
    /**
     * The level of the scene, or null while it's loading and after it has ended.
     */
    public fun level(): ClientLevel?

    /**
     * What this scene is doing. After it has ended, this stays [LobbyPhase.FAILED] if an error ended it and
     * [LobbyPhase.IDLE] otherwise.
     */
    public fun phase(): LobbyPhase

    /**
     * Runs [callback] once the scene has loaded, or right away if it already has. It never runs if the scene ends before
     * that.
     *
     * This comes before [LobbyListener.onSceneBuilt], so don't call [stop] in it: listeners would hear about the end of
     * the scene first.
     */
    public fun onBuilt(callback: Runnable)

    /**
     * Runs [callback] once the scene has ended for any reason, or right away if it already has.
     */
    public fun onEnded(callback: Runnable)

    /**
     * Shows or hides the scene. While it's hidden, it isn't drawn and doesn't tick, but it stays loaded.
     *
     * [LobbyMode.STANDALONE] scenes start visible, [LobbyMode.EMBEDDED] ones hidden. An embedded scene must be bound with
     * [bind] for as long as it's visible, or the game can crash.
     */
    public fun setVisible(visible: Boolean)

    /**
     * The vertical field of view of the scene's camera in degrees, or empty if the scene is hidden or not loaded.
     *
     * @param baseFov the field of view you would use otherwise. It currently has no effect on the result.
     */
    public fun fov(baseFov: Float): OptionalDouble

    /**
     * Points the game's level renderer at the scene's level until the result is closed, which points it back at the level
     * that was loaded before. Both make the renderer build its chunks again. [LobbyMode.STANDALONE] scenes don't need it.
     *
     * Does nothing if the scene isn't loaded or is already bound. The result can be closed more than once.
     */
    public fun bind(): AutoCloseable

    /**
     * Ends the scene and frees its level. Does nothing if it has already ended.
     */
    public fun stop()
}
