package com.fasosoft.vera.mobile.data

import java.time.LocalDate
import java.time.temporal.IsoFields

/** Les cinq contrôles de la semaine (maquette MobileSuiviOnglets), cochés semaine par semaine. */
internal object WeekChecks {
    val NAMES = listOf(
        "Pression des pneus",
        "Niveau d’huile",
        "Liquide de refroidissement",
        "Lave-glace",
        "Feux et clignotants",
    )

    /** « 2026-W50 ». */
    fun week(date: LocalDate): String =
        "${date.get(IsoFields.WEEK_BASED_YEAR)}-W${date.get(IsoFields.WEEK_OF_WEEK_BASED_YEAR)}"

    /** Ce qui est coché cette semaine ; une coche d'une autre semaine ne compte plus. */
    fun ticked(savedWeek: String?, saved: Set<String>, today: LocalDate): Set<String> =
        if (savedWeek == week(today)) saved.intersect(NAMES.toSet()) else emptySet()
}
