package com.fasosoft.vera.core.support

/**
 * Annonce des changements de la clim (v0.54, option désactivée par défaut) : ce qui a changé
 * entre deux états lus sur le boîtier CAN, en peu de mots (« Ventilation 3. », « 22 degrés. »).
 * Rien au premier état lu : Vera ne parle que quand le conducteur touche une molette.
 */
object CanAirChanges {
    fun spoken(before: AirState?, after: AirState?): String? = when {
        before == null || after == null || before == after -> null
        before.on != after.on -> CanAir.sentence(after)
        else -> differences(before, after)
    }

    private fun differences(before: AirState, after: AirState): String? {
        val parts = listOfNotNull(
            change(before.ac, after.ac, "clim allumée", "clim coupée"),
            after.fan?.takeIf { it != before.fan }?.let { if (it == 0) "ventilation arrêtée" else "ventilation $it" },
            after.temperature?.takeIf { it != before.temperature }?.let(CanAir::spoken),
            outlets(before, after),
            change(before.frontDefrost, after.frontDefrost, "désembuage du pare-brise", "désembuage arrêté"),
            change(before.rearDefrost, after.rearDefrost, "dégivrage arrière allumé", "dégivrage arrière arrêté"),
            change(before.recycle, after.recycle, "air recyclé", "air extérieur"),
        )
        return parts.takeIf { it.isNotEmpty() }?.joinToString(", ")?.replaceFirstChar { it.uppercase() }?.plus(".")
    }

    private fun change(before: Boolean?, after: Boolean?, on: String, off: String): String? = when {
        after == null || after == before -> null
        after -> on
        else -> off
    }

    /** Sorties d'air, seulement hors désembuage (qui se dit à part). */
    private fun outlets(before: AirState, after: AirState): String? = CanAir.outletWords(after).takeIf {
        after.outlets != before.outlets && after.frontDefrost == before.frontDefrost
    }
}
