package com.fasosoft.vera.feature.greeting

import java.time.Instant
import java.time.LocalDate
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Lever et coucher du soleil calculés sans internet (F28), par l'équation du lever du soleil
 * (précision de quelques minutes, largement suffisante pour passer du thème de nuit au thème de jour).
 */
object SunTimes {
    /** Lever et coucher pour la date [date] (UTC) au point donné ; `null` les jours sans lever ni coucher. */
    fun of(date: LocalDate, latitude: Double, longitude: Double): Pair<Instant, Instant>? {
        val n = date.toEpochDay() - J2000_EPOCH_DAY + LEAP_CORRECTION
        val meanSolarNoon = n - longitude / FULL_TURN
        val anomaly = Math.toRadians((ANOMALY_0 + ANOMALY_RATE * meanSolarNoon).mod(FULL_TURN))
        val center = CENTER_1 * sin(anomaly) + CENTER_2 * sin(2 * anomaly) + CENTER_3 * sin(THIRD * anomaly)
        val eclipticDegrees = (Math.toDegrees(anomaly) + center + HALF_TURN + PERIHELION).mod(FULL_TURN)
        val eclipticLongitude = Math.toRadians(eclipticDegrees)
        val transit = J2000 + meanSolarNoon + EOT_1 * sin(anomaly) - EOT_2 * sin(2 * eclipticLongitude)
        val declination = asin(sin(eclipticLongitude) * sin(Math.toRadians(AXIAL_TILT)))
        val lat = Math.toRadians(latitude)
        val cosHourAngle = (sin(Math.toRadians(HORIZON)) - sin(lat) * sin(declination)) / (cos(lat) * cos(declination))
        if (cosHourAngle !in -1.0..1.0) return null
        val hourAngle = Math.toDegrees(acos(cosHourAngle)) / FULL_TURN
        return instant(transit - hourAngle) to instant(transit + hourAngle)
    }

    /** Vrai entre le lever et le coucher du soleil. */
    fun isDay(now: Instant, latitude: Double, longitude: Double): Boolean {
        val date = LocalDate.ofEpochDay(now.epochSecond / SECONDS_PER_DAY)
        val (rise, set) = of(date, latitude, longitude) ?: return latitude * declinationSign(date) > 0
        return now >= rise && now < set
    }

    /** Jours polaires : le soleil reste levé l'été de l'hémisphère concerné. */
    private fun declinationSign(date: LocalDate): Int = if (date.monthValue in SUMMER_NORTH) 1 else -1

    private fun instant(julianDay: Double): Instant =
        Instant.ofEpochMilli(((julianDay - UNIX_EPOCH_JULIAN) * MILLIS_PER_DAY).toLong())

    private const val J2000 = 2_451_545.0
    private const val J2000_EPOCH_DAY = 10_957L
    private const val LEAP_CORRECTION = 0.0008
    private const val UNIX_EPOCH_JULIAN = 2_440_587.5
    private const val FULL_TURN = 360.0
    private const val HALF_TURN = 180.0
    private const val ANOMALY_0 = 357.5291
    private const val ANOMALY_RATE = 0.98560028
    private const val CENTER_1 = 1.9148
    private const val CENTER_2 = 0.0200
    private const val CENTER_3 = 0.0003
    private const val PERIHELION = 102.9372
    private const val EOT_1 = 0.0053
    private const val EOT_2 = 0.0069
    private const val AXIAL_TILT = 23.4397
    private const val HORIZON = -0.833
    private const val SECONDS_PER_DAY = 86_400L
    private const val MILLIS_PER_DAY = 86_400_000.0
    private const val THIRD = 3
    private const val APRIL = 4
    private const val SEPTEMBER = 9
    private val SUMMER_NORTH = APRIL..SEPTEMBER
}
