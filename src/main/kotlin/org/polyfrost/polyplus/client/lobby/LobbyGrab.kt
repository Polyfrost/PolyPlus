@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.lobby

import org.polyfrost.design.ui.ExperimentalDesignUiApi
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.resources.Identifier
import net.minecraft.util.Mth
import net.minecraft.world.entity.Pose
import net.minecraft.world.phys.Vec3
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess
import org.polyfrost.polyplus.client.emotes.Emote
import org.polyfrost.polyplus.client.emotes.EmoteBundles
import org.polyfrost.polyplus.client.emotes.playback.EmoteController
import org.polyfrost.polyplus.client.utils.Easing
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object LobbyGrab {
    private const val NANOS = 1_000_000_000.0
    private const val TICK_SECONDS = 0.05
    const val NECK = 1.4
    private const val ROD = 0.85
    private const val GRAVITY = 30.0
    private const val DAMPING = 0.8
    private const val SUBSTEPS = 4
    private const val MAX_SWING = 70.0
    private const val FOLLOW_RATE = 16.0
    private const val MAX_REACH = 10.0
    private const val MIN_LIFT = 0.45
    const val MAX_LIFT = 3.5
    private const val MIN_SCALE = 1.0e-4
    private const val DROP_GRAVITY = 32.0
    private const val MIN_DROP_TICKS = 5
    private const val HOP = 0.35
    private const val SQUASH_TICKS = 6
    private const val DAZE_TICKS = 14
    private const val HOP_PACE = 0.3
    private const val HEAD_HEIGHT = 1.6
    private const val TURN_AROUND = 180f
    private const val LOOP_SECONDS = 1.0
    private const val SWING_QUERY = "lobby_swing"
    private const val FLAIL = 1.0
    private const val CALM_FLAIL = 0.35
    private const val CALM_SWING = 0.35
    private const val ARM_SWING = 30.0
    private const val ARM_SPREAD = 18.0
    private const val LEG_KICK = 32.0
    private const val HOP_ARC = 4.0
    private const val FACEPLANT_CHANCE = 0.1
    private const val STICK_CHANCE = 0.1
    private const val PULL_FULL_Y = 0.6
    private const val SCREEN_EDGE = 0.9
    private const val HEIGHT = 1.8
    private const val CLIMB_ZONE = 0.7
    private const val SINK_ZONE = -0.2
    private const val CLIMB_TOP = 14.0
    private const val CLIMB_LEAST = 0.25
    private const val CLIMB_RESPONSE = 0.04
    private const val SINK_LEAST = 8.0
    private const val SINK_SHARE = 0.8
    private const val AT_HOME = 1.0
    private const val TALL_DROP = 5.0
    private const val FALL_GRAVITY = 0.08
    private const val FALL_DRAG = 0.98
    private const val PULL_MIN_SPAN = 0.2

    private val DANGLE_ID = Identifier.fromNamespaceAndPath("polyplus", "lobby/dangle")

    private val LANDINGS by lazy {
        val json = LobbyGrab::class.java.getResourceAsStream("/assets/polyplus/lobby/landing.animation.json")
            ?.use { it.readBytes().toString(Charsets.UTF_8) } ?: return@lazy emptyMap()
        EmoteBundles.fromAnimations(json) { Identifier.fromNamespaceAndPath("polyplus", "lobby/${it.substringAfterLast('.')}") }
    }

    private var seen: LobbyAvatar? = null
    private var visible = false
    private var centerX = 0.0
    private var halfWidth = 0.0
    private var bottom = 0.0
    private var top = 0.0
    private var neckX = 0.0
    private var neckY = 0.0
    private var perRight = 0.0
    private var perUp = 0.0
    private var right = Vec3(1.0, 0.0, 0.0)
    private var eye = Vec3(0.0, 0.0, 0.0)
    private var cameraYaw = 0f

    var base: Vec3? = null
        private set

    val pivot: Vec3? get() = base?.add(0.0, follow(), 0.0)

    private var followNow = 0.0
    private var followLast = 0.0
    private var followNanos = 0L

    var pull = 0.0
        private set

    val building: Boolean get() = drop?.clutch != null

    private var held: Hold? = null
    private var drop: Drop? = null
    private var strolling: LobbyAvatar? = null
    private var snack: LobbyAppetite? = null
    private var level: ClientLevel? = null

    private val dangling by lazy { emote(FLAIL) }
    private val calm by lazy { emote(CALM_FLAIL) }

    private class Hold(val avatar: LobbyAvatar, val anchor: Vec3) {
        var neckX = 0.0
        var neckY = 0.0
        var perRight = 1.0
        var perUp = 1.0
        var u = 0.0
        var v = 0.0
        var targetU = 0.0
        var targetV = MIN_LIFT
        var startY = 0.0
        var pointerX = 0.0
        var pointerY = 0.0
        var bobU = 0.0
        var bobV = -ROD
        var lastBobU = 0.0
        var lastBobV = -ROD
        var swing = 0.0
        var lastSwing = 0.0
        var tickNanos = System.nanoTime()
        var climb = 0.0
        var climbSpeed = 0.0
    }

    private class Drop(val avatar: LobbyAvatar, val from: Vec3, val to: Vec3, val ticks: Int, val hop: Double, val home: Boolean) {
        var clutch: LobbyClutch? = null
        var path: DoubleArray? = null
        var lift = 0.0
        var elapsed = 0
        var after = -1
        var landing: Emote? = null
    }

    private fun ready(): Boolean = LobbyScene.showing() && LobbyScene.revealStarted() && !LobbyScene.introPlaying()

    fun sight(avatar: LobbyAvatar, feetX: Double, feetY: Double, headX: Double, headY: Double, sideX: Double, camera: Vec3, yaw: Float) {
        seen = avatar
        visible = true
        val middleX = (feetX + headX) / 2.0
        centerX = middleX
        halfWidth = abs(sideX - middleX)
        bottom = minOf(feetY, headY)
        top = maxOf(feetY, headY)
        eye = camera
        if (held != null) return
        val share = NECK / avatar.bbHeight
        neckX = feetX + (headX - feetX) * share
        neckY = feetY + (headY - feetY) * share
        perUp = (headY - feetY) / avatar.bbHeight
        perRight = (sideX - middleX) / LobbyAntics.HALF_WIDTH
        cameraYaw = yaw
        val yawRad = Math.toRadians(yaw.toDouble())
        right = Vec3(-cos(yawRad), 0.0, -sin(yawRad))
    }

    fun lose() {
        visible = false
    }

    fun touches(x: Double, y: Double): Boolean {
        if (!visible || seen == null || !ready()) return false
        val ndcX = x * 2.0 - 1.0
        val ndcY = 1.0 - y * 2.0
        return abs(ndcX - centerX) <= halfWidth && ndcY >= bottom && ndcY <= top
    }

    fun grab(x: Double, y: Double): Boolean {
        val avatar = seen ?: return false
        if (held != null || !visible || !ready() || !usable(avatar)) return false
        if (abs(perRight) < MIN_SCALE || abs(perUp) < MIN_SCALE) return false
        if (avatar.arrival != LobbyAvatar.Arrival.LANDED) avatar.halt()
        stopEating()
        strolling = null
        drop?.clutch?.clear()
        val hold = Hold(avatar, avatar.position())
        hold.neckX = neckX
        hold.neckY = neckY
        hold.perRight = perRight
        hold.perUp = perUp
        drop = null
        held = hold
        base = hold.anchor
        track(0.0, true)
        pull = 0.0
        hold.startY = 1.0 - y * 2.0
        aim(hold, x, y)
        play(hold)
        return true
    }

    fun drag(x: Double, y: Double) {
        held?.let { aim(it, x, y) }
    }

    fun sightPivot(x: Double, y: Double, upY: Double, sideX: Double) {
        val hold = held ?: return
        val right = (sideX - x) / LobbyAntics.HALF_WIDTH
        val up = upY - y
        if (abs(right) < MIN_SCALE || abs(up) < MIN_SCALE) return
        hold.neckX = x
        hold.neckY = y
        hold.perRight = right
        hold.perUp = up
        retarget(hold)
    }

    fun release() {
        val hold = held ?: return
        held = null
        val avatar = hold.avatar
        val controller = controller(avatar)
        if (Motion.reduced) pose()?.scene?.query(SWING_QUERY, 0f) else LobbyEntrance.fallPose()?.let(controller::play) ?: controller.stop()
        val from = avatar.position()
        val rest = avatar.rest.pos
        val ground = level?.let { LobbyEntrance.landing(it, from, from.y - lowest(it)) }
        val spot = Vec3(from.x, ground ?: level?.let { surface(it, from) } ?: rest.y, from.z)
        val clutch = level?.takeIf { ground != null }?.let { LobbyClutch.plan(it, avatar, from, spot) }
        val falling = dropping(avatar, from, spot, true)
        drop = falling
        falling.lift = hold.v
        falling.clutch = clutch?.also {
            controller.stop()
            it.draw()
        }
    }

    fun homeward(avatar: LobbyAvatar): Boolean = strolling === avatar

    fun handling(avatar: LobbyAvatar): Boolean = held?.avatar === avatar || drop?.avatar === avatar || strolling === avatar

    fun tick(level: ClientLevel, avatar: LobbyAvatar?) {
        this.level = level
        LobbyHealth.tick()
        //? if > 1.8.9
        LobbyHud.observe()
        strolling?.let {
            if (it !== avatar || it.arrival != LobbyAvatar.Arrival.ARRIVING) {
                strolling = null
            } else if (LobbyWardrobe.open) {
                strolling = null
                it.arriveNow()
            }
        }
        dine(avatar)
        val hold = held
        if (hold != null) {
            if (avatar === hold.avatar && usable(avatar)) step(hold) else cancel()
            return
        }
        val falling = drop ?: return
        if (avatar === falling.avatar && usable(avatar)) fall(falling) else cancel()
    }

    /** Eats at home until full, putting the food away the moment anything else happens */
    private fun dine(avatar: LobbyAvatar?) {
        val home = avatar != null && held == null && drop == null && strolling == null &&
            usable(avatar) && avatar.arrival == LobbyAvatar.Arrival.LANDED && resting(avatar)
        if (!home) {
            stopEating()
            return
        }
        val eating = snack?.takeIf { it.avatar === avatar } ?: LobbyAppetite(avatar).also { snack = it }
        eating.step()
    }

    private fun resting(avatar: LobbyAvatar): Boolean {
        val at = avatar.position()
        val rest = avatar.rest.pos
        return (at.x - rest.x) * (at.x - rest.x) + (at.z - rest.z) * (at.z - rest.z) < AT_HOME
    }

    private fun stopEating() {
        snack?.drop()
        snack = null
    }

    fun cancel() {
        stopEating()
        val hold = held
        val falling = drop
        held = null
        drop = null
        pull = 0.0
        track(0.0, true)
        falling?.clutch?.clear()
        val avatar = hold?.avatar ?: falling?.avatar ?: return
        val controller = controller(avatar)
        if (ours(controller.playing)) controller.stop()
        avatar.pose = Pose.STANDING
        if (avatar.arrival != LobbyAvatar.Arrival.LANDED) return
        val rest = avatar.rest
        avatar.place(rest.pos, rest.yaw)
        avatar.face(rest.yaw, 0f)
        avatar.setOldPosAndRot()
    }

    fun steer(avatar: LobbyAvatar): Boolean {
        val hold = held
        val active = hold?.avatar === avatar || drop?.avatar === avatar
        if (!active) return false
        if (hold != null) lean(hold)
        val clutch = drop?.clutch
        val down = clutch?.pitch(drop?.after ?: -1)
        val yaw = cameraYaw + TURN_AROUND
        val head = avatar.position().add(0.0, HEAD_HEIGHT, 0.0)
        val flat = sqrt((eye.x - head.x) * (eye.x - head.x) + (eye.z - head.z) * (eye.z - head.z))
        val pitch = down ?: -Math.toDegrees(atan2(eye.y - head.y, flat)).toFloat()
        avatar.gaze.aim(yaw, pitch, yaw, true)
        return true
    }

    fun reset() {
        cancel()
        strolling = null
        level = null
        LobbyHealth.restore()
        //? if > 1.8.9
        LobbyHud.reset()
        base = null
        track(0.0, true)
        seen = null
        visible = false
    }

    private fun usable(avatar: LobbyAvatar): Boolean =
        avatar.isLocal && (avatar.arrival == LobbyAvatar.Arrival.LANDED || strolling === avatar) && !avatar.dismissed && !avatar.spectral && !LobbyWardrobe.open && LobbyScene.showing()

    private fun controller(avatar: LobbyAvatar): EmoteController = (avatar as PlayerEmotesAccess).`polyplus$emoteController`()

    private fun aim(hold: Hold, x: Double, y: Double) {
        hold.pointerX = (x * 2.0 - 1.0).coerceIn(-SCREEN_EDGE, SCREEN_EDGE)
        hold.pointerY = (1.0 - y * 2.0).coerceAtMost(SCREEN_EDGE)
        val span = (PULL_FULL_Y - hold.startY).coerceAtLeast(PULL_MIN_SPAN)
        pull = ((hold.pointerY - hold.startY) / span).coerceIn(0.0, 1.0)
        retarget(hold)
    }

    private fun retarget(hold: Hold) {
        val rest = hold.avatar.rest.pos
        val shift = (hold.anchor.x - rest.x) * right.x + (hold.anchor.z - rest.z) * right.z
        hold.targetU = ((hold.pointerX - hold.neckX) / hold.perRight).coerceIn(-MAX_REACH - shift, MAX_REACH - shift)
        hold.targetV = ((hold.pointerY - hold.neckY) / hold.perUp).coerceIn(MIN_LIFT, MAX_LIFT)
    }

    private fun step(hold: Hold) {
        val fromU = hold.u
        val fromV = hold.v
        val follow = 1.0 - exp(-FOLLOW_RATE * TICK_SECONDS)
        hold.u += (hold.targetU - hold.u) * follow
        hold.v += (hold.targetV - hold.v) * follow
        climb(hold)
        hold.lastSwing = hold.swing
        hold.swing = swing(hold, fromU, fromV) * if (Motion.reduced) CALM_SWING else 1.0
        hold.tickNanos = System.nanoTime()
        val avatar = hold.avatar
        val head = avatar.yHeadRot
        avatar.place(within(avatar.rest.pos, hold.anchor.add(right.x * hold.u, hold.climb + hold.v, right.z * hold.u)), avatar.yBodyRot)
        avatar.yHeadRot = head
        avatar.pose = Pose.STANDING
        if (controller(avatar).playing !== pose()) play(hold)
    }

    private fun climb(hold: Hold) {
        val push = ((hold.pointerY - CLIMB_ZONE) / (SCREEN_EDGE - CLIMB_ZONE)).coerceIn(0.0, 1.0)
        hold.climbSpeed = when {
            hold.pointerY >= CLIMB_ZONE -> {
                val wanted = CLIMB_TOP * (CLIMB_LEAST + (1.0 - CLIMB_LEAST) * push)
                hold.climbSpeed.coerceAtLeast(0.0) + (wanted - hold.climbSpeed.coerceAtLeast(0.0)) * CLIMB_RESPONSE
            }
            hold.pointerY <= SINK_ZONE && hold.climb > 0.0 -> -maxOf(SINK_LEAST, hold.climb * SINK_SHARE)
            else -> 0.0
        }
        val room = level?.let { ceiling(it, hold) - hold.anchor.y - MAX_LIFT } ?: 0.0
        hold.climb = (hold.climb + hold.climbSpeed * TICK_SECONDS).coerceIn(0.0, room.coerceAtLeast(0.0))
        track(hold.climb, false)
    }

    private fun ceiling(level: ClientLevel, hold: Hold): Double {
        val x = hold.anchor.x + right.x * hold.u
        val z = hold.anchor.z + right.z * hold.u
        val from = floor(hold.anchor.y + HEIGHT).toInt()
        val blocked = (from until highest(level)).firstOrNull {
            val pos = LobbyCompat.blockAt(x, it + 0.5, z)
            !level.getBlockState(pos).getCollisionShape(level, pos).isEmpty
        }
        return if (blocked == null) Double.MAX_VALUE else blocked - HEIGHT
    }

    private fun highest(level: ClientLevel): Int {
        //? if > 1.8.9 {
        return level.dimensionType().minY() + level.dimensionType().height()
        //?} else {
        /*return 256
        *///?}
    }

    /** The top of whatever is underneath, so a drop with nowhere to stand still falls straight down and walks home */
    private fun surface(level: ClientLevel, from: Vec3): Double? {
        val top = LobbyCompat.blockAt(from)
        return (0..top.y - lowest(level)).firstNotNullOfOrNull { below ->
            val pos = top.below(below)
            val state = level.getBlockState(pos)
            (pos.y + 1.0).takeIf { !state.getCollisionShape(level, pos).isEmpty || !state.fluidState.isEmpty }
        }
    }

    private fun lowest(level: ClientLevel): Int {
        //? if > 1.8.9 {
        return level.dimensionType().minY()
        //?} else {
        /*return 0
        *///?}
    }

    private fun track(value: Double, snap: Boolean) {
        followLast = if (snap) value else followNow
        followNow = value
        followNanos = System.nanoTime()
    }

    fun follow(): Double {
        //? if > 1.8.9 {
        val partial = LobbyScene.partial().toDouble().coerceIn(0.0, 1.0)
        //?} else {
        /*val partial = ((System.nanoTime() - followNanos) / NANOS / TICK_SECONDS).coerceIn(0.0, 1.0)
        *///?}
        return Mth.lerp(partial, followLast, followNow)
    }

    private fun within(rest: Vec3, at: Vec3): Vec3 {
        val dx = at.x - rest.x
        val dz = at.z - rest.z
        val reach = sqrt(dx * dx + dz * dz)
        if (reach <= MAX_REACH) return at
        val share = MAX_REACH / reach
        return Vec3(rest.x + dx * share, at.y, rest.z + dz * share)
    }

    private fun swing(hold: Hold, fromU: Double, fromV: Double): Double {
        val dt = TICK_SECONDS / SUBSTEPS
        val keep = 1.0 - DAMPING * dt
        val limit = Math.toRadians(MAX_SWING)
        for (i in 1..SUBSTEPS) {
            val share = i.toDouble() / SUBSTEPS
            val pivotU = Mth.lerp(share, fromU, hold.u)
            val pivotV = Mth.lerp(share, fromV, hold.v)
            val nextU = hold.bobU + (hold.bobU - hold.lastBobU) * keep
            val nextV = hold.bobV + (hold.bobV - hold.lastBobV) * keep - GRAVITY * dt * dt
            hold.lastBobU = hold.bobU
            hold.lastBobV = hold.bobV
            val angle = atan2(nextU - pivotU, pivotV - nextV).coerceIn(-limit, limit)
            hold.bobU = pivotU + sin(angle) * ROD
            hold.bobV = pivotV - cos(angle) * ROD
        }
        return Math.toDegrees(atan2(hold.bobU - hold.u, hold.v - hold.bobV))
    }

    private fun dropping(avatar: LobbyAvatar, from: Vec3, to: Vec3, home: Boolean): Drop {
        val height = (from.y - to.y).coerceAtLeast(0.0)
        val path = if (height > TALL_DROP) plummet(from.y, to.y) else null
        val falling = path?.size ?: ceil(sqrt(2.0 * height / DROP_GRAVITY) / TICK_SECONDS).toInt()
        val hopping = ceil(sqrt((to.x - from.x) * (to.x - from.x) + (to.z - from.z) * (to.z - from.z)) / HOP_PACE).toInt()
        return Drop(avatar, from, to, maxOf(MIN_DROP_TICKS, falling, hopping), (HOP - height).coerceAtLeast(0.0), home).also { it.path = path }
    }

    private fun plummet(from: Double, to: Double): DoubleArray {
        val heights = ArrayList<Double>()
        var y = from
        var speed = 0.0
        while (y > to) {
            speed = (speed - FALL_GRAVITY) * FALL_DRAG
            y = maxOf(to, y + speed)
            heights += y
        }
        return heights.toDoubleArray()
    }

    private fun fall(falling: Drop) {
        val avatar = falling.avatar
        val clutch = falling.clutch
        if (falling.after >= 0) {
            if (clutch != null) {
                if (!clutch.tick(++falling.after)) return
                clutch.clear()
                drop = null
                walkHome(avatar)
                return
            }
            if (falling.landing != null && controller(avatar).playing === falling.landing) return
            if (++falling.after == SQUASH_TICKS) avatar.pose = Pose.STANDING
            if (falling.after < if (falling.home) SQUASH_TICKS + DAZE_TICKS else SQUASH_TICKS) return
            drop = null
            if (falling.home) walkHome(avatar)
            return
        }
        falling.elapsed++
        val progress = (falling.elapsed.toDouble() / falling.ticks).coerceAtMost(1.0)
        val rest = falling.to
        val slide = Easing.smoothstep(progress)
        val path = falling.path
        val y = if (path != null) {
            path.getOrElse(falling.elapsed - 1) { rest.y }
        } else {
            Mth.lerp(progress * progress, falling.from.y, rest.y) + falling.hop * HOP_ARC * progress * (1.0 - progress)
        }
        track(base?.let { (y - it.y - falling.lift).coerceAtLeast(0.0) } ?: 0.0, false)
        val head = avatar.yHeadRot
        avatar.place(Vec3(Mth.lerp(slide, falling.from.x, rest.x), y, Mth.lerp(slide, falling.from.z, rest.z)), avatar.yBodyRot)
        avatar.yHeadRot = head
        if (clutch != null && falling.ticks - falling.elapsed <= clutch.lead) clutch.deploy()
        if (progress < 1.0) return
        pull = 0.0
        track(0.0, false)
        if (clutch != null) {
            controller(avatar).stop()
            falling.after = 0
            clutch.impact()
            return
        }
        if (falling.home) damageFall(avatar, falling.from.y - rest.y)
        val landing = landing()
        if (landing == null) {
            controller(avatar).stop()
            avatar.pose = Pose.CROUCHING
            falling.after = 0
        } else {
            controller(avatar).play(landing)
            falling.landing = landing
            falling.after = SQUASH_TICKS
        }
        if (falling.home) level?.let { LobbyEntrance.land(it, rest, falling.from.y - rest.y) }
    }

    private fun damageFall(avatar: LobbyAvatar, fall: Double) {
        if (fall <= LobbyEntrance.SAFE_FALL || LobbySky.mood.realm != LobbyRealm.OVERWORLD) return
        val damage = ceil(fall - LobbyEntrance.SAFE_FALL).toFloat()
        LobbyHealth.damage(damage)
        avatar.flinch()
        LobbyKit.play(LobbyKit.Cue.FELL)
    }

    private fun walkHome(avatar: LobbyAvatar) {
        if (LobbyScene.strollHome(avatar)) {
            strolling = avatar
            return
        }
        drop = dropping(avatar, avatar.position(), avatar.rest.pos, false)
    }

    private fun play(hold: Hold) {
        val emote = pose() ?: return
        emote.scene.query(SWING_QUERY, 0f)
        controller(hold.avatar).play(emote)
    }

    private fun pose(): Emote? = if (Motion.reduced) calm else dangling

    private fun ours(emote: Emote?): Boolean =
        emote != null && (emote.id == DANGLE_ID || emote === LobbyEntrance.fallPose() || LANDINGS.containsValue(emote))

    private fun landing(): Emote? {
        if (Motion.reduced) return null
        val roll = Random.nextDouble()
        return when {
            roll < FACEPLANT_CHANCE -> LANDINGS["animation.lobby.faceplant"]
            roll < FACEPLANT_CHANCE + STICK_CHANCE -> LANDINGS["animation.lobby.stick"]
            else -> null
        }
    }

    private fun lean(hold: Hold) {
        val emote = controller(hold.avatar).playing?.takeIf { it === pose() } ?: return
        val partial = ((System.nanoTime() - hold.tickNanos) / NANOS / TICK_SECONDS).coerceIn(0.0, 1.0)
        val roll = -Mth.lerp(partial, hold.lastSwing, hold.swing).coerceIn(-MAX_SWING, MAX_SWING)
        emote.scene.query(SWING_QUERY, roll.toFloat())
    }

    private fun emote(flail: Double): Emote? {
        val arm = ARM_SWING * flail
        val spread = ARM_SPREAD * flail
        val kick = LEG_KICK * flail
        val json = """
            {
              "format_version": "1.8.0",
              "animations": {
                "animation.lobby.dangle": {
                  "loop": true,
                  "animation_length": $LOOP_SECONDS,
                  "bones": {
                    "root": {"rotation": [0, 0, "q.$SWING_QUERY"]},
                    "rightArm": {"rotation": ["-25 + math.sin(q.life_time * 830) * $arm", 0, "60 + math.sin(q.life_time * 610) * $spread"]},
                    "leftArm": {"rotation": ["-25 - math.sin(q.life_time * 830) * $arm", 0, "-60 - math.sin(q.life_time * 610) * $spread"]},
                    "rightLeg": {"rotation": ["math.sin(q.life_time * 1000) * $kick", 0, 5]},
                    "leftLeg": {"rotation": ["-math.sin(q.life_time * 1000) * $kick", 0, -5]}
                  }
                }
              }
            }
        """.trimIndent()
        return EmoteBundles.fromAnimations(json) { DANGLE_ID }["animation.lobby.dangle"]
    }
}
