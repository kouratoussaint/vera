package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.feature.obd.EngineReadings
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Ce qu'on retient d'un enregistrement : relevés, début et fin, vitesse maxi, distance, consommation. */
internal data class RecordingSummary(
    val points: Int,
    val startAt: Long?,
    val endAt: Long?,
    val maxSpeedKmh: Int?,
    val distanceKm: Double,
    val l100: Double?,
) {
    val durationMs: Long get() = if (startAt != null && endAt != null) endAt - startAt else 0L
}

/**
 * Format des enregistrements du boîtier (Vera Mobile 0.9) : un fichier CSV par enregistrement, une
 * ligne par relevé, point-virgule et virgule décimale pour s'ouvrir tel quel dans un tableur en
 * français. Aucune position. Pur, testé sans Android.
 */
internal object RecordingCsv {
    const val HEADER = "date_heure;vitesse_km_h;regime_tr_min;liquide_refroidissement_c;batterie_v;charge_pct;" +
        "conso_l_h;conso_l_100km;reservoir_pct;air_admission_c;air_exterieur_c"

    private val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    private const val SEP = ';'
    private const val MAX_GAP_MS = 10_000L
    private const val MS_PER_HOUR = 3_600_000.0
    private const val MIN_DISTANCE_KM = 0.5
    private const val HUNDRED = 100.0

    /** L'en-tête, avec les colonnes des valeurs en plus (0.10). */
    fun header(extras: List<Pid> = emptyList()) = (listOf(HEADER) + extras.map { it.key }).joinToString(SEP.toString())

    fun line(
        at: Long,
        r: EngineReadings,
        extras: List<Pair<Pid, Double?>> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = (
        listOf(
            LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone).format(format),
            r.speedKmh,
            r.rpm,
            r.coolantC,
            r.voltage?.let { decimal(it, 1) },
            r.loadPercent,
            r.fuelRateLh?.let { decimal(it, 2) },
            r.instantL100?.let { decimal(it, 1) },
            r.fuelLevelPercent,
            r.intakeC,
            r.ambientC,
        ) + extras.map { (pid, value) -> value?.let(pid::plain) }
        ).joinToString(SEP.toString()) { it?.toString().orEmpty() }

    /** Résumé d'un fichier : la distance et l'essence sont intégrées relevé après relevé. */
    fun summary(lines: Sequence<String>, zone: ZoneId = ZoneId.systemDefault()): RecordingSummary {
        var points = 0
        var start: Long? = null
        var previous: Long? = null
        var maxSpeed: Int? = null
        var km = 0.0
        var liters = 0.0
        lines.drop(1).mapNotNull { parse(it, zone) }.forEach { (at, speed, rate) ->
            points++
            if (start == null) start = at
            val gap = previous?.let { (at - it).coerceIn(0L, MAX_GAP_MS) } ?: 0L
            if (speed != null) {
                maxSpeed = maxOf(maxSpeed ?: 0, speed)
                km += speed * gap / MS_PER_HOUR
            }
            if (rate != null) liters += rate * gap / MS_PER_HOUR
            previous = at
        }
        val l100 = (liters / km * HUNDRED).takeIf { km >= MIN_DISTANCE_KM && liters > 0.0 }
        return RecordingSummary(points, start, previous, maxSpeed, km, l100)
    }

    /** Heure, vitesse et débit d'essence d'une ligne ; null si la ligne est illisible. */
    private fun parse(line: String, zone: ZoneId): Triple<Long, Int?, Double?>? {
        val cells = line.split(SEP).takeIf { it.size >= COLUMNS } ?: return null
        return runCatching { LocalDateTime.parse(cells[0], format).atZone(zone).toInstant().toEpochMilli() }
            .getOrNull()
            ?.let { at ->
                Triple(at, cells[COL_SPEED].toIntOrNull(), cells[COL_RATE].replace(',', '.').toDoubleOrNull())
            }
    }

    private fun decimal(value: Double, digits: Int) = String.format(Locale.FRANCE, "%.${digits}f", value)

    private const val COLUMNS = 11
    private const val COL_SPEED = 1
    private const val COL_RATE = 6
}
