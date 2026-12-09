package com.fasosoft.vera.core.nlu

import org.junit.Assert.assertEquals
import org.junit.Test

/** Phrases du suivi de la voiture (v0.5), telles que la reconnaissance vocale peut les rendre. */
class FollowUpIntentsTest {
    private val matcher = IntentMatcher.loadFrench()

    private val bench = listOf(
        "vera prochain entretien" to (Intent.FOLLOW_UP to null),
        "c'est quand le prochain entretien" to (Intent.FOLLOW_UP to null),
        "mes échéances" to (Intent.FOLLOW_UP to null),
        "qu'est-ce qu'il faut faire sur la voiture" to (Intent.FOLLOW_UP to null),
        "vera mes rappels" to (Intent.FOLLOW_UP to null),
        "quel est le kilométrage" to (Intent.ODOMETER to null),
        "vera combien de kilomètres" to (Intent.ODOMETER to null),
        "le compteur est à combien" to (Intent.ODOMETER to null),
        "vera vidange faite" to (Intent.MAINTENANCE_DONE to "vidange"),
        "j'ai fait la vidange" to (Intent.MAINTENANCE_DONE to "vidange"),
        "filtre à air changé" to (Intent.MAINTENANCE_DONE to "filtre-air"),
        "j'ai changé les plaquettes de frein" to (Intent.MAINTENANCE_DONE to "plaquettes"),
        "plaquettes de frein changées" to (Intent.MAINTENANCE_DONE to "plaquettes"),
        "vera pneus changés" to (Intent.MAINTENANCE_DONE to "pneus"),
        "courroie de distribution changée" to (Intent.MAINTENANCE_DONE to "courroie"),
        "j'ai changé le liquide de refroidissement" to (Intent.MAINTENANCE_DONE to "refroidissement"),
        "vera ma consommation" to (Intent.FUEL to "consommation"),
        "combien je consomme" to (Intent.FUEL to "consommation"),
        "combien de litres aux cent" to (Intent.FUEL to "consommation"),
        "c'est quand mon dernier plein" to (Intent.FUEL to "dernier"),
        "quand j'ai fait le plein" to (Intent.FUEL to "dernier"),
        "combien j'ai dépensé ce mois" to (Intent.FUEL to "depenses"),
        "véra dépenses de carburant" to (Intent.FUEL to "depenses"),
        "vera le compteur affiche cent quarante huit mille" to (Intent.ODOMETER_SET to null),
        "le compteur indique douze mille" to (Intent.ODOMETER_SET to null),
        "vera codes défaut" to (Intent.OBD to "codes"),
        "pourquoi le voyant moteur est allumé" to (Intent.OBD to "codes"),
        "quelle est la température du moteur" to (Intent.OBD to "temperature"),
        "état de la batterie" to (Intent.OBD to "batterie"),
        "comment ça va vera" to (Intent.SMALL_TALK to "ca-va"),
        "présente-toi" to (Intent.SMALL_TALK to "qui"),
        "je suis fatiguée" to (Intent.SMALL_TALK to "fatigue"),
        "encourage-moi" to (Intent.SMALL_TALK to "encourage"),
        "vera thème carbone" to (Intent.THEME to "carbone"),
        "mets le thème harmattan" to (Intent.THEME to "harmattan"),
        "véra change de thème" to (Intent.THEME to "suivant"),
        "vera change de conducteur" to (Intent.GARAGE to "conducteur-suivant"),
        "c'est quelqu'un d'autre qui conduit" to (Intent.GARAGE to "conducteur-suivant"),
        "vera qui conduit" to (Intent.GARAGE to "qui-conduit"),
        "véra change de voiture" to (Intent.GARAGE to "vehicule-suivant"),
        "on est dans quelle voiture" to (Intent.GARAGE to "quelle-voiture"),
        "vera comment va la voiture" to (Intent.HEALTH to null),
        "quel est l'état de la voiture" to (Intent.HEALTH to null),
        "score de santé" to (Intent.HEALTH to null),
        "vera comment je conduis" to (Intent.ECO to null),
        "un conseil de conduite" to (Intent.ECO to null),
    )

    @Test
    fun `follow-up phrases are understood`() {
        bench.forEach { (heard, expected) ->
            val command = matcher.match(heard)
            assertEquals(heard, expected, command.intent to command.argument)
        }
    }

    @Test
    fun `a task name alone is not a confirmation`() {
        assertEquals(Intent.UNKNOWN, matcher.match("vidange").intent)
    }
}
