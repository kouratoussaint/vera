package com.fasosoft.vera.core.support

/**
 * Clim à l'écran (v0.59, tuile Clim de Voiture) : l'état lu sur le boîtier CAN, une ligne par
 * réglage envoyé, et un résumé court pour la tuile. Lecture seule, comme [CanAir].
 */
object AirRows {
    /** Lignes « nom, valeur » dans l'ordre de l'écran ; seulement ce que le boîtier envoie. */
    fun rows(state: AirState): List<Pair<String, String>> {
        if (state.on == false) return listOf("Clim" to "Éteinte")
        return listOfNotNull(
            state.on?.let { "Clim" to "Allumée" },
            state.ac?.let { "Compresseur (AC)" to onOff(it) },
            state.fan?.let { "Ventilation" to if (it == 0) "Arrêtée" else "Vitesse $it" },
            state.temperature?.let { "Température" to CanAir.spoken(it).replaceFirstChar(Char::uppercase) },
            outlets(state)?.let { "Sorties d'air" to it },
            state.auto?.let { "Réglage automatique" to onOff(it) },
            state.recycle?.let { "Air recyclé" to onOff(it) },
            state.frontDefrost?.let { "Désembuage du pare-brise" to onOff(it) },
            state.rearDefrost?.let { "Dégivrage de la lunette arrière" to onOff(it) },
        )
    }

    /** Résumé de la tuile : « Allumée · ventilation 2 · 24 degrés ». */
    fun summary(state: AirState): String {
        if (state.on == false) return "Éteinte"
        val parts = listOfNotNull(
            "Allumée".takeIf { state.on == true },
            state.fan?.let { if (it == 0) "ventilation arrêtée" else "ventilation $it" },
            state.temperature?.let(CanAir::spoken),
        )
        return parts.joinToString(" · ").replaceFirstChar(Char::uppercase).ifEmpty { "État pas encore reçu" }
    }

    private fun outlets(state: AirState): String? = when {
        state.frontDefrost == true -> "Pare-brise"
        state.outlets.isNullOrEmpty() -> null
        else -> AirOutlet.entries.filter(state.outlets::contains).joinToString(" et ") { it.label }
    }

    private fun onOff(on: Boolean) = if (on) "Oui" else "Non"

    private val AirOutlet.label: String
        get() = when (this) {
            AirOutlet.FACE -> "Visage"
            AirOutlet.FEET -> "Pieds"
            AirOutlet.WINDSHIELD -> "Pare-brise"
        }
}
