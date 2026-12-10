package com.fasosoft.vera.feature.speed

import com.fasosoft.vera.feature.speed.SpeedAlertMonitor.Event
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedAlertMonitorTest {
    // Route 90, tolérance 3, délai 3 s, rappel 30 s
    private val settings = SpeedSettings.defaults(SpeedPhrases.loadFrench())
    private val monitor = SpeedAlertMonitor()

    /** Envoie une vitesse chaque seconde de [fromSecond] à [toSecond] et renvoie les évènements. */
    private fun drive(speed: Double, fromSecond: Int, toSecond: Int, s: SpeedSettings = settings) =
        (fromSecond..toSecond).mapNotNull { monitor.onSpeed(speed, it * 1_000L, s) }

    @Test
    fun `aucune alerte sous la limite ni dans la tolerance`() {
        assertTrue(drive(85.0, 0, 60).isEmpty())
        assertTrue(drive(93.0, 61, 120).isEmpty())
    }

    @Test
    fun `seuil sous la limite`() {
        // Ville 50, alerte 2 km/h avant la limite : elle part à 49 km/h, pas à 48
        val early = settings.withLimit("ville", 50).withActiveProfile("ville").withTolerance(-2)
        assertTrue(drive(48.0, 0, 10, early).isEmpty())
        assertEquals(listOf(Event.Alert(49, 50, first = true, loopSeconds = 45)), drive(49.0, 11, 14, early))
    }

    @Test
    fun `alerte apres 3 secondes de depassement`() {
        val events = drive(97.0, 0, 3)
        assertEquals(listOf(Event.Alert(97, 90, first = true, loopSeconds = 60)), events)
    }

    @Test
    fun `pic de moins de 3 secondes ignore`() {
        assertTrue(drive(120.0, 0, 2).isEmpty())
        assertTrue(drive(80.0, 3, 3).isEmpty())
        assertTrue(drive(120.0, 4, 6).isEmpty())
    }

    @Test
    fun `signal en boucle une minute sur route puis rappel toutes les 30 secondes`() {
        // Dépassement dès 0 s, alerte à 3 s ; boucle jusqu'à 63 s ; rappels à 93 s et 123 s
        val events = drive(100.0, 0, 130)
        assertEquals(
            listOf(
                Event.Alert(100, 90, first = true, loopSeconds = 60),
                Event.LoopEnded,
                Event.Alert(100, 90, first = false),
                Event.Alert(100, 90, first = false),
            ),
            events,
        )
    }

    @Test
    fun `la boucle dure 45 secondes en ville et 1 min 30 sur autoroute`() {
        val city = settings.withActiveProfile("ville")
        drive(70.0, 0, 3, city)
        assertTrue(monitor.isLooping)
        assertTrue(drive(70.0, 4, 47, city).isEmpty())
        assertEquals(listOf(Event.LoopEnded), drive(70.0, 48, 48, city))
        assertFalse(monitor.isLooping)
        assertTrue(monitor.isAlerting)

        monitor.reset()
        val highway = settings.withActiveProfile("autoroute")
        drive(130.0, 100, 103, highway)
        assertTrue(drive(130.0, 104, 192, highway).isEmpty())
        assertEquals(listOf(Event.LoopEnded), drive(130.0, 193, 193, highway))
    }

    @Test
    fun `retour sous le seuil pendant la boucle arrete le signal`() {
        drive(100.0, 0, 10)
        assertTrue(monitor.isLooping)
        assertEquals(listOf(Event.Cleared), drive(80.0, 11, 11))
        assertFalse(monitor.isLooping)
    }

    @Test
    fun `retour sous la limite arrete l'alerte`() {
        drive(100.0, 0, 5)
        assertTrue(monitor.isAlerting)
        assertEquals(listOf(Event.Cleared), drive(88.0, 6, 10))
        assertFalse(monitor.isAlerting)
    }

    @Test
    fun `le profil ville abaisse la limite`() {
        val city = settings.withActiveProfile("ville")
        assertEquals(listOf(Event.Alert(60, 50, first = true, loopSeconds = 45)), drive(60.0, 0, 3, city))
    }

    @Test
    fun `alertes desactivees`() {
        assertTrue(drive(150.0, 0, 60, settings.withEnabled(false)).isEmpty())
    }

    @Test
    fun `reset sans alerte en cours ne produit rien`() {
        assertNull(monitor.reset())
    }
}
