package org.polyfrost.polyplus.client.lobby

import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.core.BlockPos
import net.minecraft.util.Mth
import net.minecraft.world.level.LightLayer
import kotlin.math.abs

data class LobbyMood(
    val clock: Long,
    val night: Float,
    val golden: Float,
    val aurora: Float,
    val exposure: Float,
    val snow: Boolean,
    val lanterns: Int,
    val interior: Boolean = false,
    val realm: LobbyRealm = LobbyRealm.OVERWORLD,
    /** 0..1 share of the cave ambient lift: full at [CAVE_LIFT_FULL] average light, none at [CAVE_LIFT_NONE]. */
    val caveLift: Float = 0f,
) {
    val dark: Boolean get() = night > LANTERN_NIGHT

    companion object {
        private const val DAY_TICKS = 24000L
        private const val SUNSET = 12800f
        private const val SUNRISE = 23200f
        private const val TWILIGHT = 900f
        private const val GOLDEN_SPAN = 2600f
        private const val COLD_MAX = 0.3f
        private const val COLD_NIGHT_EXPOSURE = 1.08f
        private const val MILD_NIGHT_EXPOSURE = 1.8f
        private const val COLD_DAY_EXPOSURE = 1.3f
        private const val DAY_EXPOSURE = 1.75f
        private const val MAX_LANTERNS = 6
        private const val LIT_RADIUS = 14
        private const val LIT_SEEN = 2500
        private const val LANTERN_NIGHT = 0.5f
        private const val FILL_RADIUS = 8
        private const val FILL_RISE = 4
        private const val BRIGHT_ROOM = 11f
        private const val MAX_FILL = 1.6f
        private const val CAVE_LIFT_FULL = 3f
        private const val CAVE_LIFT_NONE = 6f

        val NEUTRAL = LobbyMood(6000L, 0f, 0f, 0f, DAY_EXPOSURE, false, 0)

        fun darkAt(capturedClock: Long): Boolean = nightAmount(Math.floorMod(capturedClock, DAY_TICKS).toFloat()) > LANTERN_NIGHT

        fun of(level: ClientLevel, aim: BlockPos, capturedClock: Long, interior: Boolean = false, knownLanterns: Int? = null, realm: LobbyRealm = LobbyRealm.OVERWORLD, cave: Boolean = false): LobbyMood {
            if (realm != LobbyRealm.OVERWORLD) return LobbyMood(NEUTRAL.clock, 0f, 0f, 0f, DAY_EXPOSURE * fill(level, aim), false, 0, interior, realm)
            val clock = Math.floorMod(capturedClock, DAY_TICKS)
            if (interior) {
                val light = averageLight(level, aim)
                val lift = if (cave) ((CAVE_LIFT_NONE - light) / (CAVE_LIFT_NONE - CAVE_LIFT_FULL)).coerceIn(0f, 1f) else 0f
                return LobbyMood(clock, 0f, 0f, 0f, DAY_EXPOSURE * fill(light), false, 0, true, caveLift = lift)
            }
            val night = nightAmount(clock.toFloat())
            val biome = level.getBiome(aim).value()
            //? if >= 1.21.4 {
            val snow = biome.coldEnoughToSnow(aim, level.seaLevel)
            //?} else {
            /*val snow = biome.coldEnoughToSnow(aim)
            *///?}
            val cold = if (snow) 1f else 1f - (biome.baseTemperature / COLD_MAX).coerceIn(0f, 1f)
            val lanterns = if (night > LANTERN_NIGHT) knownLanterns ?: (MAX_LANTERNS - litCells(level, aim) / LIT_SEEN).coerceIn(0, MAX_LANTERNS) else 0
            return LobbyMood(
                clock,
                night,
                goldenAmount(clock.toFloat(), night),
                cold * night,
                Mth.lerp(night, Mth.lerp(cold, DAY_EXPOSURE, COLD_DAY_EXPOSURE), Mth.lerp(cold, MILD_NIGHT_EXPOSURE, COLD_NIGHT_EXPOSURE)),
                snow,
                lanterns,
            )
        }

        private fun nightAmount(clock: Float): Float {
            val intoNight = ((clock - SUNSET) / TWILIGHT).coerceIn(0f, 1f)
            val intoDay = ((clock - (SUNRISE - TWILIGHT)) / TWILIGHT).coerceIn(0f, 1f)
            return intoNight * (1f - intoDay)
        }

        private fun goldenAmount(clock: Float, night: Float): Float {
            val toSunset = abs(clock - SUNSET)
            val toSunrise = minOf(abs(clock - SUNRISE), abs(clock + DAY_TICKS - SUNRISE))
            return (1f - minOf(toSunset, toSunrise) / GOLDEN_SPAN).coerceAtLeast(0f) * (1f - night)
        }

        private fun fill(level: ClientLevel, aim: BlockPos): Float = fill(averageLight(level, aim))

        private fun fill(average: Float): Float = Mth.lerp((average / BRIGHT_ROOM).coerceIn(0f, 1f), MAX_FILL, 1f)

        private fun averageLight(level: ClientLevel, aim: BlockPos): Float {
            var cells = 0
            var light = 0
            for (pos in LobbyCompat.between(aim.offset(-FILL_RADIUS, -FILL_RISE, -FILL_RADIUS), aim.offset(FILL_RADIUS, FILL_RISE, FILL_RADIUS))) {
                if (!level.getBlockState(pos).isAir) continue
                cells++
                light += maxOf(level.getBrightness(LightLayer.BLOCK, pos), level.getBrightness(LightLayer.SKY, pos))
            }
            return if (cells == 0) 0f else light.toFloat() / cells
        }

        private fun litCells(level: ClientLevel, aim: BlockPos): Int {
            var lit = 0
            for (pos in LobbyCompat.between(aim.offset(-LIT_RADIUS, -6, -LIT_RADIUS), aim.offset(LIT_RADIUS, 6, LIT_RADIUS))) {
                if (level.getBrightness(LightLayer.BLOCK, pos) >= 8) lit++
            }
            return lit
        }
    }
}
