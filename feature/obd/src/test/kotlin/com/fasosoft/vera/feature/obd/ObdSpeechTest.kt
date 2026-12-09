package com.fasosoft.vera.feature.obd

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ObdSpeechTest {
    private val speech = ObdSpeech.french()
    private val catalog = DtcCatalog.loadFrench()

    @Test
    fun `codes explained`() {
        assertEquals("Aucun code défaut enregistré.", speech.codes(emptyList()))
        assertEquals(
            "Le voyant moteur est allumé, mais je n'arrive pas à lire le code.",
            speech.codes(emptyList(), milOn = true),
        )
        assertEquals("Le boîtier OBD n'est pas connecté. Vérifie-le sur l'écran Moteur.", speech.codes(null))
        assertEquals(
            "Un code défaut : P 0 4 2 0, efficacité du catalyseur insuffisante, rangée 1. " +
                "Fais-le vérifier au prochain passage au garage.",
            speech.codes(listOf("P0420")),
        )
        assertEquals(
            "Le calculateur signale un nouveau défaut. 2 codes défaut : P 0 3 0 1, ratés d'allumage du cylindre 1. " +
                "P 1 2 3 4, défaut moteur propre au constructeur. Fais vérifier la voiture rapidement.",
            speech.newCodes(listOf("P0301", "P1234")),
        )
    }

    @Test
    fun `catalog falls back to families`() {
        assertTrue(catalog.explain("P0217").serious)
        assertEquals(
            "Défaut lié à l'allumage",
            catalog.explain("P0399").description.replaceFirstChar {
                it.uppercaseChar()
            },
        )
        assertEquals("défaut de communication entre calculateurs", catalog.explain("U0401").description)
        assertFalse(catalog.explain("C1234").serious)
        assertEquals("X9999", catalog.explain("X9999").description)
    }

    @Test
    fun `temperature and battery`() {
        assertEquals("Le moteur est à 90 degrés.", speech.temperature(90, connected = true))
        assertEquals("Le moteur est encore froid : 45 degrés.", speech.temperature(45, connected = true))
        assertEquals("La voiture ne donne pas la température du moteur.", speech.temperature(null, connected = true))
        assertEquals("Le boîtier OBD n'est pas connecté. Vérifie-le sur l'écran Moteur.", speech.temperature(90, false))
        assertEquals(
            "Attention, le moteur chauffe : 108 degrés. Arrête-toi dès que possible.",
            speech.overheating(108),
        )
        assertEquals("La batterie est à 14,1 volts.", speech.battery(14.1, 850, connected = true))
        assertEquals(
            "La batterie est à 12,4 volts moteur tournant : la charge semble faible, fais vérifier l'alternateur.",
            speech.battery(12.4, 850, connected = true),
        )
        assertEquals("La batterie est à 11,6 volts : c'est faible, fais-la vérifier.", speech.battery(11.6, 0, true))
        assertEquals("La batterie est à 12,6 volts.", speech.battery(12.6, null, true))
        assertEquals("Je n'arrive pas à lire la tension de la batterie.", speech.battery(null, 800, true))
    }

    @Test
    fun `coolant alert with hysteresis and reminder`() {
        val monitor = CoolantMonitor()
        assertNull(monitor.onTemperature(95, 0))
        assertEquals(CoolantMonitor.Event.Hot(106), monitor.onTemperature(106, 1_000))
        assertNull(monitor.onTemperature(107, 30_000))
        assertEquals(CoolantMonitor.Event.Hot(107), monitor.onTemperature(107, 61_000))
        assertNull(monitor.onTemperature(102, 70_000))
        assertEquals(CoolantMonitor.Event.Cleared, monitor.onTemperature(99, 80_000))
        assertNull(monitor.onTemperature(99, 90_000))
    }
}
