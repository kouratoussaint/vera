package com.fasosoft.vera.feature.obd

/**
 * Décode les codes défaut (DTC) des modes 03 (enregistrés) et 07 (en attente).
 *
 * Trois formes de réponse existent selon le protocole de la voiture :
 * - anciens protocoles : une ou plusieurs lignes `43` + 3 codes de 2 octets (`0000` = vide) ;
 * - CAN sur une trame : `43` + nombre de codes + les codes ;
 * - CAN sur plusieurs trames : une ligne de longueur, puis des lignes `0:`, `1:`… à recoller.
 */
object DtcParser {
    private val framePrefix = Regex("^[0-9A-F]:")
    private val lengthLine = Regex("^[0-9A-F]{3}$")

    /** Codes lus (vide si aucun), ou `null` si le boîtier a signalé une erreur. */
    fun parse(raw: String, header: String): List<String>? {
        val lines = ElmResponse.lines(raw)
        return when {
            ElmResponse.isError(raw) -> null
            ElmResponse.isNoData(raw) -> emptyList()
            lines.any { framePrefix.containsMatchIn(it) } -> multiFrame(lines, header)
            else -> singleLines(lines, header)
        }
    }

    private fun multiFrame(lines: List<String>, header: String): List<String> {
        val data = lines.filterNot { lengthLine.matches(it) }.joinToString("") { it.replace(framePrefix, "") }
        val start = data.indexOf(header)
        val bytes = if (start < 0) {
            emptyList()
        } else {
            ElmResponse.bytes(data.substring(start + header.length).let { it.take(it.length / 2 * 2) }).orEmpty()
        }
        val count = bytes.firstOrNull() ?: 0
        return codes(bytes.drop(1).take(count * 2))
    }

    private fun singleLines(lines: List<String>, header: String): List<String> = lines
        .filter { it.startsWith(header) }
        .flatMap { line ->
            val bytes = ElmResponse.bytes(line.substring(header.length)).orEmpty()
            // CAN : nombre impair d'octets (le premier est le nombre de codes)
            codes(if (bytes.size % 2 == 1) bytes.drop(1) else bytes)
        }
        .distinct()

    private fun codes(bytes: List<Int>): List<String> = bytes.chunked(2)
        .filter { it.size == 2 && (it[0] != 0 || it[1] != 0) }
        .map { (a, b) -> decode(a, b) }

    /** Deux octets → code lisible : `01 33` → `P0133`. */
    fun decode(a: Int, b: Int): String {
        val letter = "PCBU"[a shr LETTER_SHIFT]
        val first = (a shr DIGIT_SHIFT) and TWO_BITS
        val rest = ((a and NIBBLE) shl BYTE_BITS) or b
        return "$letter$first${rest.toString(HEX).uppercase().padStart(THREE_DIGITS, '0')}"
    }

    private const val LETTER_SHIFT = 6
    private const val DIGIT_SHIFT = 4
    private const val TWO_BITS = 0x3
    private const val NIBBLE = 0xF
    private const val BYTE_BITS = 8
    private const val HEX = 16
    private const val THREE_DIGITS = 3
}
