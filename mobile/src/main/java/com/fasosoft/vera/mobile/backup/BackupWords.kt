package com.fasosoft.vera.mobile.backup

import com.fasosoft.vera.mobile.data.Words

/** La sauvegarde en mots : taille, absence, refus de Vera. */
internal object BackupWords {
    private const val KIB = 1024.0
    private const val MIB = KIB * KIB

    /** « 2,4 Mo », « 830 Ko ». */
    fun size(bytes: Long): String = if (bytes >=
        MIB
    ) {
        "${Words.decimal(bytes / MIB)} Mo"
    } else {
        "${Math.round(bytes / KIB)} Ko"
    }

    /** Pourquoi il n'y a pas encore de copie. */
    fun missing(reason: String?): String = when (reason) {
        "mot-de-passe" ->
            "Vera n’a pas encore de mot de passe de sauvegarde : choisis-le sur l’autoradio " +
                "(Réglages › Sauvegarde), puis synchronise."
        null -> "Pas encore de copie. Elle arrive à la prochaine synchronisation, une fois par jour."
        else -> "Vera n’a pas envoyé de sauvegarde ($reason)."
    }

    /** Refus de Vera quand on lui rend la sauvegarde. */
    fun refused(reason: String?): String = when (reason) {
        "taille" -> "Vera refuse : fichier trop gros."
        "abimee" -> "Le fichier est arrivé abîmé : réessaie."
        "pas-une-sauvegarde" -> "Ce fichier n’est pas une sauvegarde de Vera."
        else -> "Vera n’a pas pu garder la sauvegarde."
    }
}
