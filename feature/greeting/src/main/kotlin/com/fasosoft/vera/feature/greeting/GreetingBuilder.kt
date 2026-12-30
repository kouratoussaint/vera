package com.fasosoft.vera.feature.greeting

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Construit la salutation de Vera selon le moment de la journée.
 *
 * Exemple à 19 h 30 : « Bonsoir Awa. Nous sommes mercredi 9 décembre, il est 19 heures 30.
 * Bonne route ce soir, reste prudent. »
 */
class GreetingBuilder(private val phrases: GreetingPhrases, locale: Locale = Locale.FRENCH) {
    private val weekday = DateTimeFormatter.ofPattern("EEEE", locale)
    private val month = DateTimeFormatter.ofPattern("MMMM", locale)

    /** Titre court pour l'écran : « Bonsoir Awa ». */
    fun title(name: String, now: LocalDateTime): String = fill(phrases.titre, name, now)

    /** Phrase complète dite à voix haute au démarrage ; [seatbelt] : suivie du rappel de la ceinture (v1.1.0). */
    fun spoken(name: String, now: LocalDateTime, seatbelt: Boolean = false): String {
        val greeting = fill(phrases.modele, name, now)
        return if (seatbelt && phrases.ceinture.isNotBlank()) "$greeting ${phrases.ceinture}" else greeting
    }

    /** Date en toutes lettres : « mercredi 9 décembre », « lundi 1er juin ». */
    fun dateWords(date: LocalDate): String {
        val day = if (date.dayOfMonth == 1) phrases.premierDuMois else date.dayOfMonth.toString()
        return "${date.format(weekday)} $day ${date.format(month)}"
    }

    /** Heure telle qu'elle se dit : « minuit », « une heure 5 », « 19 heures 30 ». */
    fun timeWords(now: LocalDateTime): String {
        val hour = when (now.hour) {
            MIDNIGHT -> phrases.heures.minuit
            NOON -> phrases.heures.midi
            1 -> phrases.heures.une
            else -> phrases.heures.pluriel.replace("{h}", now.hour.toString())
        }
        return if (now.minute == 0) hour else "$hour ${now.minute}"
    }

    private fun fill(template: String, name: String, now: LocalDateTime): String {
        val period = DayPeriod.of(now.hour)
        val cleanName = name.trim()
        return template
            .replace("{salutation}", phrases.salutations.getValue(period))
            .replace("{prenom}", if (cleanName.isEmpty()) "" else " $cleanName")
            .replace("{date}", dateWords(now.toLocalDate()))
            .replace("{heure}", timeWords(now))
            .replace("{conseil}", phrases.conseils.getValue(period))
    }

    private companion object {
        const val MIDNIGHT = 0
        const val NOON = 12
    }
}
