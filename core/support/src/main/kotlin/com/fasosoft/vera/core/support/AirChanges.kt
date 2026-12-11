package com.fasosoft.vera.core.support

/**
 * v0.54 : ce qui a changé dans la clim, dit en peu de mots quand le conducteur touche une molette
 * (« Ventilation 3. », « 24 degrés. », « Clim coupée, air vers les pieds. »). Réglage « Annoncer
 * les changements de la clim », désactivé par défaut. Vera lit seulement, elle ne commande rien.
 */
object AirChanges {
    /** Phrase des changements de [before] à [after], ou `null` s'il n'y a rien à dire. */
    fun describe(before: AirState, after: AirState): String? = when {
        after == before -> null
        after.on == false -> "La clim est éteinte.".takeIf { before.on != false }
        before.on == false -> CanAir.sentence(after)
        else -> differences(before, after)
    }

    private fun differences(before: AirState, after: AirState): String? {
        val parts = listOfNotNull(
            changed(before.ac, after.ac) { if (it) "clim allumée" else "clim coupée" },
            changed(before.fan, after.fan) { if (it == 0) "ventilation arrêtée" else "ventilation $it" },
            changed(before.temperature, after.temperature) { CanAir.spoken(it) },
            CanAir.outletWords(after).takeIf { it != CanAir.outletWords(before) },
            changed(before.recycle, after.recycle) { if (it) "air recyclé" else "air de l'extérieur" },
            changed(before.frontDefrost, after.frontDefrost) {
                if (it) "désembuage du pare-brise" else "désembuage arrêté"
            },
            changed(before.rearDefrost, after.rearDefrost) {
                if (it) "dégivrage de la lunette arrière" else "dégivrage arrière arrêté"
            },
        )
        return parts.takeIf { it.isNotEmpty() }
            ?.joinToString(", ")
            ?.replaceFirstChar { it.uppercase() }
            ?.plus(".")
    }

    private fun <T : Any> changed(before: T?, after: T?, words: (T) -> String): String? =
        after?.takeIf { it != before }?.let(words)
}
