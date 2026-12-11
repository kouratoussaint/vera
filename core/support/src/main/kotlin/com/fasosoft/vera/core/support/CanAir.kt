package com.fasosoft.vera.core.support

import java.util.Locale
import kotlin.math.roundToInt

/** Température de consigne lue sur le boîtier CAN. */
sealed interface AirTemp {
    data class Degrees(val celsius: Double) : AirTemp

    /** v0.53 : consigne en degrés Fahrenheit (boîtier de la Corolla du porteur, en dixièmes). */
    data class Fahrenheit(val fahrenheit: Double) : AirTemp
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
 * (pare-brise), 19 (visage), 20 (pieds) confirmés. v0.53 : la consigne (27) est en dixièmes de
 * degré Fahrenheit sur cette voiture (760 = 76 °F, d'après le porteur) ; v0.54 : Vera la dit en
 * degrés Celsius seulement (« 24 degrés »).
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
    private const val F_TENTH_MIN = 600
    private const val F_TENTH_MAX = 900
    private val F_TENTH_DEGREES = F_TENTH_MIN..F_TENTH_MAX
    private const val F_ZERO = 32.0
    private const val F_PER_C = 1.8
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

    /** v0.54 : codes qui changent quand on touche la clim (pour attendre qu'ils se posent). */
    val AIR_CODES: Set<Int> =
        setOf(POWER, AC, RECYCLE, AUTO, MAX_FRONT, REAR_DEFROST, WINDSHIELD, FACE, FEET, FAN, TEMP_LEFT, FRONT_DEFROST)

    /** v0.52 : sorties d'air ouvertes, si le boîtier les envoie. */
    fun outlets(values: Map<Int, Int>): Set<AirOutlet>? {
        val codes = mapOf(AirOutlet.FACE to FACE, AirOutlet.FEET to FEET, AirOutlet.WINDSHIELD to WINDSHIELD)
        if (codes.values.none(values::containsKey)) return null
        return codes.filterValues { (values[it] ?: 0) != 0 }.keys
    }

    /**
     * Consigne : en demi-degrés (Toyota et la plupart), en dixièmes, ou en dixièmes de degré
     * Fahrenheit (600 à 900, v0.53) ; LO et HI à part.
     */
    fun temperature(raw: Int): AirTemp? = when (raw) {
        LOW -> AirTemp.Low
        HIGH -> AirTemp.High
        in HALF_DEGREES -> AirTemp.Degrees(raw / HALF)
        in TENTH_DEGREES -> AirTemp.Degrees(raw / TENTH)
        in F_TENTH_DEGREES -> AirTemp.Fahrenheit(raw / TENTH)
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
    internal fun outletWords(state: AirState): String? {
        val outlets = state.outlets?.takeIf { it.isNotEmpty() && state.frontDefrost != true } ?: return null
        return "air vers " + AirOutlet.entries.filter(outlets::contains).joinToString(" et ") { it.spoken }
    }

    internal fun spoken(temp: AirTemp): String = when (temp) {
        AirTemp.Low -> "froid au maximum"
        AirTemp.High -> "chaud au maximum"
        is AirTemp.Degrees -> "${number(temp.celsius)} degrés"
        // v0.54 : le porteur veut les degrés Celsius seulement, même si sa voiture règle en Fahrenheit
        is AirTemp.Fahrenheit -> "${((temp.fahrenheit - F_ZERO) / F_PER_C).roundToInt()} degrés"
    }

    private fun number(value: Double): String = if (value % 1.0 == 0.0) {
        value.toInt().toString()
    } else {
        String.format(Locale.FRENCH, "%.1f", value)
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
