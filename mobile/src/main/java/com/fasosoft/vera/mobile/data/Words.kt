package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.mobile.ui.Formats
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Les mots des écrans, à la française et comme sur les maquettes : « 7,1 », « 8 déc. »,
 * « 1er janv. », « dans 1 240 km », « dans 4 mois ». L'appli n'existe qu'en français.
 */
internal object Words {
    private val FRENCH = Locale.FRENCH
    private val MONTH = DateTimeFormatter.ofPattern("MMM", FRENCH)
    private val WEEKDAY = DateTimeFormatter.ofPattern("EEEE", FRENCH)
    private const val DAYS_SHOWN = 60L
    private const val DAYS_IN_MONTH = 30.44
    private const val MONTHS_SHOWN = 24L
    private const val MONTHS_IN_YEAR = 12

    /** « 7,1 » : une décimale (ou [digits]), virgule française. */
    fun decimal(value: Double, digits: Int = 1): String = String.format(FRENCH, "%.${digits}f", value)

    fun thousands(value: Number): String = Formats.thousands(value.toLong())

    /** « 8 déc. », « 1er janv. ». */
    fun dayMonth(date: LocalDate): String = "${day(date)} ${MONTH.format(date)}"

    /** « lundi 8 déc. ». */
    fun weekday(date: LocalDate): String = "${WEEKDAY.format(date)} ${dayMonth(date)}"

    fun date(text: String?): LocalDate? = text?.let { runCatching { LocalDate.parse(it) }.getOrNull() }

    /** « 1 jour », « 23 jours ». */
    fun days(count: Long): String = if (abs(count) == 1L) "$count jour" else "$count jours"

    /** « dans 1 240 km », « dépassé de 300 km ». */
    fun km(remaining: Int): String =
        if (remaining >= 0) "dans ${thousands(remaining)} km" else "dépassé de ${thousands(-remaining)} km"

    /** « aujourd'hui », « dans 23 jours », « dans 4 mois », « dans 6 ans », « en retard de 3 jours ». */
    fun inDays(remaining: Long): String = when {
        remaining < 0 -> "en retard de ${days(-remaining)}"
        remaining == 0L -> "aujourd’hui"
        remaining < DAYS_SHOWN -> "dans ${days(remaining)}"
        else -> "dans ${span(remaining)}"
    }

    /** « 4 mois », « 6 ans » : durée arrondie pour une échéance lointaine. */
    fun span(days: Long): String {
        val months = (days / DAYS_IN_MONTH).roundToLong().coerceAtLeast(1)
        return if (months < MONTHS_SHOWN) "$months mois" else "${months / MONTHS_IN_YEAR} ans"
    }

    private fun day(date: LocalDate) = if (date.dayOfMonth == 1) "1er" else date.dayOfMonth.toString()
}

/** Depuis quand : « à l'instant », « 2 min », « 3 h », « 8 déc. ». */
internal object Ages {
    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR
    private val CLOCK = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
    private val SECONDS = java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")

    /** Null pour « à l'instant ». */
    fun since(nowMs: Long, thenMs: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String? {
        val elapsed = (nowMs - thenMs).coerceAtLeast(0)
        return when {
            elapsed < MINUTE -> null
            elapsed < HOUR -> "${elapsed / MINUTE} min"
            elapsed < DAY -> "${elapsed / HOUR} h"
            else -> Words.dayMonth(java.time.Instant.ofEpochMilli(thenMs).atZone(zone).toLocalDate())
        }
    }

    /** « 12 déc. à 18:36 ». */
    fun moment(ms: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String {
        val time = java.time.Instant.ofEpochMilli(ms).atZone(zone)
        return "${Words.dayMonth(time.toLocalDate())} à ${CLOCK.format(time)}"
    }

    /** « 16:40:05 » : l'heure d'un relevé en direct (boîtier OBD, 0.9). */
    fun clock(ms: Long, zone: java.time.ZoneId = java.time.ZoneId.systemDefault()): String =
        SECONDS.format(java.time.Instant.ofEpochMilli(ms).atZone(zone))
}
