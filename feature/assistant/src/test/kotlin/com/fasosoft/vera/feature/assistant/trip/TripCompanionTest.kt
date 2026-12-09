package com.fasosoft.vera.feature.assistant.trip

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        assertEquals(emptyList<TripCompanion.Event>(), trip.drive(0, 25))
        assertNull(trip.onTick(27 * minute, 0.0))
        assertEquals(TripCompanion.Event.Arrived(km = 24, minutes = 24), trip.onTick(29 * minute, null))
        assertNull(trip.onTick(40 * minute, 0.0))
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
            "Ça fait 2 heures que tu roules. Une petite pause te ferait du bien.",
            speech.event(TripCompanion.Event.Break(120), "Awa"),
        )
        assertEquals("1 minute", speech.duration(1))
        assertEquals("1 heure", speech.duration(60))
        assertEquals("Courage, on avance bien.", speech.smallTalk("encourage", 4))
        assertNull(speech.smallTalk("inconnu", 0))
    }
}
