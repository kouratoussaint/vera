package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** v1.1.0 : consommation affichée en roulant, lissée sur 30 s (rapport du 30 déc. : 210 et 1 023 L/100). */
class ConsumptionWindowTest {
    private val step = 5_000L

    /** Relevés toutes les 5 s, ([débit L/h], [vitesse km/h]) ; renvoie la dernière valeur. */
    private fun ConsumptionWindow.feed(vararg samples: Pair<Double, Int>, from: Long = 0): Double? {
        var last: Double? = null
        samples.forEachIndexed { i, (rate, speed) -> last = add(rate, speed, from + i * step) }
        return last
    }

    @Test
    fun `steady road gives the plain ratio`() {
        val window = ConsumptionWindow()
        assertEquals(6.0, window.feed(*Array(7) { 3.0 to 50 })!!, 0.001)
    }

    @Test
    fun `starting from a stop no longer shows hundreds of litres`() {
        // Ancien calcul sur le dernier relevé : 10,5 L/h à 5 km/h = 210 L/100
        assertEquals(210.0, EngineReadings(null, null, 5, null, fuelRateLh = 10.5).rawL100!!, 0.001)
        assertNull(EngineReadings(null, null, 5, null, fuelRateLh = 10.5).instantL100)
        // Lissé : un démarrage au milieu d'un trajet à 50 km/h reste raisonnable
        val window = ConsumptionWindow()
        val value = window.feed(3.0 to 50, 3.0 to 50, 3.0 to 50, 3.0 to 50, 10.5 to 5, 12.0 to 25, 6.0 to 45)!!
        // 37,5 L/h·tranche pour 225 km/h·tranche sur les 30 s : 16,7 L/100
        assertEquals(16.7, value, 0.05)
    }

    @Test
    fun `slow traffic gives litres per hour instead`() {
        val window = ConsumptionWindow()
        assertNull(window.feed(*Array(7) { 1.2 to 8 }))
    }

    @Test
    fun `too few readings give nothing`() {
        val window = ConsumptionWindow()
        assertNull(window.feed(3.0 to 50, 3.0 to 50))
        assertEquals(6.0, window.feed(3.0 to 50, from = 10_000L)!!, 0.001)
    }

    @Test
    fun `missing value or lost link starts over`() {
        val window = ConsumptionWindow()
        window.feed(*Array(7) { 3.0 to 50 })
        assertNull(window.add(null, 50, 40_000L))
        assertNull(window.add(3.0, 50, 45_000L))
        window.reset()
        assertNull(window.add(3.0, 50, 200_000L))
    }

    @Test
    fun `only the last 30 seconds count`() {
        val window = ConsumptionWindow()
        window.feed(*Array(7) { 12.0 to 30 })
        assertEquals(6.0, window.feed(*Array(7) { 3.0 to 50 }, from = 35_000L)!!, 0.001)
    }

    @Test
    fun `windowed readings use the window value`() {
        val r = EngineReadings(null, null, 50, null, fuelRateLh = 30.0, windowL100 = 7.5, windowed = true)
        assertEquals(7.5, r.instantL100!!, 0.001)
        assertNull(r.copy(windowL100 = null).instantL100)
    }
}
