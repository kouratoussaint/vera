package com.fasosoft.vera.feature.obd

/** État du voyant moteur et nombre de codes enregistrés (PID 01 01). */
data class MonitorStatus(val milOn: Boolean, val codeCount: Int)

/** Mesures du moteur lues à un instant ; `null` quand la voiture ne fournit pas la valeur. */
data class EngineReadings(val coolantC: Int?, val rpm: Int?, val speedKmh: Int?, val voltage: Double?)

/**
 * Dialogue avec un boîtier ELM327 (F11). [elm] envoie une commande et renvoie la réponse brute
 * jusqu'à l'invite `>` ; l'appli le branche sur la liaison Bluetooth, les tests sur un faux boîtier.
 */
class ObdClient(private val elm: (String) -> String) {
    /**
     * Prépare le boîtier : remise à zéro, sans écho ni espaces ni en-têtes, protocole automatique.
     * Renvoie `true` si la voiture répond (moteur ou contact mis).
     */
    fun initialize(): Boolean {
        // Les réponses aux réglages ne servent pas : seule compte celle de 0100
        setup.forEach { command -> elm(command).let { } }
        return ElmResponse.payload(elm("0100"), "4100") != null
    }

    fun readings(): EngineReadings = EngineReadings(
        coolantC = pid("0105", "4105")?.let { it[0] - COOLANT_OFFSET },
        rpm = pid("010C", "410C")?.takeIf { it.size >= 2 }?.let { (it[0] * BYTE + it[1]) / RPM_DIVIDER },
        speedKmh = pid("010D", "410D")?.get(0),
        voltage = ElmResponse.voltage(elm("ATRV")),
    )

    fun status(): MonitorStatus? = pid("0101", "4101")?.let {
        MonitorStatus(milOn = it[0] and MIL_BIT != 0, codeCount = it[0] and COUNT_MASK)
    }

    /** Codes enregistrés (mode 03), ou `null` en cas d'erreur de communication. */
    fun storedCodes(): List<String>? = DtcParser.parse(elm("03"), "43")

    /** Codes en attente de confirmation (mode 07). */
    fun pendingCodes(): List<String>? = DtcParser.parse(elm("07"), "47")

    /** Efface les codes et éteint le voyant (mode 04). La panne, elle, reste à réparer. */
    fun clearCodes(): Boolean = ElmResponse.lines(elm("04")).any { it.startsWith("44") }

    private fun pid(command: String, header: String): List<Int>? =
        ElmResponse.payload(elm(command), header)?.takeIf { it.isNotEmpty() }

    private companion object {
        val setup = listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")
        const val COOLANT_OFFSET = 40
        const val BYTE = 256
        const val RPM_DIVIDER = 4
        const val MIL_BIT = 0x80
        const val COUNT_MASK = 0x7F
    }
}

/** Ce que Vera sait du moteur à un instant : connexion, mesures, codes enregistrés. */
data class ObdSnapshot(
    val connected: Boolean = false,
    val readings: EngineReadings? = null,
    val codes: List<String>? = null,
    val milOn: Boolean = false,
)
