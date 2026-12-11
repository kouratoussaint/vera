package com.fasosoft.vera.core.support

import java.util.Locale

/** Température de consigne lue sur le boîtier CAN. */
sealed interface AirTemp {
    data class Degrees(val celsius: Double) : AirTemp
    data object Low : AirTemp
    data object High : AirTemp
}

/** Sortie d'air choisie à la molette de répartition (v0.52), dans l'ordre où Vera les dit. */
enum class AirOutlet(val spoken: String) { FACE("le visage"), FEET("les pieds"), WINDSHIELD("le pare-brise") }

/** État de la clim tel que le boîtier CAN l'envoie à l'autoradio ; `null` = pas envoyé. */
data class AirState(
    val on: Boolean? = null,
    val ac: Boolean? = null,
    val recycle: Boolean? = null,
    val auto: Boolean? = null,
    val fan: Int? = null,
    val temperature: AirTemp? = null,
    val frontDefrost: Boolean? = null,
    val rearDefrost: Boolean? = null,
    /** v0.52 : sorties d'air ouvertes ; vide pendant le désembuage du pare-brise. */
    val outlets: Set<AirOutlet>? = null,
)

/**
 * Clim lue sur le boîtier CAN (v0.48), **en lecture seule** : la Corolla LE 2014 du porteur se règle
 * aux molettes, Vera ne peut que dire l'état. Codes génériques du module CAN (7) des autoradios FYT
 * (`FinalCanbus`). v0.52 : relevé du porteur du 11 déc. 2026 (boîtier de type 2490480) — marche 10,
 * AC 11, dégivrage arrière 16, ventilation 21 (0 à 4), désembuage avant 65 et sorties d'air 18
 * (pare-brise), 19 (visage), 20 (pieds) confirmés ; la consigne (27) de la molette de température
 * vaut 760 à 780 sur cette voiture, une échelle pas encore connue : Vera ne la dit pas.
 */
object CanAir {
    const val CANBUS_ID = 1000
    const val POWER = 10
    const val AC = 11
    const val RECYCLE = 12
    const val AUTO = 13
    const val MAX_FRONT = 15
    const val REAR_DEFROST = 16
    const val WINDSHIELD = 18
    const val FACE = 19
    const val FEET = 20
    const val FAN = 21
    const val TEMP_LEFT = 27
    const val FRONT_DEFROST = 65

    /** Codes que Vera suit sur le module CAN : portes et clim (0 à 199), et le type de boîtier. */
    const val WATCHED_CODES = 200

    private const val LOW = -2
    private const val HIGH = -3
    private const val HALF_MIN = 20
    private const val HALF_MAX = 70
    private const val TENTH_MIN = 150
    private const val TENTH_MAX = 350
    private val HALF_DEGREES = HALF_MIN..HALF_MAX
    private val TENTH_DEGREES = TENTH_MIN..TENTH_MAX
    private const val HALF = 2.0
    private const val TENTH = 10.0
    private const val FAN_MAX = 10

    /** État lu dans les dernières valeurs ; `null` si le boîtier n'envoie aucun code de clim connu. */
    fun read(values: Map<Int, Int>): AirState? {
        val known = listOf(POWER, AC, RECYCLE, AUTO, FAN, TEMP_LEFT, FRONT_DEFROST, REAR_DEFROST, MAX_FRONT, FACE)
        if (known.none(values::containsKey)) return null
        fun flag(code: Int) = values[code]?.let { it != 0 }
        return AirState(
            on = flag(POWER),
            ac = flag(AC),
            recycle = flag(RECYCLE),
            auto = flag(AUTO),
            fan = values[FAN]?.takeIf { it in 0..FAN_MAX },
            temperature = values[TEMP_LEFT]?.let(::temperature),
            frontDefrost = flag(FRONT_DEFROST) ?: flag(MAX_FRONT),
            rearDefrost = flag(REAR_DEFROST),
            outlets = outlets(values),
        )
    }

    /** v0.52 : sorties d'air ouvertes, si le boîtier les envoie. */
    fun outlets(values: Map<Int, Int>): Set<AirOutlet>? {
        val codes = mapOf(AirOutlet.FACE to FACE, AirOutlet.FEET to FEET, AirOutlet.WINDSHIELD to WINDSHIELD)
        if (codes.values.none(values::containsKey)) return null
        return codes.filterValues { (values[it] ?: 0) != 0 }.keys
    }

    /** Consigne : en demi-degrés (Toyota et la plupart), ou en dixièmes ; LO et HI à part. */
    fun temperature(raw: Int): AirTemp? = when (raw) {
        LOW -> AirTemp.Low
        HIGH -> AirTemp.High
        in HALF_DEGREES -> AirTemp.Degrees(raw / HALF)
        in TENTH_DEGREES -> AirTemp.Degrees(raw / TENTH)
        else -> null
    }

    /** Phrase dite par Vera : « Clim allumée, ventilation 2, air vers le visage et les pieds. » */
    fun sentence(state: AirState): String {
        if (state.on == false) return "La clim est éteinte."
        val parts = listOfNotNull(
            when (state.ac) {
                true -> "clim allumée"
                false -> "clim coupée"
                null -> null
            },
            state.fan?.let { if (it == 0) "ventilation arrêtée" else "ventilation $it" },
            state.temperature?.let(::spoken),
            "réglage automatique".takeIf { state.auto == true },
            outletWords(state),
            "air recyclé".takeIf { state.recycle == true },
            "désembuage du pare-brise".takeIf { state.frontDefrost == true },
            "dégivrage de la lunette arrière".takeIf { state.rearDefrost == true },
        )
        return if (parts.isEmpty()) {
            "La clim ne donne pas encore son état."
        } else {
            parts.joinToString(", ").replaceFirstChar { it.uppercase() } + "."
        }
    }

    /** « air vers le visage et les pieds » ; rien pendant le désembuage, qui se dit à part. */
    private fun outletWords(state: AirState): String? {
        val outlets = state.outlets?.takeIf { it.isNotEmpty() && state.frontDefrost != true } ?: return null
        return "air vers " + AirOutlet.entries.filter(outlets::contains).joinToString(" et ") { it.spoken }
    }

    private fun spoken(temp: AirTemp): String = when (temp) {
        AirTemp.Low -> "froid au maximum"
        AirTemp.High -> "chaud au maximum"
        is AirTemp.Degrees -> if (temp.celsius % 1.0 == 0.0) {
            "${temp.celsius.toInt()} degrés"
        } else {
            "${String.format(Locale.FRENCH, "%.1f", temp.celsius)} degrés"
        }
    }
}

/** Un changement reçu du boîtier CAN. */
data class CanChange(val atMillis: Long, val code: Int, val before: Int?, val after: Int?)

/**
 * Relevé du boîtier CAN (v0.48) : ce qui change quand on tourne une molette. Texte pour l'écran,
 * le rapport (PDF ou texte) et le journal ; des nombres seulement, rien de personnel.
 */
object CanLog {
    const val KEPT = 300

    /** Ajoute un changement en gardant les [KEPT] derniers. */
    fun add(changes: List<CanChange>, change: CanChange): List<CanChange> = (changes + change).takeLast(KEPT)

    fun line(change: CanChange, time: String): String =
        "$time  code ${change.code} : ${change.before ?: "—"} → ${change.after ?: "—"}"

    fun markdown(
        canbusId: Int?,
        values: Map<Int, Int>,
        changes: List<String>,
        header: String,
        counters: Set<Int> = emptySet(),
    ): String = buildString {
        appendLine("# Relevé du boîtier CAN")
        appendLine(header)
        appendLine("Type de boîtier (code ${CanAir.CANBUS_ID}) : ${canbusId ?: "inconnu"}")
        appendLine("## Clim lue")
        appendLine(CanAir.read(values)?.let(CanAir::sentence) ?: "Aucun code de clim connu reçu.")
        appendLine("## Dernières valeurs")
        if (values.isEmpty()) appendLine("Rien reçu du module CAN.")
        values.toSortedMap().forEach { (code, value) ->
            appendLine("code $code = $value" + if (code in counters) " (compteur, ignoré)" else "")
        }
        appendLine("## Changements, du plus récent au plus ancien")
        if (changes.isEmpty()) appendLine("Aucun changement noté : tourne une molette, l'écran Boîtier CAN ouvert.")
        changes.forEach(::appendLine)
    }
}
