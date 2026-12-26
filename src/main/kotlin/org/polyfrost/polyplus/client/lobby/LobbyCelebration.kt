@file:OptIn(ExperimentalDesignUiApi::class)

package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.Minecraft
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.client.resources.sounds.SimpleSoundInstance
import net.minecraft.sounds.SoundEvents
//? if >= 26.4
import net.minecraft.core.Holder
import net.minecraft.world.entity.Pose
import net.minecraft.world.phys.Vec3
//? if > 1.8.9 {
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.sounds.SoundEvent
//?}
//? if = 1.8.9
/*import net.minecraft.resources.Identifier*/
import org.polyfrost.design.ui.ExperimentalDesignUiApi
import org.polyfrost.design.ui.a11y.Motion
import org.polyfrost.polyplus.client.cosmetics.access.PlayerEmotesAccess
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal enum class CelebrationBeat { SPARKS, TOTEMS, GLEAMS, TWINKLE }

internal class CelebrationCue(val kind: CelebrationBeat, val count: Int)

internal object CelebrationPlan {
    const val LAST_TICK = 22

    private val SCHEDULE: Map<Int, List<CelebrationCue>> = mapOf(
        1 to listOf(CelebrationCue(CelebrationBeat.SPARKS, 7)),
        2 to listOf(CelebrationCue(CelebrationBeat.TOTEMS, 4)),
        3 to listOf(CelebrationCue(CelebrationBeat.SPARKS, 6)),
        4 to listOf(CelebrationCue(CelebrationBeat.GLEAMS, 3)),
        5 to listOf(CelebrationCue(CelebrationBeat.SPARKS, 5)),
        6 to listOf(CelebrationCue(CelebrationBeat.TWINKLE, 1)),
        7 to listOf(CelebrationCue(CelebrationBeat.SPARKS, 4)),
        8 to listOf(CelebrationCue(CelebrationBeat.TOTEMS, 3)),
        10 to listOf(CelebrationCue(CelebrationBeat.GLEAMS, 3)),
        16 to listOf(CelebrationCue(CelebrationBeat.GLEAMS, 2)),
        LAST_TICK to listOf(CelebrationCue(CelebrationBeat.GLEAMS, 2)),
    )

    fun at(tick: Int, reduced: Boolean): List<CelebrationCue> {
        val cues = SCHEDULE[tick] ?: return emptyList()
        return if (reduced) cues.filter { it.kind == CelebrationBeat.GLEAMS || it.kind == CelebrationBeat.TWINKLE } else cues
    }
}

internal enum class BurstBeat { COLUMN, SHOWER, CONFETTI, GLEAMS, CROWN, GLINT }

internal class BurstCue(val kind: BurstBeat, val count: Int)

internal object BurstPlan {
    const val LAST_TICK = 34

    private val CALM = setOf(BurstBeat.GLEAMS, BurstBeat.GLINT)
    private val CROWNED = setOf(BurstBeat.CROWN, BurstBeat.GLINT)

    private val SCHEDULE: Map<Int, List<BurstCue>> = mapOf(
        0 to listOf(BurstCue(BurstBeat.COLUMN, 6), BurstCue(BurstBeat.SHOWER, 12), BurstCue(BurstBeat.CONFETTI, 36)),
        1 to listOf(BurstCue(BurstBeat.COLUMN, 5)),
        2 to listOf(BurstCue(BurstBeat.COLUMN, 5), BurstCue(BurstBeat.CONFETTI, 18)),
        3 to listOf(BurstCue(BurstBeat.COLUMN, 4)),
        4 to listOf(BurstCue(BurstBeat.COLUMN, 4), BurstCue(BurstBeat.GLEAMS, 2), BurstCue(BurstBeat.CONFETTI, 10)),
        5 to listOf(BurstCue(BurstBeat.COLUMN, 3), BurstCue(BurstBeat.CROWN, 10)),
        6 to listOf(BurstCue(BurstBeat.COLUMN, 3)),
        8 to listOf(BurstCue(BurstBeat.COLUMN, 2), BurstCue(BurstBeat.GLEAMS, 3)),
        10 to listOf(BurstCue(BurstBeat.COLUMN, 2)),
        12 to listOf(BurstCue(BurstBeat.GLINT, 2)),
        14 to listOf(BurstCue(BurstBeat.GLEAMS, 3)),
        20 to listOf(BurstCue(BurstBeat.GLEAMS, 2), BurstCue(BurstBeat.GLINT, 2)),
        26 to listOf(BurstCue(BurstBeat.GLEAMS, 2)),
        28 to listOf(BurstCue(BurstBeat.GLINT, 1)),
        LAST_TICK to listOf(BurstCue(BurstBeat.GLEAMS, 2)),
    )

    fun at(tick: Int, reduced: Boolean, crowned: Boolean, particles: Boolean): List<BurstCue> {
        if (!particles) return emptyList()
        val cues = SCHEDULE[tick] ?: return emptyList()
        return cues.filter { (!reduced || it.kind in CALM) && (crowned || it.kind !in CROWNED) }
    }
}

internal enum class ChimeSound { BELL, CHIME, BLAST, TWINKLE }

internal class ChimeNote(val tick: Int, val sound: ChimeSound, val pitch: Float, val volume: Float)

internal object ChimePlan {
    private const val ROOT = 7

    private val RISE = listOf(
        ChimeNote(0, ChimeSound.CHIME, pitch(0), 0.2f),
        ChimeNote(15, ChimeSound.CHIME, pitch(2), 0.24f),
        ChimeNote(30, ChimeSound.CHIME, pitch(4), 0.28f),
        ChimeNote(45, ChimeSound.CHIME, pitch(6), 0.32f),
    )

    private val ARPEGGIO = listOf(
        ChimeNote(0, ChimeSound.BELL, pitch(ROOT), 0.45f),
        ChimeNote(2, ChimeSound.BELL, pitch(ROOT + 4), 0.45f),
        ChimeNote(4, ChimeSound.BELL, pitch(ROOT + 7), 0.45f),
        ChimeNote(6, ChimeSound.BELL, pitch(ROOT + 12), 0.5f),
        ChimeNote(6, ChimeSound.CHIME, pitch(ROOT + 12), 0.3f),
    )

    private val FLOURISH = listOf(
        ChimeNote(3, ChimeSound.BLAST, 1.0f, 0.3f),
        ChimeNote(10, ChimeSound.BLAST, 1.15f, 0.22f),
        ChimeNote(18, ChimeSound.TWINKLE, 1.1f, 0.3f),
    )

    val LAST_TICK: Int = (RISE + ARPEGGIO + FLOURISH).maxOf { it.tick }

    fun pitch(semitone: Int): Float = 2.0.pow((semitone - 12) / 12.0).toFloat()

    fun rise(tick: Int): List<ChimeNote> = RISE.filter { it.tick == tick }

    fun arpeggio(tick: Int): List<ChimeNote> = ARPEGGIO.filter { it.tick == tick }

    fun burst(tick: Int, reduced: Boolean): List<ChimeNote> =
        if (reduced) arpeggio(tick) else arpeggio(tick) + FLOURISH.filter { it.tick == tick }
}

internal class SwirlMote(val angle: Double, val radius: Double, val height: Double)

internal object AnticipationPlan {
    const val CAP_TICKS = 60

    private const val RADIUS_WIDE = 0.9
    private const val RADIUS_TIGHT = 0.4
    private const val SPIN_BASE = 0.22
    private const val SPIN_GAIN = 0.3
    private const val MOTES_MIN = 1
    private const val MOTES_MAX = 4
    private const val HEIGHT_LOW = 0.15
    private const val HEIGHT_RISE = 0.55

    fun ramp(tick: Int): Double {
        val t = tick.coerceIn(0, CAP_TICKS).toDouble() / CAP_TICKS
        return t * t * (3.0 - 2.0 * t)
    }

    fun radius(tick: Int): Double = RADIUS_WIDE + (RADIUS_TIGHT - RADIUS_WIDE) * ramp(tick)

    fun spin(tick: Int): Double {
        val t = tick.coerceAtLeast(0).toDouble()
        val held = min(t, CAP_TICKS.toDouble())
        return SPIN_BASE * t + SPIN_GAIN * held * held / (2.0 * CAP_TICKS) + SPIN_GAIN * (t - held)
    }

    fun motes(tick: Int, reduced: Boolean, particles: Boolean): List<SwirlMote> {
        if (reduced || !particles || tick < 0) return emptyList()
        val ramp = ramp(tick)
        val count = MOTES_MIN + ((MOTES_MAX - MOTES_MIN) * ramp).roundToInt()
        val base = spin(tick)
        val radius = radius(tick)
        val height = HEIGHT_LOW + HEIGHT_RISE * ramp
        return List(count) { SwirlMote(base + 2.0 * PI * it / count, radius, height) }
    }
}

internal class CelebrationGate(private val windowNanos: Long) {
    private var armed = false
    private var acceptedAt = 0L

    fun accept(now: Long): Boolean {
        if (armed && now - acceptedAt < windowNanos) return false
        armed = true
        acceptedAt = now
        return true
    }
}

internal class Anticipation(private val staleNanos: Long) {
    private var tick = -1
    private var startedAt = 0L

    val active: Boolean get() = tick >= 0

    fun start(now: Long): Boolean {
        if (active) return false
        tick = 0
        startedAt = now
        return true
    }

    fun next(now: Long): Int? {
        if (!active) return null
        if (now - startedAt > staleNanos) {
            stop()
            return null
        }
        return tick++
    }

    fun stop() {
        tick = -1
    }
}

object LobbyCelebration {
    private const val WINDOW_NANOS = 2_500_000_000L
    private const val STALE_NANOS = 5_000_000_000L
    private const val CHARGE_STALE_NANOS = 20_000_000_000L
    private const val SAME_SPOT = 0.01
    private const val WAVE_ID = "polyplus:lobby/wave"

    private const val TWINKLE_PITCH = 1.1f
    private const val TWINKLE_VOLUME = 0.3f

    private const val SPARK_HEIGHT = 1.8
    private const val SPARK_RING = 0.35
    private const val SPARK_SPREAD_MIN = 0.05
    private const val SPARK_SPREAD_MAX = 0.12
    private const val SPARK_LIFT_MIN = 0.16
    private const val SPARK_LIFT_MAX = 0.26
    private const val TOTEM_HEIGHT = 1.0
    private const val CONFETTI_SPREAD_MIN = 0.06
    private const val GLYPH_RISE = 0.01
    private const val CONFETTI_SPREAD_MAX = 0.2
    private const val CONFETTI_LIFT_MIN = 0.35
    private const val CONFETTI_LIFT_MAX = 0.65
    private const val TOTEM_BOX = 0.3
    private const val TOTEM_SPREAD = 0.15
    private const val TOTEM_LIFT_MIN = 0.35
    private const val TOTEM_LIFT_MAX = 0.5
    private const val GLEAM_RING = 0.6
    private const val GLEAM_LOW = 0.2
    private const val GLEAM_HIGH = 2.0

    private const val CHARGE_CORE = 0.1
    private const val ROD_EVERY = 2
    private const val ROD_DROP = 0.45
    private const val ROD_SPIN = 0.035
    private const val ROD_LIFT = 0.035

    private const val COLUMN_BOX = 0.12
    private const val COLUMN_DRIFT = 0.015
    private const val COLUMN_LIFT_MIN = 0.2
    private const val COLUMN_LIFT_MAX = 0.32
    private const val SHOWER_LIFT = 0.2
    private const val SHOWER_SPEED_MIN = 0.1
    private const val SHOWER_SPEED_MAX = 0.17
    private const val GIFT_GLEAM_RING = 0.75
    private const val GIFT_GLEAM_LOW = 0.3
    private const val GIFT_GLEAM_HIGH = 1.6
    private const val CROWN_SPEED = 0.09
    private const val GLINT_BOX = 0.3

    private val gate = CelebrationGate(WINDOW_NANOS)
    private val charging = Anticipation(CHARGE_STALE_NANOS)
    private var chargeAt: Vec3? = null
    private var step = -1
    private var startedAt = 0L
    private var origin: Vec3? = null
    private var crown: Vec3? = null
    private var reduced = false

    fun celebrate() = start(null, null)

    fun celebrate(origin: Vec3, crown: Vec3? = null) = start(origin, crown)

    fun anticipate(origin: Vec3) {
        if (!LobbyScene.showing() || !LobbyScene.revealStarted()) return
        val held = chargeAt
        if (charging.active && held != null && near(held, origin)) return
        charging.stop()
        charging.start(System.nanoTime())
        chargeAt = origin
        LobbyFlare.charge(origin)
    }

    fun calm() {
        if (chargeAt == null) return
        charging.stop()
        chargeAt = null
        LobbyFlare.dim()
    }

    fun forget() {
        charging.stop()
        chargeAt = null
        step = -1
        origin = null
        crown = null
        LobbyFlare.forget()
    }

    private fun start(from: Vec3?, star: Vec3?) {
        val wasCharging = chargeAt != null
        charging.stop()
        chargeAt = null
        val now = System.nanoTime()
        if (!LobbyScene.showing() || !LobbyScene.revealStarted() || !gate.accept(now)) {
            if (wasCharging) LobbyFlare.dim()
            return
        }
        startedAt = now
        step = 0
        origin = from
        crown = star
        reduced = Motion.reduced
        if (from != null) LobbyFlare.pulse(from, reduced) else if (wasCharging) LobbyFlare.dim()
        notes(0, from != null).forEach(::play)
    }

    fun tick(level: ClientLevel, avatar: LobbyAvatar?, particles: Boolean) {
        build(level, particles)
        LobbyFlare.tick(level)
        burst(level, avatar, particles)
    }

    private fun build(level: ClientLevel, particles: Boolean) {
        val from = chargeAt ?: return
        val at = charging.next(System.nanoTime())
        if (at == null) {
            chargeAt = null
            LobbyFlare.dim()
            return
        }
        ChimePlan.rise(at).forEach(::play)
        for ((index, mote) in AnticipationPlan.motes(at, Motion.reduced, particles).withIndex()) {
            val dx = cos(mote.angle)
            val dz = sin(mote.angle)
            glyph(level, from.x, from.y + CHARGE_CORE, from.z, dx * mote.radius, mote.height, dz * mote.radius)
            if (index == 0 && at % ROD_EVERY == 0) {
                rod(
                    level,
                    from.x + dx * mote.radius, from.y + mote.height - ROD_DROP, from.z + dz * mote.radius,
                    -dz * ROD_SPIN, ROD_LIFT, dx * ROD_SPIN,
                )
            }
        }
    }

    private fun burst(level: ClientLevel, avatar: LobbyAvatar?, particles: Boolean) {
        val at = step
        if (at < 0) return
        val from = origin
        val last = if (from != null) maxOf(BurstPlan.LAST_TICK, ChimePlan.LAST_TICK) else maxOf(CelebrationPlan.LAST_TICK, ChimePlan.LAST_TICK)
        if (at > last || System.nanoTime() - startedAt > STALE_NANOS) {
            step = -1
            origin = null
            crown = null
            return
        }
        step = at + 1
        if (at == 0 && avatar != null && settled(avatar)) LobbyEntrance.wave(avatar)
        if (at > 0) notes(at, from != null).forEach(::play)
        if (from != null) {
            for (cue in BurstPlan.at(at, reduced, crown != null, particles)) cue(level, from, cue)
            return
        }
        for (cue in CelebrationPlan.at(at, reduced)) {
            when {
                cue.kind == CelebrationBeat.TWINKLE -> play(ChimeNote(at, ChimeSound.TWINKLE, TWINKLE_PITCH, TWINKLE_VOLUME))
                particles && avatar != null -> cheer(level, avatar.position(), cue)
            }
        }
    }

    private fun notes(tick: Int, gift: Boolean): List<ChimeNote> =
        if (gift) ChimePlan.burst(tick, reduced) else ChimePlan.arpeggio(tick)

    private fun near(a: Vec3, b: Vec3): Boolean {
        val dx = a.x - b.x
        val dy = a.y - b.y
        val dz = a.z - b.z
        return dx * dx + dy * dy + dz * dz < SAME_SPOT
    }

    private fun settled(avatar: LobbyAvatar): Boolean {
        if (avatar.arrival != LobbyAvatar.Arrival.LANDED || avatar.pose != Pose.STANDING || avatar.spectral || avatar.dismissed) return false
        val playing = (avatar as PlayerEmotesAccess).`polyplus$emoteController`().playing ?: return true
        return playing.id.toString() == WAVE_ID
    }

    private fun cue(level: ClientLevel, lid: Vec3, cue: BurstCue) {
        when (cue.kind) {
            BurstBeat.COLUMN -> repeat(cue.count) {
                rod(
                    level,
                    lid.x + Random.nextDouble(-COLUMN_BOX, COLUMN_BOX), lid.y, lid.z + Random.nextDouble(-COLUMN_BOX, COLUMN_BOX),
                    Random.nextDouble(-COLUMN_DRIFT, COLUMN_DRIFT), Random.nextDouble(COLUMN_LIFT_MIN, COLUMN_LIFT_MAX), Random.nextDouble(-COLUMN_DRIFT, COLUMN_DRIFT),
                )
            }

            BurstBeat.SHOWER -> shower(level, lid.x, lid.y + SHOWER_LIFT, lid.z, cue.count, Random.nextDouble(SHOWER_SPEED_MIN, SHOWER_SPEED_MAX))

            BurstBeat.CONFETTI -> repeat(cue.count) {
                val angle = Random.nextDouble(0.0, 2.0 * PI)
                val spread = Random.nextDouble(CONFETTI_SPREAD_MIN, CONFETTI_SPREAD_MAX)
                spawn(level, CelebrationBeat.TOTEMS, lid.x, lid.y + SHOWER_LIFT, lid.z, cos(angle) * spread, Random.nextDouble(CONFETTI_LIFT_MIN, CONFETTI_LIFT_MAX), sin(angle) * spread)
            }

            BurstBeat.GLEAMS -> repeat(cue.count) { index ->
                val angle = 2.0 * PI * index / cue.count + Random.nextDouble(-0.5, 0.5)
                gleam(
                    level,
                    lid.x + cos(angle) * GIFT_GLEAM_RING, lid.y - GIFT_GLEAM_LOW + Random.nextDouble(0.0, GIFT_GLEAM_HIGH), lid.z + sin(angle) * GIFT_GLEAM_RING,
                )
            }

            BurstBeat.CROWN -> {
                val star = crown ?: return
                shower(level, star.x, star.y, star.z, cue.count, CROWN_SPEED)
                repeat(cue.count / 3) { glint(level, star.x + Random.nextDouble(-GLINT_BOX, GLINT_BOX), star.y + Random.nextDouble(-GLINT_BOX, GLINT_BOX), star.z + Random.nextDouble(-GLINT_BOX, GLINT_BOX)) }
            }

            BurstBeat.GLINT -> {
                val star = crown ?: return
                repeat(cue.count) { glint(level, star.x + Random.nextDouble(-GLINT_BOX, GLINT_BOX), star.y + Random.nextDouble(-GLINT_BOX, GLINT_BOX), star.z + Random.nextDouble(-GLINT_BOX, GLINT_BOX)) }
            }
        }
    }

    private fun shower(level: ClientLevel, x: Double, y: Double, z: Double, count: Int, speed: Double) {
        val golden = PI * (3.0 - sqrt(5.0))
        repeat(count) { index ->
            val rise = 1.0 - 2.0 * (index + 0.5) / count
            val ring = sqrt(1.0 - rise * rise)
            val angle = golden * index + Random.nextDouble(0.0, 0.3)
            val jitter = speed * Random.nextDouble(0.85, 1.15)
            spark(level, x, y, z, cos(angle) * ring * jitter, rise * jitter, sin(angle) * ring * jitter)
        }
    }

    private fun cheer(level: ClientLevel, feet: Vec3, cue: CelebrationCue) {
        repeat(cue.count) { index ->
            val angle = 2.0 * PI * index / cue.count + Random.nextDouble(-0.4, 0.4)
            val dx = cos(angle)
            val dz = sin(angle)
            when (cue.kind) {
                CelebrationBeat.SPARKS -> {
                    val spread = Random.nextDouble(SPARK_SPREAD_MIN, SPARK_SPREAD_MAX)
                    spawn(
                        level, cue.kind,
                        feet.x + dx * SPARK_RING, feet.y + SPARK_HEIGHT, feet.z + dz * SPARK_RING,
                        dx * spread, Random.nextDouble(SPARK_LIFT_MIN, SPARK_LIFT_MAX), dz * spread,
                    )
                }

                CelebrationBeat.TOTEMS -> spawn(
                    level, cue.kind,
                    feet.x + Random.nextDouble(-TOTEM_BOX, TOTEM_BOX), feet.y + TOTEM_HEIGHT, feet.z + Random.nextDouble(-TOTEM_BOX, TOTEM_BOX),
                    dx * TOTEM_SPREAD, Random.nextDouble(TOTEM_LIFT_MIN, TOTEM_LIFT_MAX), dz * TOTEM_SPREAD,
                )

                CelebrationBeat.GLEAMS -> spawn(
                    level, cue.kind,
                    feet.x + dx * GLEAM_RING, feet.y + Random.nextDouble(GLEAM_LOW, GLEAM_HIGH), feet.z + dz * GLEAM_RING,
                    0.0, 0.0, 0.0,
                )

                CelebrationBeat.TWINKLE -> Unit
            }
        }
    }

    //? if > 1.8.9 {
    private fun spawn(level: ClientLevel, kind: CelebrationBeat, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) {
        val type = when (kind) {
            CelebrationBeat.SPARKS -> ParticleTypes.FIREWORK
            CelebrationBeat.TOTEMS -> ParticleTypes.TOTEM_OF_UNDYING
            else -> ParticleTypes.HAPPY_VILLAGER
        }
        level.addAlwaysVisibleParticle(type, x, y, z, vx, vy, vz)
    }

    private fun glyph(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.WAX_ON, x + vx, y + vy, z + vz, 0.0, GLYPH_RISE, 0.0)

    private fun rod(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.WAX_OFF, x, y, z, vx, vy, vz)

    private fun spark(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.FIREWORK, x, y, z, vx, vy, vz)

    private fun gleam(level: ClientLevel, x: Double, y: Double, z: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.HAPPY_VILLAGER, x, y, z, 0.0, 0.0, 0.0)

    private fun glint(level: ClientLevel, x: Double, y: Double, z: Double) =
        level.addAlwaysVisibleParticle(ParticleTypes.WAX_ON, x, y, z, 0.0, 0.0, 0.0)

    private fun play(note: ChimeNote) {
        val event: SoundEvent = when (note.sound) {
            ChimeSound.BELL -> SoundEvents.NOTE_BLOCK_BELL.value()
            ChimeSound.CHIME -> SoundEvents.NOTE_BLOCK_CHIME.value()
            ChimeSound.BLAST -> SoundEvents.FIREWORK_ROCKET_BLAST
            ChimeSound.TWINKLE -> SoundEvents.FIREWORK_ROCKET_TWINKLE
        }
        //~ if >= 26.4 'forUI(event,' -> 'forUI(Holder.direct(event),'
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Holder.direct(event), note.pitch, note.volume))
    }
    //?} else {
    /*private fun spawn(level: ClientLevel, kind: CelebrationBeat, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) {
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, kind != CelebrationBeat.GLEAMS, x, y, z, vx, vy, vz)
    }

    private fun glyph(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        LobbyCompat.glyph(Minecraft.getInstance().particleEngine, x, y, z, vx, vy, vz)

    private fun rod(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, true, x, y, z, vx, vy, vz)

    private fun spark(level: ClientLevel, x: Double, y: Double, z: Double, vx: Double, vy: Double, vz: Double) =
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, true, x, y, z, vx, vy, vz)

    private fun gleam(level: ClientLevel, x: Double, y: Double, z: Double) =
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, false, x, y, z, 0.0, 0.0, 0.0)

    private fun glint(level: ClientLevel, x: Double, y: Double, z: Double) =
        LobbyCompat.cheer(Minecraft.getInstance().particleEngine, false, x, y, z, 0.0, 0.0, 0.0)

    private fun play(note: ChimeNote) {
        val name = when (note.sound) {
            ChimeSound.BELL -> "note.pling"
            ChimeSound.CHIME -> "note.harp"
            ChimeSound.BLAST -> "fireworks.blast"
            ChimeSound.TWINKLE -> "fireworks.twinkle"
        }
        Minecraft.getInstance().soundManager.play(SimpleSoundInstance.forUI(Identifier.fromNamespaceAndPath(name), note.pitch, note.volume))
    }
    *///?}
}
