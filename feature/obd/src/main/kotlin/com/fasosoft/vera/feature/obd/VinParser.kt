package com.fasosoft.vera.feature.obd

/**
 * Réponse au mode 09 PID 02 (VIN) : 17 caractères ASCII, sur une ou plusieurs trames selon le
 * protocole. Les octets de service (49 02, numéros de trame, octets de remplissage) sont retirés.
 */
object VinParser {
    private val framePrefix = Regex("^[0-9A-F]:")
    private val lengthLine = Regex("^[0-9A-F]{3}$")
    private const val VIN_LENGTH = 17

    /** « 49 02 » suivi du numéro de ligne. */
    private const val LEGACY_HEADER = 6

    fun parse(raw: String): String? {
        if (ElmResponse.isError(raw) || ElmResponse.isNoData(raw)) return null
        val lines = ElmResponse.lines(raw).filterNot { lengthLine.matches(it) }
        val multiFrame = lines.any { framePrefix.containsMatchIn(it) }
        val hex = if (multiFrame) {
            lines.joinToString("") { it.replace(framePrefix, "") }.substringAfter("4902")
        } else {
            // Anciens protocoles : « 49 02 01 xx xx xx xx » par ligne, le 3e octet est le numéro de ligne
            lines.filter { it.startsWith("4902") }.joinToString("") { it.drop(LEGACY_HEADER) }
        }
        val text = ElmResponse.bytes(hex.take(hex.length / 2 * 2)).orEmpty()
            .filter { it in ASCII_DIGIT..ASCII_Z }
            .joinToString("") { it.toChar().toString() }
        return text.takeLast(VIN_LENGTH).takeIf(VinDecoder::isValid)
    }

    private const val ASCII_DIGIT = '0'.code
    private const val ASCII_Z = 'Z'.code
}

/**
 * Surveillance de la batterie (F24) : alerte sous [LOW_OFF_V] moteur arrêté ou sous [LOW_RUNNING_V]
 * moteur tournant (alternateur qui charge mal), au plus une fois toutes les [REMINDER_MS].
 */
class BatteryMonitor {
    private var lastAlertAt: Long? = null

    /** Tension anormale à signaler, ou `null`. Temps en millisecondes d'une horloge monotone. */
    fun onReading(volts: Double?, rpm: Int?, nowMillis: Long): Double? {
        val running = (rpm ?: 0) > 0
        val low = volts != null && volts < (if (running) LOW_RUNNING_V else LOW_OFF_V)
        val last = lastAlertAt
        val due = low && (last == null || nowMillis - last >= REMINDER_MS)
        if (due) lastAlertAt = nowMillis
        return volts.takeIf { due }
    }

    companion object {
        const val LOW_OFF_V = 12.0
        const val LOW_RUNNING_V = 13.2
        const val REMINDER_MS = 30 * 60_000L
    }
}
