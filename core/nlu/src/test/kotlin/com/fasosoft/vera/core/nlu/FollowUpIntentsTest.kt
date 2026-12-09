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
