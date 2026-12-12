package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Test

/** v0.27 : les fonctions de l'appli à la voix, sans voler les commandes existantes. */
class FeatureIntentsTest {
    private val matcher = IntentMatcher.loadFrench()

    private fun check(heard: String, intent: Intent, argument: String?) =
        assertEquals(heard, intent to argument, matcher.match(heard).let { it.intent to it.argument })

    @Test
    fun `echeances administratives`() {
        check("Vera, quand expire mon assurance ?", Intent.DEADLINE, "assurance")
        check("mon assurance elle expire quand", Intent.DEADLINE, "assurance")
        check("quand est ma visite technique", Intent.DEADLINE, "visite-technique")
        check("la visite technique c'est quand", Intent.DEADLINE, "visite-technique")
        check("mes papiers", Intent.DEADLINE, null)
        check("mes échéances", Intent.FOLLOW_UP, null)
    }

    @Test
    fun `prochain entretien d'une piece`() {
        check("quand est la prochaine vidange", Intent.TASK, "vidange")
        check("la vidange c'est quand", Intent.TASK, "vidange")
        check("quand changer les pneus", Intent.TASK, "pneus")
        check("j'ai fait la vidange", Intent.MAINTENANCE_DONE, "vidange")
        check("pneus changés", Intent.MAINTENANCE_DONE, "pneus")
    }

    @Test
    fun `ouvrir un ecran`() {
        check("ouvre le carnet de trajets", Intent.SCREEN, "trajets")
        check("mes trajets", Intent.TRIPS, "semaine")
        check("ouvre le suivi", Intent.SCREEN, "suivi")
        check("ouvre les réglages", Intent.SCREEN, "reglages")
        check("ouvre les réglages de l'autoradio", Intent.OPEN_APP, "SETTINGS")
        check("ouvre le diagnostic", Intent.SCREEN, "moteur")
        check("diagnostic", Intent.OBD, "codes")
        // v0.69 : Vera Mobile
        check("Vera, associe mon téléphone", Intent.SCREEN, "associer-telephone")
        check("associer un téléphone", Intent.SCREEN, "associer-telephone")
        check("ouvre les téléphones associés", Intent.SCREEN, "telephones")
        check("ouvre le téléphone", Intent.OPEN_APP, "PHONE")
    }

    @Test
    fun `reglages et bilans`() {
        check("passe en mode jour", Intent.SETTING, "jour")
        check("mode nuit", Intent.SETTING, "nuit")
        check("parle plus lentement", Intent.SETTING, "lent")
        check("coupe les sons", Intent.SETTING, "sons-off")
        check("coupe la musique", Intent.MEDIA, "pause")
        check("mode ville", Intent.PROFILE, "ville")
        check("quelle est mon autonomie", Intent.REVIEW, "autonomie")
        check("mon dernier trajet", Intent.REVIEW, "dernier-trajet")
        check("combien j'ai roulé aujourd'hui", Intent.REVIEW, "aujourdhui")
        check("combien j'ai roulé ce mois", Intent.TRIPS, "mois")
        check("qu'est-ce que je peux dire ici", Intent.HELP, "ici")
        check("qu'est-ce que tu sais faire", Intent.HELP, null)
    }

    @Test
    fun `motif du dernier trajet`() {
        check("ce trajet était pro", Intent.TRIP_PURPOSE, "pro")
        check("c'était un trajet perso", Intent.TRIP_PURPOSE, "perso")
        check("mon dernier trajet", Intent.REVIEW, "dernier-trajet")
    }

    @Test
    fun `envois par bluetooth`() {
        check("envoie le rapport à mon téléphone", Intent.SHARE, "rapport")
        check("envoie le carnet de trajets", Intent.SHARE, "carnet")
        check("ouvre le carnet de trajets", Intent.SCREEN, "trajets")
        check("envoie la sauvegarde par bluetooth", Intent.SHARE, "sauvegarde")
        check("ouvre le rapport", Intent.SCREEN, "rapport")
    }
}
