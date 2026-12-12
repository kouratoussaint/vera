package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpCatalog
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.27 : les fonctions de l'appli à la voix. */
class FeaturesTest {
    private val assistant = Assistant.french()
    private val today = LocalDate.of(2026, 12, 10)
    private val catalog = FollowUpCatalog.loadFrench()
    private val followUp = FollowUp(
        odometer = Odometer(147_000, today),
        tasks = catalog.defaultTasks().map {
            if (it.id == "vidange") it.doneAt(143_240, LocalDate.of(2026, 9, 1)) else it
        },
        deadlines = catalog.defaultDeadlines().map {
            if (it.id == "assurance") it.copy(dueDate = LocalDate.of(2026, 12, 31)) else it
        },
        fuel = listOf(
            FuelFill(date = LocalDate.of(2026, 11, 10), km = 146_000, liters = 40.0),
            FuelFill(date = LocalDate.of(2026, 12, 1), km = 146_600, liters = 45.0),
        ),
    )
    private val context = AssistantContext(
        now = LocalDateTime.of(today, LocalTime.of(17, 30)),
        firstName = "Awa",
        speedKmh = 0,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
        followUp = followUp,
        trips = listOf(
            TripEntry(date = today, start = LocalTime.of(7, 55), minutes = 22, km = 11.6),
            TripEntry(date = today, start = LocalTime.of(12, 5), minutes = 3, km = 0.4),
            TripEntry(date = today.minusDays(1), start = LocalTime.of(18, 0), minutes = 40, km = 30.0),
        ),
        screen = "suivi",
    )

    private fun say(heard: String, ctx: AssistantContext = context) = assistant.respond(heard, ctx)

    @Test
    fun `echeances`() {
        assertEquals("L'assurance expire le jeudi 31 décembre, dans 21 jours.", say("quand expire mon assurance").text)
        assertEquals(
            "La date de la visite technique n'est pas encore notée. Indique-la sur l'écran Suivi.",
            say("quand est ma visite technique").text,
        )
        assertEquals("L'assurance expire le jeudi 31 décembre, dans 21 jours.", say("mes papiers").text)
    }

    @Test
    fun `prochain entretien d'une piece`() {
        // Vidange tous les 5 000 km : faite à 143 240, prévue à 148 240
        assertEquals(
            "Prochaine échéance pour la vidange : à 148 240 kilomètres, dans 1 240 kilomètres.",
            say("quand est la prochaine vidange").text,
        )
    }

    @Test
    fun `ecrans et reglages`() {
        val open = say("ouvre le carnet de trajets")
        assertEquals("J'ouvre le carnet de trajets.", open.text)
        assertEquals(AssistantReply.Action.OpenScreen("trajets"), open.action)
        val night = say("passe en mode nuit")
        assertEquals(AssistantReply.Action.ChangeSetting("nuit"), night.action)
        assertEquals(AssistantReply.Action.ChangeSetting("lent"), say("parle plus lentement").action)
        // v0.69 : association d'un téléphone à l'arrêt seulement
        val pair = say("associe mon téléphone")
        assertEquals(AssistantReply.Action.OpenScreen("associer-telephone"), pair.action)
        val moving = say("associe mon téléphone", context.copy(speedKmh = 60))
        assertEquals(AssistantReply.Action.None, moving.action)
        assertEquals(true, moving.text.orEmpty().contains("à l'arrêt"))
    }

    @Test
    fun `bilans`() {
        assertEquals("Aujourd'hui : 2 trajets, 12 kilomètres en 25 minutes.", say("mes trajets d'aujourd'hui").text)
        assertEquals(
            "Ton dernier trajet, aujourd'hui à 12h05 : 400 mètres en 3 minutes.",
            say("mon dernier trajet").text,
        )
        assertEquals(
            "Je n'ai pas le niveau de carburant : il faut le boîtier OBD branché et connecté.",
            say("mon autonomie").text,
        )
        val obd = ObdSnapshot(connected = true, readings = EngineReadings(90, 800, 0, 14.1, fuelLevelPercent = 50))
        // 50 % de 50 L = 25 L, à 7,5 L/100 (45 L sur 600 km) : 333 km
        assertEquals(
            "Il reste environ 50 % de carburant, soit à peu près 333 kilomètres.",
            say("quelle est mon autonomie", context.copy(obd = obd, tankLiters = 50)).text,
        )
        assertEquals(
            "Ce mois-ci : l'assurance le jeudi 31 décembre.",
            say("mes échéances du mois").text.orEmpty().substringBefore(" ;").let {
                if (it.endsWith(".")) it else "$it."
            },
        )
    }

    @Test
    fun `aide de l'ecran ouvert`() {
        assertEquals(true, say("qu'est-ce que je peux dire ici").text.orEmpty().startsWith("Sur le suivi"))
        assertEquals(
            true,
            say("que puis-je dire", context.copy(screen = null)).text.orEmpty().startsWith("Tu peux me demander"),
        )
    }

    @Test
    fun `saisies a la voix`() {
        val insurance = say("mon assurance expire le trente et un mars")
        assertEquals("C'est noté : l'assurance expire le mercredi 31 mars.", insurance.text)
        assertEquals(AssistantReply.Action.SetDeadline("assurance", LocalDate.of(2027, 3, 31)), insurance.action)
        assertEquals(
            "Je n'ai pas compris la date. Dis par exemple : mon assurance expire le trente et un mars.",
            say("mon assurance expire le").text,
        )
        val fill = say("j'ai fait le plein de quarante litres pour trente mille francs")
        assertEquals("C'est noté : un plein de 40 litres pour 30 000 francs, à 147 000 kilomètres.", fill.text)
        assertEquals(AssistantReply.Action.AddFuel(40.0, 30_000, 147_000), fill.action)
        val done = say("vidange faite à cent quarante-huit mille")
        assertEquals(AssistantReply.Action.RecordMaintenance("vidange", 148_000, today), done.action)
    }
}
