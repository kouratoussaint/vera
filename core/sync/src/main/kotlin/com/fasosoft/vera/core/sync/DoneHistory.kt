package com.fasosoft.vera.core.sync

/**
 * Vera 0.82 (demande 4 de « Dev Vera Mobile ») : historique des entretiens faits, tiré du carnet
 * d'entretien de Vera (ce qui a été dit, saisi sur l'autoradio ou reçu du téléphone).
 */
object DoneHistory {
    /** Lignes gardées par entretien. */
    const val MAX = 20

    /**
     * Regroupe les lignes du carnet par entretien. [rows] : (identifiant de l'entretien, fois faite),
     * de la plus récente à la plus ancienne ; l'ordre est gardé, [MAX] lignes au plus par entretien.
     */
    fun byTask(rows: List<Pair<String, DoneData>>): Map<String, List<DoneData>> =
        rows.groupBy({ it.first }, { it.second }).mapValues { it.value.take(MAX) }
}
