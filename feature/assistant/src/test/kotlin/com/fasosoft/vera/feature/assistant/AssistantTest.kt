package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.feature.assistant.pro.EcoSummary
import com.fasosoft.vera.feature.followup.FollowUp
import com.fasosoft.vera.feature.followup.FollowUpCatalog
import com.fasosoft.vera.feature.followup.FuelFill
import com.fasosoft.vera.feature.followup.Garage
import com.fasosoft.vera.feature.followup.Odometer
import com.fasosoft.vera.feature.followup.TripEntry
import com.fasosoft.vera.feature.followup.addDriver
import com.fasosoft.vera.feature.followup.selectDriver
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.speed.SpeedPhrases
import com.fasosoft.vera.feature.speed.SpeedSettings
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AssistantTest {
    private val assistant = Assistant.french()
    private val settings = SpeedSettings.defaults(SpeedPhrases.loadFrench())
    private val context = AssistantContext(
        now = LocalDateTime.of(2026, 12, 9, 19, 30),
        firstName = "Awa",
        speedKmh = 72,
        speedSettings = settings,
        lastSpoken = "Bonsoir Awa.",
    )

    private fun reply(heard: String, ctx: AssistantContext = context) = assistant.respond(heard, ctx)

    @Test
    fun `heure et date`() {
        assertEquals("Il est 19 heures 30.", reply("Vera, quelle heure est-il ?").text)
        assertEquals("Nous sommes mercredi 9 décembre.", reply("on est quel jour").text)
        assertEquals("Demain, nous serons jeudi 10 décembre.", reply("et demain ?").text)
    }

    @Test
    fun `carnet de trajets`() {
        val trips = listOf(
            TripEntry(1, LocalDate.of(2026, 12, 7), LocalTime.of(8, 5), 25, 12.4, null, null),
            TripEntry(2, LocalDate.of(2026, 12, 9), LocalTime.of(7, 30), 170, 141.0, 9.5, 7_000),
            TripEntry(3, LocalDate.of(2026, 11, 20), LocalTime.of(7, 30), 60, 40.0, null, null),
        )
        val withTrips = context.copy(trips = trips)
        assertEquals(
            "Cette semaine : 2 trajets, 153 kilomètres et 3 heures 15 de route, pour environ 9,5 litres.",
            assistant.respond("mes trajets", withTrips).text,
        )
        assertEquals("Aucun trajet noté cette semaine.", assistant.respond("bilan de la semaine", context).text)
        assertEquals(
            "Ce mois-ci : 2 trajets, 153 kilomètres et 3 heures 15 de route, pour environ 9,5 litres.",
            assistant.respond("bilan du mois", withTrips).text,
        )
        assertEquals("45 minutes", hoursAndMinutes(45))
        assertEquals("1 heure", hoursAndMinutes(60))
        assertEquals("2 heures 5", hoursAndMinutes(125))
    }

    @Test
    fun `suite de conversation`() {
        val fresh = Assistant.french()
        assertEquals("De quoi veux-tu que je te reparle ?", fresh.respond("et maintenant", context).text)
        fresh.respond("quelle heure est-il", context)
        val later = context.copy(now = LocalDateTime.of(2026, 12, 9, 19, 45))
        assertEquals("Il est 19 heures 45.", fresh.respond("et maintenant ?", later).text)
        // Une action ne devient pas le sujet : « encore » reprend l'heure
        fresh.respond("mode ville", context)
        assertEquals("Il est 19 heures 30.", fresh.respond("encore", context).text)
    }

    @Test
    fun `applis et musique a la voix`() {
        assertEquals(AssistantReply.Action.OpenApp("RADIO"), reply("Vera, ouvre la radio").action)
        assertEquals(AssistantReply.Action.OpenApp("NAVIGATION"), reply("mets la navigation").action)
        assertEquals(AssistantReply.Action.OpenApp("HOME"), reply("retour à l'accueil").action)
        assertEquals(AssistantReply.Action.Media("next"), reply("morceau suivant").action)
        assertEquals(AssistantReply.Action.Media("pause"), reply("arrête la musique").action)
        assertEquals(AssistantReply.Action.Stop, reply("arrête").action)
        assertEquals(AssistantReply.Action.Media("play"), reply("mets la musique").action)
        assertEquals(AssistantReply.Action.Media("what"), reply("qu'est-ce qui joue").action)
        val speech = assistant.launcher
        assertEquals("J'ouvre la radio.", speech.opened("la radio"))
        assertEquals("C'est « Kalash », de Wizkid, sur VLC.", speech.nowPlaying("Kalash", "Wizkid", "VLC"))
        assertEquals("C'est « Kalash », sur VLC.", speech.nowPlaying("Kalash", null, "VLC"))
        assertEquals("C'est « VLC », sur VLC.", speech.nowPlaying(null, null, "VLC"))
        assertEquals("Je ne trouve pas la radio sur l'autoradio.", speech.missing("la radio"))
    }

    @Test
    fun `vitesse avec et sans GPS`() {
        assertEquals("Tu roules à 72 kilomètres heure. La limite est de 90.", reply("je roule à combien").text)
        assertEquals("Je n'ai pas encore de signal GPS.", reply("ma vitesse", context.copy(speedKmh = null)).text)
    }

    @Test
    fun `changement de profil`() {
        val answer = reply("Vera, mode ville")
        assertEquals("Mode ville : limite à 50.", answer.text)
        assertEquals(AssistantReply.Action.SetSpeedProfile("ville"), answer.action)
    }

    @Test
    fun `profil inconnu des reglages`() {
        val onlyTwo = SpeedSettings(profiles = settings.profiles.take(2), activeProfileId = "route")
        val answer = reply("mode autoroute", context.copy(speedSettings = onlyTwo))
        assertEquals(AssistantReply.Action.None, answer.action)
        assertEquals("Je n'ai pas compris. Dis « aide » pour connaître mes commandes.", answer.text)
    }

    @Test
    fun `repeter et se taire`() {
        assertEquals("Bonsoir Awa.", reply("répète").text)
        assertEquals("Je n'ai encore rien dit.", reply("redis", context.copy(lastSpoken = null)).text)
        val stop = reply("tais-toi")
        assertNull(stop.text)
        assertEquals(AssistantReply.Action.Stop, stop.action)
    }

    @Test
    fun `fin de la conversation`() {
        listOf("c'est terminé", "Vera, c'est fini", "merci c'est tout", "au revoir").forEach { heard ->
            val end = reply(heard)
            assertEquals(heard, AssistantReply.Action.EndConversation, end.action)
            assertEquals("D'accord. Dis « Vera » si tu as besoin de moi.", end.text)
        }
        // « merci » seul reste un remerciement : la conversation continue
        assertEquals(AssistantReply.Action.None, reply("merci").action)
    }

    @Test
    fun `politesse, aide et phrase inconnue`() {
        assertEquals("Bonsoir Awa !", reply("bonsoir Vera").text)
        assertEquals("Avec plaisir.", reply("merci").text)
        assertEquals(true, reply("aide").text?.startsWith("Tu peux me demander par exemple"))
        // v0.61 : et la page « Que dire à Vera » s'ouvre
        assertEquals(AssistantReply.Action.OpenScreen("que-dire"), reply("aide").action)
        assertEquals("Je n'ai pas compris. Dis « aide » pour connaître mes commandes.", reply("chante").text)
        assertEquals(false, reply("chante").understood)
        assertEquals(true, reply("merci").understood)
    }

    @Test
    fun `suivi de la voiture`() {
        val catalog = FollowUpCatalog.loadFrench()
        val today = LocalDate.of(2026, 12, 9)
        val followUp = FollowUp(
            odometer = Odometer(45_000, today),
            tasks = catalog.defaultTasks().map { if (it.id == "vidange") it.copy(lastKm = 40_300) else it },
            deadlines = catalog.defaultDeadlines(),
        )
        val ctx = context.copy(followUp = followUp)
        assertEquals("La vidange est à faire dans 300 kilomètres.", reply("Vera, prochain entretien", ctx).text)
        assertEquals("Le compteur est à environ 45000 kilomètres.", reply("quel est le kilométrage", ctx).text)
        val done = reply("vidange faite", ctx)
        assertEquals("C'est noté pour la vidange, à 45000 kilomètres.", done.text)
        assertEquals(AssistantReply.Action.RecordMaintenance("vidange", 45_000, today), done.action)
        val unknown = reply("vidange faite", context)
        assertEquals(AssistantReply.Action.None, unknown.action)
    }

    @Test
    fun `carburant`() {
        val fills = listOf(
            FuelFill(1, LocalDate.of(2026, 12, 1), 40_000, 30.0, 25_500),
            FuelFill(2, LocalDate.of(2026, 12, 8), 40_500, 40.0, 34_000),
        )
        val ctx = context.copy(followUp = FollowUp(fuel = fills))
        assertEquals("Ta consommation moyenne est de 8 litres aux 100 kilomètres.", reply("ma consommation", ctx).text)
        assertEquals("Ton dernier plein, hier : 40 litres pour 34000 francs.", reply("dernier plein", ctx).text)
        assertEquals(
            "Ce mois-ci, tu as mis 70 litres de carburant, pour 59500 francs.",
            reply("combien j'ai dépensé ce mois", ctx).text,
        )
    }

    @Test
    fun `moteur et petites conversations`() {
        val obd = ObdSnapshot(
            connected = true,
            readings = EngineReadings(coolantC = 92, rpm = 800, speedKmh = 0, voltage = 14.2),
            codes = emptyList(),
        )
        val ctx = context.copy(obd = obd)
        assertEquals("Aucun code défaut enregistré.", reply("Vera, codes défaut", ctx).text)
        assertEquals("Le moteur est à 92 degrés.", reply("température du moteur", ctx).text)
        assertEquals("La batterie est à 14,2 volts.", reply("état de la batterie", ctx).text)
        assertEquals(
            "Le boîtier OBD n'est pas connecté. Vérifie-le sur l'écran Moteur.",
            reply("voyant moteur", context).text,
        )
        assertEquals(true, reply("qui es-tu", ctx).text?.startsWith("Je suis Vera"))
        assertEquals(true, reply("je suis fatigué", ctx).text?.contains("pause"))
        assertEquals(true, reply("ça va Vera", ctx).text?.isNotBlank())
    }

    @Test
    fun `changement de theme`() {
        assertEquals(AssistantReply(null, AssistantReply.Action.SetTheme("carbone")), reply("Vera, thème carbone"))
        assertEquals(AssistantReply(null, AssistantReply.Action.SetTheme("suivant")), reply("change de thème"))
    }

    @Test
    fun `kilometrage dicte`() {
        assertEquals(
            AssistantReply(
                "C'est noté : le compteur affiche 148320 kilomètres.",
                AssistantReply.Action.SetOdometer(148_320),
            ),
            reply("Vera, le compteur affiche cent quarante huit mille trois cent vingt"),
        )
        assertEquals(
            AssistantReply.Action.SetOdometer(97_000),
            reply("le compteur est à quatre vingt dix sept mille").action,
        )
        val noNumber = reply("le compteur affiche")
        assertEquals(AssistantReply.Action.None, noNumber.action)
        assertEquals(true, noNumber.text?.startsWith("Je n'ai pas compris le kilométrage"))
    }
}

class AssistantProTest {
    private val assistant = Assistant.french()
    private val garage = Garage.initial("Corolla", "Awa").addVehicle("Hilux").addDriver("Issa").selectDriver(1)
    private val context = AssistantContext(
        now = LocalDateTime.of(2026, 12, 9, 19, 30),
        firstName = "Awa",
        speedKmh = 72,
        speedSettings = SpeedSettings.defaults(SpeedPhrases.loadFrench()),
        lastSpoken = null,
        garage = garage,
    )

    private fun reply(heard: String, ctx: AssistantContext = context) = assistant.respond(heard, ctx)

    @Test
    fun `drivers and vehicles by voice`() {
        assertEquals(AssistantReply("C'est Awa qui conduit."), reply("vera qui conduit"))
        assertEquals(
            AssistantReply("Bonjour Issa, je prends tes réglages de vitesse.", AssistantReply.Action.NextDriver),
            reply("change de conducteur"),
        )
        assertEquals(AssistantReply("Tu es dans Hilux."), reply("quelle voiture"))
        assertEquals(
            AssistantReply("Je passe au carnet de Corolla.", AssistantReply.Action.NextVehicle),
            reply("change de voiture"),
        )
    }

    @Test
    fun `a single driver or vehicle cannot be switched`() {
        val alone = context.copy(garage = Garage.initial("Corolla", ""))
        assertEquals(AssistantReply.Action.None, reply("conducteur suivant", alone).action)
        assertEquals(
            "Il n'y a qu'un véhicule. Ajoute-en dans Réglages, Véhicules et conducteurs.",
            reply("voiture suivante", alone).text,
        )
        assertEquals("Le conducteur n'a pas encore donné son prénom.", reply("qui conduit", alone).text)
    }

    @Test
    fun `health and eco driving`() {
        assertEquals("Santé de la voiture : 100 sur 100, rien à signaler.", reply("comment va la voiture").text)
        assertEquals(
            "Depuis le départ, un freinage brusque : en anticipant un peu plus, tu ménages les freins et le carburant.",
            reply("comment je conduis", context.copy(eco = EcoSummary(hardBrakings = 1))).text,
        )
    }
}
