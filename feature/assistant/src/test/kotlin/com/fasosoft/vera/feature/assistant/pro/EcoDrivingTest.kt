package com.fasosoft.vera.feature.assistant.pro

import org.junit.Assert.assertEquals
import org.junit.Test

class EcoDrivingTest {
    private val speech = ProSpeech.french()

    /** Une mesure par seconde. */
    private fun EcoDriving.drive(vararg kmh: Double, from: Long = 0) =
        kmh.forEachIndexed { i, v -> onSpeed(v, from + i * 1_000L) }

    @Test
    fun `smooth driving counts nothing`() {
        val eco = EcoDriving()
        eco.drive(0.0, 5.0, 10.0, 15.0, 20.0, 25.0, 30.0, 25.0, 20.0)
        assertEquals(EcoSummary(), eco.take())
        assertEquals("Conduite souple, bravo.", speech.ecoTip(EcoSummary()))
    }

    @Test
    fun `one episode counts once`() {
        val eco = EcoDriving()
        // +15 km/h par seconde = 4,2 m/s² pendant trois secondes, puis calme, puis encore
        eco.drive(20.0, 35.0, 50.0, 65.0, 67.0, 68.0, 83.0)
        // Freinage : -15 km/h par seconde
        eco.drive(83.0, 68.0, 53.0, 52.0, from = 7_000)
        assertEquals(EcoSummary(hardAccelerations = 2, hardBrakings = 1), eco.current)
        assertEquals(EcoSummary(hardAccelerations = 2, hardBrakings = 1), eco.take())
        assertEquals(EcoSummary(), eco.current)
    }

    @Test
    fun `gps glitches and long gaps are ignored`() {
        val eco = EcoDriving()
        eco.onSpeed(30.0, 0)
        eco.onSpeed(90.0, 1_000)
        eco.onSpeed(30.0, 10_000)
        eco.onSpeed(80.0, 10_100)
        eco.onSignalLost()
        eco.onSpeed(0.0, 11_000)
        assertEquals(EcoSummary(), eco.take())
    }

    @Test
    fun `high revs from the obd box`() {
        val eco = EcoDriving()
        listOf(2_000, 4_200, 3_800, 4_500, 3_000, 4_100, null).forEach(eco::onRpm)
        assertEquals(2, eco.current.highRevs)
    }

    @Test
    fun `the tip names the most frequent habit`() {
        assertEquals(
            "3 freinages brusques : en anticipant un peu plus, tu ménages les freins et le carburant.",
            speech.ecoTip(EcoSummary(hardAccelerations = 1, hardBrakings = 3)),
        )
        assertEquals(
            "Une accélération brusque : en accélérant plus doucement, tu consommes moins.",
            speech.ecoTip(EcoSummary(hardAccelerations = 1)),
        )
        assertEquals(
            "Le moteur est monté 2 fois haut dans les tours : passe la vitesse supérieure un peu plus tôt.",
            speech.ecoTip(EcoSummary(highRevs = 2)),
        )
        assertEquals(
            "Depuis le départ, conduite souple, bravo.",
            speech.ecoNow(EcoSummary()),
        )
        assertEquals("Pas encore de trajet en cours. Je te ferai un bilan à l'arrivée.", speech.ecoNow(null))
    }
}
