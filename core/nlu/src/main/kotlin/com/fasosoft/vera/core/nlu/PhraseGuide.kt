package com.fasosoft.vera.core.nlu

/** Un sujet de la page « Que dire à Vera » et ses phrases d'exemple. */
data class PhraseSection(val title: String, val phrases: List<String>)

/**
 * Page « Que dire à Vera » (v0.61) : une phrase d'exemple par formulation connue, rangée par sujet.
 * Elle se construit à partir du catalogue des intentions, donc elle suit toujours ce que Vera
 * comprend. Les réponses de dialogue (oui, non, annule…) n'y figurent pas.
 */
object PhraseGuide {
    /** Sujets dans l'ordre de la page ; chaque intention du catalogue en a un, ou est dans [HIDDEN]. */
    val SUBJECTS: List<Pair<String, Set<Intent>>> = listOf(
        "Conduite et trajets" to setOf(
            Intent.SPEED,
            Intent.PROFILE,
            Intent.TRIPS,
            Intent.TRIP_PURPOSE,
            Intent.ECO,
            Intent.NAVIGATE,
        ),
        "Voiture et entretien" to setOf(
            Intent.OBD, Intent.FOLLOW, Intent.FOLLOW_UP, Intent.TASK, Intent.MAINTENANCE_DONE, Intent.DEADLINE,
            Intent.DEADLINE_SET, Intent.FUEL, Intent.FUEL_ADD, Intent.ODOMETER, Intent.ODOMETER_SET,
            Intent.HEALTH, Intent.REVIEW, Intent.GARAGE, Intent.SHARE,
        ),
        "Musique, radio et autoradio" to setOf(Intent.MEDIA, Intent.DEVICE, Intent.OPEN_APP),
        "Téléphone" to setOf(Intent.PHONE),
        "Écrans et réglages" to setOf(Intent.SCREEN, Intent.SETTING, Intent.THEME),
        "Jour, heure et conversation" to setOf(
            Intent.TIME,
            Intent.DATE,
            Intent.DAY,
            Intent.SMALL_TALK,
            Intent.GREETING,
            Intent.HELP,
        ),
    )

    /** Réponses de dialogue, sans intérêt hors d'une question de Vera. */
    val HIDDEN: Set<Intent> = setOf(
        Intent.YES, Intent.NO, Intent.CHOICE, Intent.UNDO, Intent.STOP, Intent.END, Intent.THANKS,
        Intent.REPEAT, Intent.UNKNOWN,
    )

    /** La première phrase de chaque formulation, sans doublon, sujet par sujet. */
    fun sections(catalog: IntentCatalog): List<PhraseSection> = SUBJECTS.map { (title, intents) ->
        val phrases = catalog.intentions.filter { it.intention in intents }
            .mapNotNull { it.phrases.firstOrNull() }
            .distinct()
            .map { it.replaceFirstChar(Char::uppercase) }
        PhraseSection(title, phrases)
    }.filter { it.phrases.isNotEmpty() }
}
