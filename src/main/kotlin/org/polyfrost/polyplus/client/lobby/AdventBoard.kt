package org.polyfrost.polyplus.client.lobby

import com.google.gson.JsonObject
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

internal object AdventLayout {
    const val DAYS = 24

    fun parse(root: JsonObject): Map<String, Int> {
        val layout = LinkedHashMap<String, Int>()
        for ((bone, value) in root.entrySet()) {
            val day = runCatching { value.asInt }.getOrNull() ?: continue
            if (day in 1..DAYS && day !in layout.values) layout[bone] = day
        }
        return layout
    }
}

internal class AdventDoorShape(
    val bone: String,
    val day: Int,
    val pivot: Vector3f,
    val minX: Float,
    val maxX: Float,
    val minY: Float,
    val maxY: Float,
    val front: Float,
    val back: Float,
    val ink: Int = AdventInk.LIGHT,
    val label: AdventRect = AdventRect(minX, maxX, minY, maxY, front),
    val note: AdventRect? = null,
) {
    val hinge: AdventHinge = AdventHinge.of(pivot, minX, maxX, minY, maxY)
}

internal class AdventRect(val minX: Float, val maxX: Float, val minY: Float, val maxY: Float, val front: Float)

internal enum class AdventHinge(val pitch: Boolean, private val sign: Float) {
    LEFT(false, 1f),
    RIGHT(false, -1f),
    BOTTOM(true, -1f),
    TOP(true, 1f);

    fun turn(swing: Double, dest: Quaternionf = Quaternionf()): Quaternionf {
        val angle = radians(swing)
        return if (pitch) dest.rotationX(angle) else dest.rotationY(angle)
    }

    fun degrees(swing: Double): Float = (if (pitch) -swing else swing).toFloat() * sign

    private fun radians(swing: Double): Float = Math.toRadians(swing).toFloat() * sign

    companion object {
        fun of(pivot: Vector3f, minX: Float, maxX: Float, minY: Float, maxY: Float): AdventHinge {
            val edges = listOf(
                LEFT to abs(pivot.x - minX),
                RIGHT to abs(pivot.x - maxX),
                BOTTOM to abs(pivot.y - minY),
                TOP to abs(pivot.y - maxY),
            )
            return edges.minBy { it.second }.first
        }
    }
}

internal class AdventBoardShape(val doors: List<AdventDoorShape>, val board: PropBone?, val shape: GiftShape) {
    private val spin = Quaternionf()
    private val tilt = Quaternionf()

    fun door(day: Int): AdventDoorShape? = doors.firstOrNull { it.day == day }

    fun face(door: AdventDoorShape, swing: Double): List<Vector3f> = List(CORNERS) { Vector3f() }.also { face(door, swing, it) }

    fun face(door: AdventDoorShape, swing: Double, out: List<Vector3f>) {
        place(door, swing, door.minX, door.minY, door.front, out[0])
        place(door, swing, door.maxX, door.minY, door.front, out[1])
        place(door, swing, door.maxX, door.maxY, door.front, out[2])
        place(door, swing, door.minX, door.maxY, door.front, out[3])
    }

    fun label(door: AdventDoorShape, rect: AdventRect, swing: Double, out: List<Vector3f>) {
        place(door, swing, rect.minX, rect.maxY, rect.front, out[0])
        place(door, swing, rect.maxX, rect.maxY, rect.front, out[1])
        place(door, swing, rect.minX, rect.minY, rect.front, out[2])
    }

    fun foot(door: AdventDoorShape, swing: Double): Vector3f = place(door, swing, (door.minX + door.maxX) / 2f, door.minY, door.front, Vector3f())

    fun cubby(door: AdventDoorShape, out: Vector3f = Vector3f()): Vector3f =
        lean(out.set((door.minX + door.maxX) / 2f, (door.minY + door.maxY) / 2f, door.back + CUBBY))

    private fun place(door: AdventDoorShape, swing: Double, x: Float, y: Float, z: Float, out: Vector3f): Vector3f {
        out.set(x, y, z)
        if (swing != 0.0) {
            out.sub(door.pivot)
            door.hinge.turn(swing, spin).transform(out)
            out.add(door.pivot)
        }
        return lean(out)
    }

    private fun lean(at: Vector3f): Vector3f {
        val bone = board ?: return at
        val rotation = bone.rotation
        if (abs(rotation.x) < STILL && abs(rotation.y) < STILL && abs(rotation.z) < STILL) return at
        at.sub(bone.pivot)
        tilt.rotationZYX(-radians(rotation.z), radians(rotation.y), -radians(rotation.x)).transform(at)
        at.add(bone.pivot)
        return at
    }

    private fun radians(degrees: Float): Float = Math.toRadians(degrees.toDouble()).toFloat()

    companion object {
        private const val CUBBY = 2.0f
        const val CORNERS = 4
        private const val STILL = 1e-4f
    }
}

internal object AdventShapes {
    private const val BOARD = "board"

    fun of(geometry: PropGeometry, layout: Map<String, Int>, paint: AdventPaint? = null): AdventBoardShape? {
        val shape = GiftShapes.of(geometry, 1.0, "", BOARD) ?: return null
        val doors = layout.mapNotNull { (name, day) -> geometry.bones[name]?.let { door(geometry, it, day, paint) } }
        if (doors.isEmpty()) return null
        return AdventBoardShape(doors.sortedBy { it.day }, geometry.bones[BOARD], shape)
    }

    private fun door(geometry: PropGeometry, bone: PropBone, day: Int, paint: AdventPaint?): AdventDoorShape? {
        val panel = bone.cubes.maxByOrNull { abs(it.size.x * it.size.y) } ?: return null
        val x0 = min(panel.origin.x, panel.origin.x + panel.size.x)
        val x1 = max(panel.origin.x, panel.origin.x + panel.size.x)
        val y0 = min(panel.origin.y, panel.origin.y + panel.size.y)
        val y1 = max(panel.origin.y, panel.origin.y + panel.size.y)
        val z0 = min(panel.origin.z, panel.origin.z + panel.size.z)
        val z1 = max(panel.origin.z, panel.origin.z + panel.size.z)
        val face = panel.north
        val ink = if (face != null && paint != null) AdventInk.on(paint.luminance(face.uv.x, face.uv.y, face.size.x, face.size.y)) else AdventInk.LIGHT
        val label = geometry.bones[AdventMarkers.label(bone.name)]?.let(::rect) ?: AdventRect(x0, x1, y0, y1, z0)
        val note = geometry.bones[AdventMarkers.note(bone.name)]?.let(::rect)
        return AdventDoorShape(bone.name, day, Vector3f(bone.pivot), x0, x1, y0, y1, z0, z1, ink, label, note)
    }

    private fun rect(bone: PropBone): AdventRect? {
        val panel = bone.cubes.maxByOrNull { abs(it.size.x * it.size.y) } ?: return null
        return AdventRect(
            min(panel.origin.x, panel.origin.x + panel.size.x),
            max(panel.origin.x, panel.origin.x + panel.size.x),
            min(panel.origin.y, panel.origin.y + panel.size.y),
            max(panel.origin.y, panel.origin.y + panel.size.y),
            min(panel.origin.z, panel.origin.z + panel.size.z),
        )
    }
}

internal object AdventMarkers {
    private const val BOW = "_bow"
    private const val NOTE = "_note"
    private const val LABEL = "_label"
    private const val MARK = "_mark"

    fun all(bone: String): List<String> = listOf(bone + BOW, bone + NOTE)

    fun label(bone: String): String = bone + LABEL

    fun note(bone: String): String = bone + NOTE

    fun mark(bone: String): String = bone + MARK

    fun shown(bone: String, look: DoorLook?, open: Boolean): Set<String> = when {
        open || look == null -> emptySet()
        look == DoorLook.READY -> setOf(bone + BOW)
        look == DoorLook.TASKS || look == DoorLook.NOTE -> setOf(bone + NOTE)
        else -> emptySet()
    }

    fun count(look: DoorLook?, tasks: Int, open: Boolean): String? =
        if (!open && tasks > 0 && (look == DoorLook.TASKS || look == DoorLook.NOTE)) (if (tasks > MAX_COUNT) "$MAX_COUNT+" else "$tasks") else null

    private const val MAX_COUNT = 9
}

internal object AdventInk {
    const val LIGHT = 0xFFFFF4DC.toInt()
    const val DARK = 0xFF3A2618.toInt()
    const val NOTE = 0xFF5A2A1A.toInt()
    const val MISSED = 0xFF8C8478.toInt()
    private const val BRIGHT = 0.6

    fun on(luminance: Double): Int = if (luminance > BRIGHT) DARK else LIGHT
}

internal class AdventPaint(private val width: Int, private val height: Int, private val pixels: IntArray, private val textureWidth: Int, private val textureHeight: Int) {
    fun luminance(u: Float, v: Float, du: Float, dv: Float): Double {
        if (width <= 0 || height <= 0 || textureWidth <= 0 || textureHeight <= 0) return 0.0
        val sx = width.toDouble() / textureWidth
        val sy = height.toDouble() / textureHeight
        val x0 = (min(u, u + du) * sx).toInt().coerceIn(0, width - 1)
        val x1 = (max(u, u + du) * sx).toInt().coerceIn(x0 + 1, width)
        val y0 = (min(v, v + dv) * sy).toInt().coerceIn(0, height - 1)
        val y1 = (max(v, v + dv) * sy).toInt().coerceIn(y0 + 1, height)
        var total = 0.0
        var count = 0
        for (y in y0 until y1) for (x in x0 until x1) {
            val argb = pixels[y * width + x]
            if (argb ushr 24 < OPAQUE) continue
            total += (0.2126 * (argb shr 16 and 0xFF) + 0.7152 * (argb shr 8 and 0xFF) + 0.0722 * (argb and 0xFF)) / 255.0
            count++
        }
        return if (count == 0) 0.0 else total / count
    }

    private companion object {
        const val OPAQUE = 128
    }
}

internal object AdventSwing {
    const val OPEN = 100.0
    const val TEASE = 8.0
    const val OPEN_SECONDS = 0.7
    const val TEASE_SECONDS = 0.25
    const val RATTLE = 2.5
    const val RATTLE_RATE = 42.0
    private const val BACK = 1.2

    fun overshoot(t: Double): Double {
        val u = t.coerceIn(0.0, 1.0) - 1.0
        return 1.0 + (BACK + 1.0) * u * u * u + BACK * u * u
    }

    fun smooth(t: Double): Double {
        val u = t.coerceIn(0.0, 1.0)
        return u * u * (3.0 - 2.0 * u)
    }
}

internal class AdventMotion {
    private var from = 0.0
    private var start = 0L
    private var length = 0.0
    private var bounce = false

    var target = 0.0
        private set

    fun aim(next: Double, now: Long, seconds: Double, overshoot: Boolean) {
        if (next == target) return
        from = angle(now)
        target = next
        start = now
        length = seconds
        bounce = overshoot
    }

    fun snap(next: Double) {
        from = next
        target = next
        length = 0.0
    }

    fun angle(now: Long): Double {
        if (length <= 0.0) return target
        val t = (now - start) / NANOS / length
        if (t >= 1.0) return target
        val eased = if (bounce) AdventSwing.overshoot(t) else AdventSwing.smooth(t)
        return from + (target - from) * eased
    }

    private companion object {
        const val NANOS = 1_000_000_000.0
    }
}

internal object AdventFocus {
    const val FILL = 0.82
    const val MAX_INSET = 0.45

    fun reach(width: Double, height: Double, tanHalf: Double, aspect: Double, inset: Double, fill: Double = FILL): Double {
        if (!(tanHalf > 0.0) || !(aspect > 0.0) || !(fill > 0.0)) return Double.NaN
        val share = 1.0 - inset.coerceIn(0.0, MAX_INSET)
        val tall = height / (2.0 * tanHalf * fill)
        val wide = width / (2.0 * tanHalf * aspect * share * fill)
        return max(tall, wide)
    }
}
