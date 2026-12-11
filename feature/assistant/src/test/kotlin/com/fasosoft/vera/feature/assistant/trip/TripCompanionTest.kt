package com.fasosoft.vera.feature.assistant.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripCompanionTest {
    private val speech = TalkSpeech.french()
    private val minute = 60_000L

    /** Roule à 60 km/h pendant [minutes], un relevé toutes les 30 s ; renvoie les événements. */
    private fun TripCompanion.drive(fromMinute: Long, minutes: Long): List<TripCompanion.Event> =
        (0 until minutes * 2).mapNotNull { step ->
            onMoved(500.0)
            onTick((fromMinute * 2 + step) * minute / 2, 60.0)
        }

    @Test
    fun `arrival after a real trip`() {
        val trip = TripCompanion()
        assertNull(trip.progress(0))
        assertEquals(emptyList<TripCompanion.Event>(), trip.drive(0, 25))
        assertEquals(TripCompanion.Progress(minutes = 25, km = 24.5), trip.progress(25 * minute))
        assertNull(trip.onTick(27 * minute, 0.0))
        assertEquals(TripCompanion.Event.Arrived(km = 24, minutes = 24), trip.onTick(29 * minute, null))
        assertNull(trip.onTick(40 * minute, 0.0))
    }

    @Test
    fun `short trips go to the log without being announced`() {
        val trip = TripCompanion()
        // 150 m à 8 km/h, puis contact coupé une minute après
        trip.onTick(0, 8.0)
        trip.onMoved(150.0)
        trip.onTick(minute, 8.0)
        assertNull(trip.finish(2 * minute))
        assertEquals(TripCompanion.Ended(150.0, 1, minute), trip.takeEnded())
        assertNull(trip.takeEnded())
        assertNull(trip.progress(3 * minute))
    }

    @Test
    fun `a long trip is still announced and logged`() {
        val trip = TripCompanion()
        trip.drive(0, 25)
        assertEquals(TripCompanion.Event.Arrived(km = 24, minutes = 24), trip.onTick(29 * minute, null))
        assertEquals(24.5, (trip.takeEnded()?.meters ?: 0.0) / 1_000, 0.001)
    }

    @Test
    fun `at night the first break comes after an hour and a half`() {
        val trip = TripCompanion()
        val events = (0 until 100 * 2).mapNotNull { step ->
            trip.onMoved(500.0)
            trip.onTick(step * minute / 2, 60.0, night = step >= 120)
        }
        assertEquals(listOf(TripCompanion.Event.Break(90, night = true)), events)
    }

    @Test
    fun `short moves are not trips`() {
        val trip = TripCompanion()
        trip.drive(0, 2)
        assertNull(trip.onTick(10 * minute, 0.0))
    }

    @Test
    fun `break after two hours then every half hour`() {
        val trip = TripCompanion()
        val events = trip.drive(0, 181)
        assertEquals(
            listOf(TripCompanion.Event.Break(120), TripCompanion.Event.Break(150), TripCompanion.Event.Break(180)),
            events,
        )
    }

    @Test
    fun `phrases`() {
        assertEquals(
            "Fin du trajet, Awa : 24 kilomètres en 24 minutes. À bientôt !",
            speech.event(TripCompanion.Event.Arrived(24, 24), "Awa"),
        )
        assertEquals(
            "Fin du trajet : 130 kilomètres en 1 heure 45. À bientôt !",
            speech.event(TripCompanion.Event.Arrived(130, 105), " "),
        )
        assertEquals(
            "Ça fait 2 heures que tu roules. Une petite pause te ferait du bien. " +
                "Dis : Vera, la station la plus proche, pour trouver où t'arrêter.",
            speech.event(TripCompanion.Event.Break(120), "Awa"),
        )
        assertTrue(speech.event(TripCompanion.Event.Break(90, night = true), "Awa").contains("de nuit la vigilance"))
        assertEquals("1 minute", speech.duration(1))
        assertEquals("1 heure", speech.duration(60))
        assertEquals("Courage, on avance bien.", speech.smallTalk("encourage", 4))
        assertNull(speech.smallTalk("inconnu", 0))
    }

    @Test
    fun `arrival with fuel`() {
        assertEquals(
            "Fin du trajet : 25 kilomètres en 30 minutes. À bientôt ! Environ 2 litres de carburant, soit 1700 francs.",
            speech.event(
                TripCompanion.Event.Arrived(25, 30),
                "",
                com.fasosoft.vera.feature.followup.TripFuel(2.0, 1_700),
            ),
        )
        assertEquals(
            "Fin du trajet : 25 kilomètres en 30 minutes. À bientôt ! Environ 1,5 litres de carburant.",
            speech.event(
                TripCompanion.Event.Arrived(25, 30),
                "",
                com.fasosoft.vera.feature.followup.TripFuel(1.5, null),
            ),
        )
    }

    @Test
    fun `a short stop is not a real break`() {
        val trip = TripCompanion()
        // 1 h 30 de route, arrêt de 10 min (plein) : fin du trajet, mais pas de vraie pause
        trip.drive(0, 90)
        assertTrue(trip.onTick(95 * minute, 0.0) is TripCompanion.Event.Arrived)
        assertNull(trip.onTick(100 * minute, 0.0))
        // La pause tombe après 2 h de conduite en tout, et pas 2 h après le nouveau départ
        val events = trip.drive(100, 40)
        assertEquals(listOf(TripCompanion.Event.Break(120)), events)
    }

    @Test
    fun `a real break starts the count again`() {
        val trip = TripCompanion()
        trip.drive(0, 90)
        trip.onTick(95 * minute, 0.0)
        // 20 min d'arrêt depuis le dernier mouvement : vraie pause
        assertEquals(emptyList<TripCompanion.Event>(), trip.drive(110, 100))
    }

    @Test
    fun `trip report score and average`() {
        val now = java.time.LocalDateTime.of(2026, 12, 11, 18, 0)
        val report = TripReport(
            now,
            km = 25.0,
            minutes = 30,
            speedAlerts = 1,
            eco = com.fasosoft.vera.feature.assistant.pro.EcoSummary(hardBrakings = 2),
        )
        assertEquals(6, report.score)
        assertEquals(50, report.averageKmh)
        assertTrue(report.recent(now.plusMinutes(30)))
        assertFalse(report.recent(now.plusMinutes(31)))
        assertEquals(0, report.copy(speedAlerts = 9).score)
        assertEquals("Note de conduite : 6 sur 10.", speech.score(report))
    }
}
