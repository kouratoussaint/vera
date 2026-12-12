package com.fasosoft.vera.core.support

import org.junit.Assert.assertEquals
import org.junit.Test

class AirRowsTest {
    private val running = AirState(
        on = true,
        ac = true,
        fan = 2,
        temperature = AirTemp.Fahrenheit(76.0),
        outlets = setOf(AirOutlet.FEET, AirOutlet.FACE),
        rearDefrost = false,
    )

    @Test
    fun `rows list only what the box sends`() {
        assertEquals(
            listOf(
                "Clim" to "Allumée",
                "Compresseur (AC)" to "Oui",
                "Ventilation" to "Vitesse 2",
                "Température" to "24 degrés",
                "Sorties d'air" to "Visage et Pieds",
                "Dégivrage de la lunette arrière" to "Non",
            ),
            AirRows.rows(running),
        )
    }

    @Test
    fun `switched off clim is one row`() {
        assertEquals(listOf("Clim" to "Éteinte"), AirRows.rows(running.copy(on = false)))
        assertEquals("Éteinte", AirRows.summary(running.copy(on = false)))
    }

    @Test
    fun `defrost sends the air to the windshield`() {
        val rows = AirRows.rows(running.copy(frontDefrost = true)).toMap()
        assertEquals("Pare-brise", rows["Sorties d'air"])
        assertEquals("Oui", rows["Désembuage du pare-brise"])
    }

    @Test
    fun `summary is short`() {
        assertEquals("Allumée · ventilation 2 · 24 degrés", AirRows.summary(running))
        assertEquals("Ventilation arrêtée", AirRows.summary(AirState(fan = 0)))
        assertEquals("État pas encore reçu", AirRows.summary(AirState(ac = true)))
    }
}
