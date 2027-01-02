package org.polyfrost.polyplus.client.lobby

import java.time.Instant
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object SunClock {
    private const val ZONES = "/assets/polyplus/lobby/zones.txt"
    private const val DAY_TICKS = 24000
    private const val NOON = 6000.0
    private const val SUNSET = 12800.0
    private const val DARK = 13700.0
    private const val MIDNIGHT = 18000.0
    private const val TWILIGHT_DEGREES = 6.0
    private const val HALF_ZONE_DEGREES = 7.5
    private const val SECONDS_PER_DEGREE = 240.0
    private const val MIN_SPAN = 1e-3
    private const val SUNRISE_TICK = -800
    private const val DAYLIGHT_TICKS = 13600
    private const val DIAL_SUNRISE = 360f
    private const val DIAL_HALF = 720f
    private const val DIAL_DAY = 1440f

    class Place(val latitude: Double, val longitude: Double)

    private val cities: Map<String, Place> by lazy {
        val text = SunClock::class.java.getResourceAsStream(ZONES)?.use { it.readBytes().decodeToString() }.orEmpty()
        text.lineSequence().filter { it.isNotBlank() }.associate { line ->
            val (id, lat, lon) = line.split(' ')
            id to Place(lat.toDouble(), lon.toDouble())
        }
    }

    @Volatile
    private var cached: Pair<ZoneId, Place>? = null

    fun place(zone: ZoneId = ZoneId.systemDefault()): Place {
        cached?.takeIf { it.first == zone }?.let { return it.second }
        val meridian = zone.rules.getStandardOffset(Instant.now()).totalSeconds / SECONDS_PER_DEGREE
        val city = cities[zone.id]
        val place = when {
            city == null -> Place(0.0, meridian)
            abs(wrap(city.longitude - meridian)) <= HALF_ZONE_DEGREES -> Place(city.latitude, meridian)
            else -> city
        }
        cached = zone to place
        return place
    }

    fun clock(now: Instant = Instant.now(), place: Place = place()): Long {
        val days = now.toEpochMilli() / 86_400_000.0 - 10957.5
        val anomaly = Math.toRadians(357.529 + 0.98560028 * days)
        val meanLongitude = 280.459 + 0.98564736 * days
        val longitude = Math.toRadians(meanLongitude + 1.915 * sin(anomaly) + 0.020 * sin(2 * anomaly))
        val obliquity = Math.toRadians(23.439 - 0.00000036 * days)
        val ascension = Math.toDegrees(atan2(cos(obliquity) * sin(longitude), cos(longitude)))
        val declination = Math.toDegrees(asin(sin(obliquity) * sin(longitude)))
        val sidereal = (18.697374558 + 24.06570982441908 * days) * 15
        val hourAngle = wrap(sidereal + place.longitude - ascension)
        val lat = Math.toRadians(place.latitude)
        val dec = Math.toRadians(declination)
        val altitude = Math.toDegrees(asin(sin(lat) * sin(dec) + cos(lat) * cos(dec) * cos(Math.toRadians(hourAngle))))
        val noonAltitude = 90 - abs(place.latitude - declination)
        val midnightDepth = 90 - abs(place.latitude + declination)
        val afternoon = afternoonClock(altitude, noonAltitude, midnightDepth)
        val clock = if (hourAngle < 0) 2 * NOON - afternoon else afternoon
        return Math.floorMod(clock.toLong(), DAY_TICKS.toLong())
    }

    fun dialMinute(clock: Long): Float {
        val sinceSunrise = Math.floorMod(clock - SUNRISE_TICK, DAY_TICKS.toLong()).toFloat()
        return if (sinceSunrise < DAYLIGHT_TICKS) {
            DIAL_SUNRISE + DIAL_HALF * sinceSunrise / DAYLIGHT_TICKS
        } else {
            (DIAL_SUNRISE + DIAL_HALF + DIAL_HALF * (sinceSunrise - DAYLIGHT_TICKS) / (DAY_TICKS - DAYLIGHT_TICKS)) % DIAL_DAY
        }
    }

    private fun afternoonClock(altitude: Double, noonAltitude: Double, midnightDepth: Double): Double {
        if (altitude >= 0) return SUNSET - (SUNSET - NOON) * (altitude / noonAltitude.coerceAtLeast(MIN_SPAN)).coerceAtMost(1.0)
        val depth = -altitude
        val twilight = TWILIGHT_DEGREES.coerceAtMost(midnightDepth)
        if (depth <= twilight) return SUNSET + (DARK - SUNSET) * depth / TWILIGHT_DEGREES
        return DARK + (MIDNIGHT - DARK) * ((depth - twilight) / (midnightDepth - twilight).coerceAtLeast(MIN_SPAN)).coerceAtMost(1.0)
    }

    private fun wrap(degrees: Double): Double = (degrees + 180).mod(360.0) - 180
}
