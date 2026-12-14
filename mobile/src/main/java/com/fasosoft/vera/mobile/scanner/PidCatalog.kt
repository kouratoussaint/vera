package com.fasosoft.vera.mobile.scanner

import java.util.Locale

/** Familles de valeurs, dans l'ordre de l'écran. */
internal enum class PidGroup(val title: String) {
    MOTEUR("Moteur"),
    AIR("Air"),
    CARBURANT("Carburant"),
    DEPOLLUTION("Dépollution"),
    COMPTEURS("Compteurs"),
}

/**
 * Une valeur OBD-II normalisée (mode 01) : [code] du PID, [key] pour la colonne du CSV, nom et
 * unité en français. Valeur = brut × [scale] + [offset], brut = les [size] premiers octets.
 */
internal data class Pid(
    val code: Int,
    val key: String,
    val name: String,
    val unit: String,
    val size: Int,
    val scale: Double,
    val offset: Double,
    val digits: Int,
    val group: PidGroup,
    /** Plage de la jauge d'une tuile (0.11), si la valeur peut en remplacer une. */
    val gauge: ClosedFloatingPointRange<Double>? = null,
    /** Nom court pour une tuile (0.11) ; vide si la valeur ne sert pas de tuile. */
    val tile: String = "",
    /** Sous-titre de la tuile, « correction longue » pour « Injection ». */
    val tileNote: String = "",
) {
    /** La valeur, ou null si la réponse est trop courte. */
    fun decode(bytes: List<Int>): Double? = bytes.takeIf { it.size >= size }
        ?.take(size)
        ?.fold(0L) { acc, byte -> acc * BYTE + byte }
        ?.let { it * scale + offset }

    /** Pour l'écran : « 1 234 », « 12,5 », avec les décimales prévues. */
    fun format(value: Double): String = String.format(Locale.FRANCE, "%,.${digits}f", value)

    /** Position dans la jauge de la tuile, de 0 à 1. */
    fun fraction(value: Double): Double =
        gauge?.let { ((value - it.start) / (it.endInclusive - it.start)).coerceIn(0.0, 1.0) } ?: 0.0

    /** Compteur plein (255, 65 535…) : la vraie valeur peut être plus grande (« 255 ou plus », 0.11). */
    fun saturated(value: Double): Boolean {
        val top = (1L shl (BITS * size)) - 1
        return group == PidGroup.COMPTEURS && value >= top * scale + offset - scale / 2
    }

    /** Pour le CSV : « 1234 », « 12,5 », sans séparateur de milliers. */
    fun plain(value: Double): String = String.format(Locale.FRANCE, "%.${digits}f", value)

    private companion object {
        const val BYTE = 256L
        const val BITS = 8
    }
}

/**
 * Toutes les valeurs que Vera Mobile sait décoder (Vera Mobile 0.10), lues depuis la table
 * `obd/pids_fr.csv` (plage de jauge et nom de tuile en plus depuis 0.11) ; la voiture dit
 * lesquelles elle fournit (masques 0100, 0120…). Pur.
 */
internal object PidCatalog {
    val all: List<Pid> by lazy { parse(resource()) }
    private val byCode by lazy { all.associateBy { it.code } }

    fun of(code: Int): Pid? = byCode[code]

    /** Les valeurs décodables parmi celles que la voiture fournit, dans l'ordre de la table. */
    fun readable(supported: Set<Int>): List<Pid> = all.filter { it.code in supported }

    fun parse(text: String): List<Pid> = text.lineSequence()
        .map { it.trim() }
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .mapNotNull(::row)
        .toList()

    private fun row(line: String): Pid? {
        val c = line.split(';').takeIf { it.size in MIN_COLUMNS..COLUMNS }.orEmpty()
        val code = c.getOrNull(0)?.toIntOrNull(HEX)
        val size = c.getOrNull(SIZE)?.toIntOrNull()
        val scale = c.getOrNull(SCALE)?.let(::fraction)
        val offset = c.getOrNull(OFFSET)?.toDoubleOrNull()
        val group = c.getOrNull(GROUP)?.let { g ->
            PidGroup.entries.firstOrNull { it.name.equals(g, ignoreCase = true) }
        }
        val numbers = listOf(code, size, scale, offset)
        return if (group == null || numbers.any { it == null }) {
            null
        } else {
            Pid(
                code!!, c[1], c[2], c[UNIT], size!!, scale!!, offset!!, c[DIGITS].toIntOrNull() ?: 0, group,
                gauge = c.getOrNull(GAUGE)?.let(::range),
                tile = c.getOrNull(TILE).orEmpty().substringBefore('|'),
                tileNote = c.getOrNull(TILE).orEmpty().substringAfter('|', ""),
            )
        }
    }

    /** « 100/255 », « 0.079 », « 3 ». */
    private fun fraction(text: String): Double? {
        val parts = text.split('/').map { it.trim().toDoubleOrNull() }
        return when {
            parts.size == 1 -> parts[0]
            parts.size == 2 && parts.none { it == null } && parts[1] != 0.0 -> parts[0]!! / parts[1]!!
            else -> null
        }
    }

    /** « -25..25 » → plage ; vide ou illisible → null. */
    private fun range(text: String): ClosedFloatingPointRange<Double>? {
        val ends = text.split("..").mapNotNull { it.trim().toDoubleOrNull() }
        return ends.takeIf { it.size == 2 && it[0] < it[1] }?.let { it[0]..it[1] }
    }

    private fun resource(): String = checkNotNull(PidCatalog::class.java.getResourceAsStream("/obd/pids_fr.csv"))
        .bufferedReader(Charsets.UTF_8)
        .use { it.readText() }

    private const val MIN_COLUMNS = 9
    private const val COLUMNS = 11
    private const val GAUGE = 9
    private const val TILE = 10
    private const val HEX = 16
    private const val UNIT = 3
    private const val SIZE = 4
    private const val SCALE = 5
    private const val OFFSET = 6
    private const val DIGITS = 7
    private const val GROUP = 8
}
