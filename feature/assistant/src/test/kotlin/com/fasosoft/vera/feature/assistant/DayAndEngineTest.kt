package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.core.nlu.Intent
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.35 : infos du jour et autres mesures du moteur. */
class DayAndEngineTest {
    private val assistant = Assistant.french()
    private fun context(
        day: LocalDate = LocalDate.of(2026, 12, 10),
        obd: ObdSnapshot = ObdSnapshot(),
        tank: Int? = null,
    ) = AssistantContext(
        now = day.atTime(21, 0),
        firstName = "Awa",
        speedKmh = 0,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
        followUp = FollowUp(),
        obd = obd,
        tankLiters = tank,
    )

    private fun say(heard: String, context: AssistantContext = context()) = assistant.respond(heard, context).text

    @Test
    fun `next holiday and today`() {
        assertEquals(
            "Le prochain jour férié est la Fête nationale, vendredi 11 décembre, dans 1 jour.",
            say("prochain jour férié"),
        )
        assertEquals(
            "Oui, aujourd'hui c'est la Fête nationale, jour férié.",
            say("c'est férié aujourd'hui", context(LocalDate.of(2026, 12, 11))),
        )
        assertEquals(
            "Non, aujourd'hui n'est pas férié. Le prochain jour férié est la Fête nationale, vendredi 11 décembre.",
            say("est-ce un jour férié"),
        )
    }

    @Test
    fun `countdowns`() {
        assertEquals("Noël tombe vendredi 25 décembre, dans 15 jours.", say("dans combien de jours est Noël"))
        assertEquals(
            "La Tabaski devrait tomber vers dimanche 16 mai, dans 157 jours environ ; " +
                "la date exacte dépend de la lune.",
            say("dans combien de jours est la Tabaski"),
        )
        assertEquals("Le 1er janvier, c'est dans 22 jours.", say("combien de jours avant le premier janvier"))
        assertEquals("L'Ascension tombe jeudi 6 mai, dans 147 jours.", say("quand tombe l'Ascension"))
    }

    @Test
    fun `weekday week number and sums`() {
        assertEquals("Le 1er mai tombe un samedi.", say("quel jour tombe le premier mai"))
        assertEquals("Nous sommes dans la semaine 50 de l'année.", say("quelle semaine"))
        assertEquals("12 fois 30 font 360.", say("combien font douze fois trente"))
        assertEquals("100 divisé par 8 font 12,5.", say("combien font cent divisé par huit"))
        // v0.64 : entendu ainsi dans le rapport d'essai du 11 déc.
        assertEquals("15 fois 3 font 45.", say("combien font quinze voix droits"))
        assertEquals("On ne peut pas diviser par zéro.", say("calcule dix divisé par zéro"))
    }

    @Test
    fun `easter dates`() {
        assertEquals(LocalDate.of(2027, 3, 28), easter(2027))
        assertEquals(LocalDate.of(2028, 4, 16), easter(2028))
    }

    @Test
    fun `engine readings`() {
        val obd = ObdSnapshot(
            connected = true,
            readings = EngineReadings(
                coolantC = 88,
                rpm = 2100,
                speedKmh = 60,
                voltage = 14.1,
                loadPercent = 35,
                fuelRateLh = 4.2,
                fuelLevelPercent = 40,
                ambientC = 34,
            ),
            codes = emptyList(),
        )
        val car = context(obd = obd, tank = 50)
        assertEquals("Le moteur tourne à 2100 tours par minute.", say("régime moteur", car))
        assertEquals("Il reste environ 40 % de carburant, soit à peu près 20 litres.", say("niveau du réservoir", car))
        assertEquals("Il fait 34 degrés dehors.", say("température extérieure", car))
        assertEquals("En ce moment, tu consommes 7,0 litres aux cent.", say("consommation instantanée", car))
        assertEquals("La voiture ne donne pas la température d'admission.", say("température d'admission", car))
        assertEquals("Le boîtier OBD n'est pas relié : je ne peux pas lire le moteur.", say("régime moteur"))
    }

    @Test
    fun `air state said from the CAN box`() {
        val air = "Clim allumée, ventilation 2, air vers le visage."
        val withAir = context().copy(air = air)
        listOf("état de la clim", "est-ce que la clim est allumée", "où va l'air", "à combien est la ventilation")
            .forEach { assertEquals(it, air, say(it, withAir)) }
        assertEquals(
            "Je ne reçois pas l'état de la clim : le boîtier CAN de l'autoradio ne l'envoie pas pour l'instant. " +
                "Le contact est-il mis ?",
            say("comment est la clim"),
        )
        assertEquals(Intent.SCREEN, assistant.understand("ouvre le boîtier can").intent)
    }
}
