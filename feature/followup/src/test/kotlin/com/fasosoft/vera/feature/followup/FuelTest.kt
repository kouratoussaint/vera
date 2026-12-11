package com.fasosoft.vera.feature.followup

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FuelTest {
    private val speech = FuelSpeech.french()
    private val today = LocalDate.of(2026, 12, 20)

    /**
     * Critère d'acceptation de la v0.6 : consommation identique au calcul manuel sur 5 pleins.
     *
     * Calcul manuel :
     * - plein 1 (40 000 km) : point de départ, ses litres ne comptent pas ;
     * - plein 2 (40 450 km) : 36 L pour 450 km → 8,00 L/100 ;
     * - plein 3 (40 800 km, partiel) : 15 L, compté avec le plein suivant ;
     * - plein 4 (41 000 km) : 15 + 23 = 38 L pour 550 km → 6,91 L/100 ;
     * - plein 5 (41 500 km) : 39 L pour 500 km → 7,80 L/100 ;
     * - moyenne : (36 + 38 + 39) / 1 500 × 100 = 7,533 L/100.
     */
    private val fills = listOf(
        FuelFill(1, LocalDate.of(2026, 11, 2), 40_000, 30.0, 25_500),
        FuelFill(2, LocalDate.of(2026, 11, 12), 40_450, 36.0, 30_600),
        FuelFill(3, LocalDate.of(2026, 12, 1), 40_800, 15.0, 12_750, full = false),
        FuelFill(4, LocalDate.of(2026, 12, 4), 41_000, 23.0, 19_550),
        FuelFill(5, LocalDate.of(2026, 12, 18), 41_500, 39.0, 33_150),
    )

    @Test
    fun `five fills match the manual calculation`() {
        val segments = FuelStats.segments(fills)
        assertEquals(listOf(450, 550, 500), segments.map { it.distanceKm })
        assertEquals(8.0, segments[0].consumption, 0.001)
        assertEquals(38.0 / 550 * 100, segments[1].consumption, 0.001)
        assertEquals(7.8, segments[2].consumption, 0.001)
        val summary = FuelStats.summary(fills, today)
        assertEquals(113.0 / 1500 * 100, checkNotNull(summary.average), 0.001)
        assertEquals(7.8, checkNotNull(summary.last), 0.001)
        assertEquals((30_600 + 12_750 + 19_550 + 33_150) / 1500.0 * 100, checkNotNull(summary.costPer100Km), 0.01)
        assertEquals(77.0, summary.monthLiters, 0.001)
        assertEquals(12_750 + 19_550 + 33_150, summary.monthAmount)
    }

    @Test
    fun `average price per litre and curve`() {
        val summary = FuelStats.summary(fills, today)
        val amount = 25_500 + 30_600 + 12_750 + 19_550 + 33_150
        assertEquals(amount / 143.0, checkNotNull(summary.averagePrice), 0.001)
        assertEquals(listOf(8.0, 38.0 / 550 * 100, 7.8), FuelStats.curve(fills))
        assertNull(FuelStats.summary(fills.map { it.copy(amount = null) }, today).averagePrice)
    }

    @Test
    fun `order of entry does not matter`() {
        assertEquals(FuelStats.segments(fills), FuelStats.segments(fills.reversed()))
    }

    @Test
    fun `partial fills before the first full fill and unknown prices`() {
        val list = listOf(
            FuelFill(1, today.minusDays(9), 10_000, 10.0, full = false),
            FuelFill(2, today.minusDays(8), 10_100, 40.0),
            FuelFill(3, today, 10_600, 35.0),
        )
        val summary = FuelStats.summary(list, today)
        assertEquals(7.0, checkNotNull(summary.average), 0.001)
        assertNull(summary.costPer100Km)
        assertNull(summary.monthAmount)
    }

    @Test
    fun `not enough fills`() {
        val summary = FuelStats.summary(fills.take(1), today)
        assertNull(summary.average)
        assertNull(summary.last)
        assertNull(FuelStats.summary(emptyList(), today).lastFill)
    }

    @Test
    fun `spoken answers`() {
        assertEquals(
            "Ta consommation moyenne est de 7,5 litres aux 100 kilomètres. Sur le dernier plein : 7,8.",
            speech.consumption(fills, today),
        )
        assertEquals(
            "Il me faut au moins deux pleins complets pour calculer ta consommation. " +
                "Note tes pleins sur l'écran Carburant.",
            speech.consumption(emptyList(), today),
        )
        assertEquals("Ton dernier plein, il y a 2 jours : 39 litres pour 33150 francs.", speech.lastFill(fills, today))
        assertEquals(
            "Ton dernier plein, aujourd'hui : 39 litres pour 33150 francs.",
            speech.lastFill(fills, today.minusDays(2)),
        )
        assertEquals(
            "Ton dernier plein, hier : 39 litres.",
            speech.lastFill(listOf(fills[4].copy(amount = null)), today.minusDays(1)),
        )
        assertEquals(
            "Aucun plein noté pour l'instant. Ajoute-les sur l'écran Carburant.",
            speech.lastFill(emptyList(), today),
        )
        assertEquals(
            "Ce mois-ci, tu as mis 77 litres de carburant, pour 65450 francs.",
            speech.monthSpending(fills, today),
        )
        assertEquals("Aucun plein noté ce mois-ci.", speech.monthSpending(fills, today.plusMonths(1)))
        assertEquals(
            "Ce mois-ci, tu as mis 12,5 litres de carburant.",
            speech.monthSpending(listOf(FuelFill(date = today, km = 1, liters = 12.5)), today),
        )
    }
}
