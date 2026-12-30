package com.fasosoft.vera.feature.obd

/** Un test antipollution (moniteur de préparation) : [complete] faux tant qu'il n'a pas fini. */
data class Readiness(val monitor: Monitor, val complete: Boolean) {
    enum class Monitor { CATALYST, OXYGEN_SENSOR, MISFIRE, EVAP }
}

/**
 * État du voyant moteur, nombre de codes enregistrés et tests antipollution (PID 01 01). Les
 * tests ne sont donnés que pour les moteurs à essence, ceux que la voiture déclare.
 */
data class MonitorStatus(val milOn: Boolean, val codeCount: Int, val readiness: List<Readiness> = emptyList())

/**
 * Mesures du moteur lues à un instant ; `null` quand la voiture ne fournit pas la valeur.
 * [loadPercent] : charge du moteur ; [fuelRateLh] : consommation instantanée en litres par heure,
 * lue directement ou estimée par le débit d'air (F21).
 */
data class EngineReadings(
    val coolantC: Int?,
    val rpm: Int?,
    val speedKmh: Int?,
    val voltage: Double?,
    val loadPercent: Int? = null,
    val fuelRateLh: Double? = null,
    /** Niveau du réservoir en % (PID 01 2F), quand la voiture le fournit. */
    val fuelLevelPercent: Int? = null,
    /** Température extérieure (PID 01 46). */
    val ambientC: Int? = null,
    /** Température de l'air d'admission (PID 01 0F). */
    val intakeC: Int? = null,
    /** v1.1.0 : consommation des dernières secondes ([ConsumptionWindow]), quand [windowed]. */
    val windowL100: Double? = null,
    val windowed: Boolean = false,
) {
    /**
     * Litres aux 100 km en roulant : ceux des dernières secondes une fois lissés ([windowed]) ;
     * sinon le relevé seul, à partir de [ConsumptionWindow.MIN_KMH] seulement (v1.1.0).
     */
    val instantL100: Double?
        get() = if (windowed) windowL100 else rawL100?.takeIf { (speedKmh ?: 0) >= ConsumptionWindow.MIN_KMH }

    /** Débit du moment divisé par la vitesse du moment, dès 5 km/h : très haut en démarrant. */
    val rawL100: Double?
        get() = fuelRateLh?.let { rate -> speedKmh?.takeIf { it >= MIN_MOVING_KMH }?.let { rate / it * HUNDRED } }

    private companion object {
        const val MIN_MOVING_KMH = 5
        const val HUNDRED = 100.0
    }
}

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

    /**
     * Mesures du moteur ; avec la liste des PID pris en charge ([supported]), seuls ceux que la
     * voiture fournit sont demandés, ce qui raccourcit chaque relevé.
     */
    fun readings(supported: Set<Int> = emptySet()): EngineReadings {
        fun has(pid: Int) = supported.isEmpty() || pid in supported
        val fuelRate = if (has(PID_FUEL_RATE)) elm.word("015E", "415E")?.let { it / FUEL_RATE_DIVIDER } else null
        val maf = if (fuelRate == null && has(PID_MAF)) elm.word("0110", "4110")?.let { it / MAF_DIVIDER } else null
        return EngineReadings(
            coolantC = elm.pid("0105", "4105")?.let { it[0] - COOLANT_OFFSET },
            rpm = elm.word("010C", "410C")?.let { (it / RPM_DIVIDER).toInt() },
            speedKmh = elm.pid("010D", "410D")?.get(0),
            voltage = ElmResponse.voltage(elm("ATRV")),
            loadPercent = if (has(PID_LOAD)) elm.pid("0104", "4104")?.let { it[0] * PERCENT / BYTE_MAX } else null,
            fuelRateLh = fuelRate ?: maf?.let(::litersPerHourFromMaf),
        ).withExtras(elm, supported)
    }

    /** Lecture de la fiche du véhicule (F15) : VIN, protocole, carburant, PID pris en charge. */
    fun vehicle(): VehicleReading {
        val supported = supportedPids()
        return VehicleReading(
            vin = vin(),
            protocolCode = ElmResponse.lines(elm("ATDPN")).firstOrNull(),
            fuelTypeCode = if (PID_FUEL_TYPE in supported) elm.pid("0151", "4151")?.get(0) else null,
            supportedPids = supported,
            odometerKm = if (PID_ODOMETER in supported) odometerKm() else null,
        )
    }

    /** VIN seul (mode 09 02) : reconnaît la voiture branchée parmi celles du garage (F19). */
    fun vin(): String? = VinParser.parse(elm("0902"))

    /** Compteur kilométrique de la voiture (PID 01 A6), sur les modèles récents qui le fournissent (F18). */
    fun odometerKm(): Int? = elm.pid("01A6", "41A6")?.takeIf { it.size >= ODOMETER_BYTES }
        ?.fold(0L) { acc, byte -> acc * BYTE + byte }
        ?.let { (it / ODOMETER_DIVIDER).toInt() }

    /** PID du mode 01 que la voiture fournit, d'après les masques 0100, 0120, 0140… */
    fun supportedPids(): Set<Int> {
        val supported = mutableSetOf<Int>()
        var base: Int? = 0
        while (base != null && base in SUPPORT_BASES) {
            val mask = elm.pid("01%02X".format(base), "41%02X".format(base))?.takeIf { it.size >= MASK_BYTES }
            mask?.take(MASK_BYTES)?.forEachIndexed { byteIndex, byte ->
                for (bit in 0 until BYTE_BITS) {
                    if (byte and (HIGH_BIT shr bit) != 0) supported.add(base + byteIndex * BYTE_BITS + bit + 1)
                }
            }
            // Le dernier bit de chaque masque annonce le masque suivant
            base = (base + MASK_SPAN).takeIf { mask != null && it in supported }
        }
        return supported
    }

    fun status(): MonitorStatus? = elm.pid("0101", "4101")?.let {
        MonitorStatus(milOn = it[0] and MIL_BIT != 0, codeCount = it[0] and COUNT_MASK, readiness = readiness(it))
    }

    /** Codes enregistrés (mode 03), ou `null` en cas d'erreur de communication. */
    fun storedCodes(): List<String>? = DtcParser.parse(elm("03"), "43")

    /** Codes en attente de confirmation (mode 07). */
    fun pendingCodes(): List<String>? = DtcParser.parse(elm("07"), "47")

    /** Efface les codes et éteint le voyant (mode 04). La panne, elle, reste à réparer. */
    fun clearCodes(): Boolean = ElmResponse.lines(elm("04")).any { it.startsWith("44") }

    private companion object {
        val setup = listOf("ATZ", "ATE0", "ATL0", "ATS0", "ATH0", "ATSP0")
        const val COOLANT_OFFSET = 40
        const val BYTE = 256
        const val BYTE_MAX = 255
        const val PERCENT = 100
        const val RPM_DIVIDER = 4.0
        const val FUEL_RATE_DIVIDER = 20.0
        const val MAF_DIVIDER = 100.0
        const val ODOMETER_DIVIDER = 10
        const val ODOMETER_BYTES = 4
        const val MASK_BYTES = 4
        const val MASK_SPAN = 0x20
        const val BYTE_BITS = 8
        const val HIGH_BIT = 0x80
        const val PID_LOAD = 0x04
        const val PID_MAF = 0x10
        const val PID_FUEL_TYPE = 0x51
        const val PID_FUEL_RATE = 0x5E
        const val PID_ODOMETER = 0xA6
        val SUPPORT_BASES = listOf(0x00, 0x20, 0x40, 0x60, 0x80, 0xA0)
        const val MIL_BIT = 0x80
        const val COUNT_MASK = 0x7F
    }
}

/**
 * Débit d'air (g/s) → litres d'essence par heure : mélange stœchiométrique 14,7 et masse
 * volumique 740 g/L. Estimation pour les voitures sans PID de consommation.
 */
fun litersPerHourFromMaf(gramsPerSecond: Double): Double =
    gramsPerSecond * SECONDS_PER_HOUR / (AIR_FUEL_RATIO * GRAMS_PER_LITER)

private const val SECONDS_PER_HOUR = 3_600.0
private const val AIR_FUEL_RATIO = 14.7
private const val GRAMS_PER_LITER = 740.0

/** Octets d'une réponse à une demande de PID, sans son en-tête. */
private fun ((String) -> String).pid(command: String, header: String): List<Int>? =
    ElmResponse.payload(this(command), header)?.takeIf { it.isNotEmpty() }

/** PID récents (réservoir, air extérieur, admission) : demandés seulement si la voiture les annonce. */
private fun EngineReadings.withExtras(elm: (String) -> String, supported: Set<Int>): EngineReadings {
    fun temperature(pid: Int, command: String) =
        if (pid in supported) elm.pid(command, "41" + command.drop(2))?.let { it[0] - TEMPERATURE_OFFSET } else null
    return copy(
        fuelLevelPercent = if (EXTRA_FUEL_LEVEL in supported) elm.percent("012F", "412F") else null,
        ambientC = temperature(EXTRA_AMBIENT, "0146"),
        intakeC = temperature(EXTRA_INTAKE, "010F"),
    )
}

private const val TEMPERATURE_OFFSET = 40
private const val EXTRA_FUEL_LEVEL = 0x2F
private const val EXTRA_AMBIENT = 0x46
private const val EXTRA_INTAKE = 0x0F

/** Pourcentage sur un octet (A × 100 / 255). */
private fun ((String) -> String).percent(command: String, header: String): Int? =
    pid(command, header)?.let { it[0] * PERCENT_FULL / BYTE_FULL }

/**
 * Tests antipollution d'un moteur à essence, d'après les octets B, C et D du PID 01 01 : un bit
 * « disponible » et un bit « pas terminé » par test.
 */
internal fun readiness(bytes: List<Int>): List<Readiness> {
    if (bytes.size < STATUS_BYTES || bytes[BYTE_B] and DIESEL_BIT != 0) return emptyList()
    val (b, c, d) = Triple(bytes[BYTE_B], bytes[BYTE_C], bytes[BYTE_D])
    return listOfNotNull(
        Readiness(Readiness.Monitor.CATALYST, d and CATALYST_BIT == 0).takeIf { c and CATALYST_BIT != 0 },
        Readiness(Readiness.Monitor.OXYGEN_SENSOR, d and OXYGEN_BIT == 0).takeIf { c and OXYGEN_BIT != 0 },
        Readiness(Readiness.Monitor.MISFIRE, b and MISFIRE_INCOMPLETE == 0).takeIf { b and MISFIRE_BIT != 0 },
        Readiness(Readiness.Monitor.EVAP, d and EVAP_BIT == 0).takeIf { c and EVAP_BIT != 0 },
    )
}

private const val PERCENT_FULL = 100
private const val BYTE_FULL = 255
private const val STATUS_BYTES = 4
private const val BYTE_B = 1
private const val BYTE_C = 2
private const val BYTE_D = 3
private const val DIESEL_BIT = 0x08
private const val MISFIRE_BIT = 0x01
private const val MISFIRE_INCOMPLETE = 0x10
private const val CATALYST_BIT = 0x01
private const val EVAP_BIT = 0x04
private const val OXYGEN_BIT = 0x20

/** Valeur sur deux octets (A × 256 + B) d'une réponse à une demande de PID. */
private fun ((String) -> String).word(command: String, header: String): Double? =
    pid(command, header)?.takeIf { it.size >= 2 }?.let { (it[0] * WORD_HIGH + it[1]).toDouble() }

private const val WORD_HIGH = 256

/** Ce que Vera sait du moteur à un instant : connexion, mesures, codes enregistrés. */
data class ObdSnapshot(
    val connected: Boolean = false,
    val readings: EngineReadings? = null,
    val codes: List<String>? = null,
    val milOn: Boolean = false,
)
