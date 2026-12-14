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
/**
 * Une colonne habituelle du CSV (0.11) et les PID dont elle dépend (au moins un fourni par la
 * voiture, en hexadécimal ; vide : toujours là, comme la batterie lue par le boîtier).
 */
internal enum class Column(val key: String, pids: String, val cell: (EngineReadings) -> String?) {
    SPEED("vitesse_km_h", "0D", { it.speedKmh?.toString() }),
    RPM("regime_tr_min", "0C", { it.rpm?.toString() }),
    COOLANT("liquide_refroidissement_c", "05", { it.coolantC?.toString() }),
    BATTERY("batterie_v", "", { r -> r.voltage?.let { RecordingCsv.decimal(it, 1) } }),
    LOAD("charge_pct", "04", { it.loadPercent?.toString() }),
    RATE("conso_l_h", "5E 10", { r -> r.fuelRateLh?.let { RecordingCsv.decimal(it, 2) } }),
    L100("conso_l_100km", "5E 10", { r -> r.instantL100?.let { RecordingCsv.decimal(it, 1) } }),
    FUEL("reservoir_pct", "2F", { it.fuelLevelPercent?.toString() }),
    INTAKE("air_admission_c", "0F", { it.intakeC?.toString() }),
    AMBIENT("air_exterieur_c", "46", { it.ambientC?.toString() }),
    ;

    val pids: Set<Int> = pids.split(' ').mapNotNull { it.toIntOrNull(COLUMN_HEX) }.toSet()
}

private const val COLUMN_HEX = 16

internal object RecordingCsv {
    /** L'en-tête complet, celui des fichiers d'avant 0.11. */
    val HEADER = header(Column.entries)

    private val format = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss", Locale.ROOT)
    private const val SEP = ';'
    private const val MAX_GAP_MS = 10_000L
    private const val MS_PER_HOUR = 3_600_000.0
    private const val MIN_DISTANCE_KM = 0.5
    private const val HUNDRED = 100.0

    /** Les colonnes que la voiture peut remplir (toutes tant que sa liste n'est pas connue, 0.11). */
    fun columns(supported: Set<Int>): List<Column> = Column.entries.filter { column ->
        supported.isEmpty() || column.pids.isEmpty() || column.pids.any { it in supported }
    }

    /** L'en-tête : date, colonnes habituelles gardées, puis les valeurs en plus (0.10). */
    fun header(columns: List<Column> = Column.entries, extras: List<Pid> = emptyList()) =
        (listOf(DATE) + columns.map { it.key } + extras.map { it.key }).joinToString(SEP.toString())

    fun line(
        at: Long,
        r: EngineReadings,
        columns: List<Column> = Column.entries,
        extras: List<Pair<Pid, Double?>> = emptyList(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): String = (
        listOf(LocalDateTime.ofInstant(Instant.ofEpochMilli(at), zone).format(format)) +
            columns.map { it.cell(r) } +
            extras.map { (pid, value) -> value?.let(pid::plain) }
        ).joinToString(SEP.toString()) { it.orEmpty() }

    /** Résumé d'un fichier : la distance et l'essence sont intégrées relevé après relevé. */
    fun summary(lines: Sequence<String>, zone: ZoneId = ZoneId.systemDefault()): RecordingSummary {
        var points = 0
        var start: Long? = null
        var previous: Long? = null
        var maxSpeed: Int? = null
        var km = 0.0
        var liters = 0.0
        val all = lines.iterator()
        val names = if (all.hasNext()) all.next().split(SEP) else emptyList()
        val where = Where(names.indexOf(Column.SPEED.key), names.indexOf(Column.RATE.key))
        all.asSequence().mapNotNull { parse(it, where, zone) }.forEach { (at, speed, rate) ->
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

    /** Où sont la vitesse et le débit d'essence : lus dans l'en-tête, les colonnes varient (0.11). */
    private class Where(val speed: Int, val rate: Int)

    /** Heure, vitesse et débit d'essence d'une ligne ; null si la ligne est illisible. */
    private fun parse(line: String, where: Where, zone: ZoneId): Triple<Long, Int?, Double?>? {
        val cells = line.split(SEP)
        return runCatching { LocalDateTime.parse(cells[0], format).atZone(zone).toInstant().toEpochMilli() }
            .getOrNull()
            ?.let { at ->
                Triple(
                    at,
                    cells.getOrNull(where.speed)?.toIntOrNull(),
                    cells.getOrNull(where.rate)?.replace(',', '.')?.toDoubleOrNull(),
                )
            }
    }

    fun decimal(value: Double, digits: Int) = String.format(Locale.FRANCE, "%.${digits}f", value)

    private const val DATE = "date_heure"
}
