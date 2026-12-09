package com.fasosoft.vera.feature.obd

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Fiche du véhicule (F15, F16) : ce que l'OBD a lu et ce que le VIN apprend, sans rien de
 * personnel. Sérialisée pour l'export par fichier ou QR code (F20).
 */
@Serializable
data class VehicleSheet(
    val vin: String? = null,
    val make: String? = null,
    val country: String? = null,
    val modelYear: Int? = null,
    val fuel: String? = null,
    val protocol: String? = null,
    val supportedPids: List<Int> = emptyList(),
    val odometerFromObd: Boolean = false,
    /** Saisis par le conducteur (maquettes v0.13) : immatriculation, réservoir, cylindrée, huile, pneus. */
    val plate: String? = null,
    val tankLiters: Int? = null,
    val displacement: String? = null,
    val oil: String? = null,
    val tires: String? = null,
) {
    fun toJson(): String = json.encodeToString(serializer(), this)

    companion object {
        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

        fun fromJson(text: String): VehicleSheet? = runCatching {
            json.decodeFromString(serializer(), text)
        }.getOrNull()
    }
}

/** Lecture brute du véhicule par l'OBD, avant décodage. */
data class VehicleReading(
    val vin: String?,
    val protocolCode: String?,
    val fuelTypeCode: Int?,
    val supportedPids: Set<Int>,
    val odometerKm: Int?,
)

/** Décodage des valeurs normalisées SAE J1979 : protocole (ATDPN) et carburant (PID 01 51). */
object ObdTables {
    private val protocols = mapOf(
        "1" to "SAE J1850 PWM",
        "2" to "SAE J1850 VPW",
        "3" to "ISO 9141-2",
        "4" to "ISO 14230-4 KWP (init 5 bauds)",
        "5" to "ISO 14230-4 KWP (init rapide)",
        "6" to "ISO 15765-4 CAN (11 bits, 500 kbit/s)",
        "7" to "ISO 15765-4 CAN (29 bits, 500 kbit/s)",
        "8" to "ISO 15765-4 CAN (11 bits, 250 kbit/s)",
        "9" to "ISO 15765-4 CAN (29 bits, 250 kbit/s)",
        "A" to "SAE J1939 CAN",
    )

    // Codes normalisés SAE J1979, table 01 51
    @Suppress("MagicNumber")
    private val fuels = mapOf(
        1 to "Essence",
        2 to "Méthanol",
        3 to "Éthanol",
        4 to "Diesel",
        5 to "GPL",
        6 to "GNV",
        8 to "Électrique",
        9 to "Bicarburation essence",
        12 to "Bicarburation essence et GPL",
        17 to "Hybride essence",
        19 to "Hybride diesel",
        20 to "Hybride électrique",
    )

    /** `ATDPN` répond par exemple « A6 » (A = choisi automatiquement). */
    fun protocol(code: String?): String? = code?.trim()?.uppercase()?.removePrefix("A")?.let(protocols::get)

    fun fuel(code: Int?): String? = code?.let(fuels::get)
}
