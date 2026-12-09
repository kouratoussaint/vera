package com.fasosoft.vera.feature.obd

/**
 * Lecture des réponses texte d'un boîtier ELM327.
 *
 * Le boîtier répond par des lignes de chiffres hexadécimaux, termine par l'invite `>`, et peut
 * glisser des messages d'état (« SEARCHING... ») ou d'erreur (« NO DATA », « UNABLE TO CONNECT »).
 */
object ElmResponse {
    private val statusLines = setOf("SEARCHING...", "BUSINIT:...", "BUSINIT...", "OK")
    private val errors = listOf("UNABLETOCONNECT", "CANERROR", "BUSERROR", "BUSINIT:...ERROR", "ERROR", "STOPPED", "?")

    /** Lignes utiles, en majuscules et sans espaces ; vide si le boîtier n'a rien renvoyé d'exploitable. */
    fun lines(raw: String): List<String> = raw.replace(">", "")
        .split('\r', '\n')
        .map { it.replace(" ", "").trim().uppercase() }
        .filter { it.isNotEmpty() && it !in statusLines }

    /** Vrai si le boîtier signale une erreur de communication avec la voiture. */
    fun isError(raw: String): Boolean = lines(raw).any { line -> errors.any { line.startsWith(it) } }

    /** Vrai si la voiture a répondu « rien à signaler » (fréquent pour le mode 03 sans code). */
    fun isNoData(raw: String): Boolean = lines(raw).any { it == "NODATA" }

    /**
     * Octets de la première réponse qui commence par [header] (ex. `4105` pour la température),
     * sans l'en-tête. `null` si la voiture n'a pas répondu à cette demande.
     */
    fun payload(raw: String, header: String): List<Int>? = lines(raw)
        .firstOrNull { it.startsWith(header) && it.length >= header.length + 2 }
        ?.substring(header.length)
        ?.let(::bytes)

    /** Tension lue par la commande `ATRV`, par exemple « 12.6V ». */
    fun voltage(raw: String): Double? = lines(raw).firstNotNullOfOrNull { it.removeSuffix("V").toDoubleOrNull() }

    internal fun bytes(hex: String): List<Int>? = hex.takeIf { it.length % 2 == 0 && it.all(::isHex) }
        ?.chunked(2)
        ?.map { it.toInt(HEX) }

    internal fun isHex(c: Char) = c in '0'..'9' || c in 'A'..'F'

    private const val HEX = 16
}
