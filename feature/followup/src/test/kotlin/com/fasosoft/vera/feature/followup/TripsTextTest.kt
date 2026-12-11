package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** v0.48 : carnet en texte pour le PDF. */
class TripsTextTest {
    @Test
    fun `summary then days, oldest first, no place`() {
        val trips = listOf(
            TripEntry(
                date = LocalDate.of(2026, 12, 9),
                start = LocalTime.of(17, 5),
                minutes = 75,
                km = 52.0,
                amount = 12_500,
            ),
            TripEntry(
                date = LocalDate.of(2026, 12, 8),
                start = LocalTime.of(8, 12),
                minutes = 28,
                km = 12.4,
                purpose = TripPurpose.PRO,
            ),
        )
        val lines = TripsText.markdown(trips, "Corolla", "Décembre 2026").lines()
        assertEquals("# Carnet de trajets — Corolla", lines[0])
        assertTrue(lines.contains("2 trajet(s), 64,4 km, 1 h 43"))
        assertTrue(lines.contains("Dont 12,4 km professionnels"))
        assertTrue(lines.contains("Montant : 12 500 F"))
        val first = lines.indexOf("## Mardi 8 décembre 2026")
        assertEquals("08:12 → 08:40  ·  28 min  ·  12,4 km  ·  pro", lines[first + 1])
        assertEquals(
            "17:05 → 18:20  ·  1 h 15  ·  52,0 km  ·  12 500 F",
            lines[
                lines.indexOf("## Mercredi 9 décembre 2026") +
                    1,
            ],
        )
    }
}
