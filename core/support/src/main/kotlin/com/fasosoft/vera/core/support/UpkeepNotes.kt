package com.fasosoft.vera.core.support

import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Rappels de la salutation ajoutés en v0.60 : la sauvegarde Google Drive qui ne part plus, et les
 * points signalés « Problème » aux contrôles avant départ. Sans Android ; rien de personnel.
 */
object UpkeepNotes {
    /** Au-delà de ce nombre de jours sans envoi, Vera le dit à la salutation. */
    const val DRIVE_DAYS = 7L

    /** Jours depuis le dernier envoi sur Drive (0 aujourd'hui), null si rien n'est jamais parti. */
    fun daysSince(last: LocalDate?, today: LocalDate): Long? =
        last?.let { ChronoUnit.DAYS.between(it, today).coerceAtLeast(0) }

    /** « aujourd'hui », « hier », « il y a 9 jours ». */
    fun ago(days: Long): String = when (days) {
        0L -> "aujourd'hui"
        1L -> "hier"
        else -> "il y a $days jours"
    }

    /**
     * Rappel à dire aujourd'hui : Drive relié, rien envoyé depuis [DRIVE_DAYS] jours ou jamais,
     * et pas encore rappelé ce jour-là.
     */
    fun driveDue(linked: Boolean, lastUpload: LocalDate?, lastReminded: LocalDate?, today: LocalDate): Boolean {
        val days = daysSince(lastUpload, today)
        return linked && lastReminded != today && (days == null || days >= DRIVE_DAYS)
    }

    /** Phrase du rappel ; [internet] : internet est-il autorisé dans Vera ? */
    fun driveSentence(lastUpload: LocalDate?, today: LocalDate, internet: Boolean): String {
        val days = daysSince(lastUpload, today)
        val state = if (days == null) {
            "Rien n'est encore parti sur ton Google Drive."
        } else {
            "Ta dernière sauvegarde sur Google Drive date de $days jours."
        }
        val hint = if (internet) {
            "Connecte l'autoradio à internet, par exemple au partage de connexion du téléphone."
        } else {
            "Internet est coupé : autorise-le dans Réglages, Internet et mises à jour."
        }
        return "$state $hint"
    }

    /** « Point à régler, signalé aux contrôles : pression des pneus et feux stop. » ; null sans point. */
    fun problemsSentence(points: List<String>): String? {
        if (points.isEmpty()) return null
        val words = points.map { it.replaceFirstChar(Char::lowercase) }
        val list = if (words.size == 1) words.first() else words.dropLast(1).joinToString(", ") + " et " + words.last()
        val title = if (points.size == 1) "Point à régler" else "Points à régler"
        return "$title, signalé aux contrôles : $list."
    }
}
