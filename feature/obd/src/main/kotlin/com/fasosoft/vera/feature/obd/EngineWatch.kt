package com.fasosoft.vera.feature.obd

/** Construit la fiche du véhicule à partir de la lecture OBD et du VIN décodé (F15, F16). */
object VehicleSheets {
    fun from(reading: VehicleReading, currentYear: Int): VehicleSheet {
        val vin = VinDecoder.decode(reading.vin, currentYear)
        return VehicleSheet(
            vin = reading.vin,
            make = vin?.make,
            country = vin?.country,
            modelYear = vin?.modelYear,
            fuel = ObdTables.fuel(reading.fuelTypeCode),
            protocol = ObdTables.protocol(reading.protocolCode),
            supportedPids = reading.supportedPids.sorted(),
            odometerFromObd = reading.odometerKm != null,
        )
    }
}

/**
 * Surveille le moteur pendant la conduite, à chaque relevé : surchauffe, batterie (F24) et
 * carburant consommé depuis le dernier bilan de trajet (F26). Temps en millisecondes d'une
 * horloge monotone.
 */
class EngineWatch {
    sealed interface Alert {
        data class Overheating(val temperatureC: Int) : Alert

        data class Battery(val volts: Double, val rpm: Int?) : Alert
    }

    private val coolant = CoolantMonitor()
    private val battery = BatteryMonitor()
    private var liters = 0.0
    private var lastAt: Long? = null

    fun onReadings(readings: EngineReadings, nowMillis: Long): List<Alert> {
        integrate(readings.fuelRateLh, nowMillis)
        val hot = readings.coolantC?.let { coolant.onTemperature(it, nowMillis) } as? CoolantMonitor.Event.Hot
        val low = battery.onReading(readings.voltage, readings.rpm, nowMillis)
        return listOfNotNull(
            hot?.let { Alert.Overheating(it.temperatureC) },
            low?.let { Alert.Battery(it, readings.rpm) },
        )
    }

    /** Litres consommés depuis le dernier bilan, sans le remettre à zéro (affichage du trajet). */
    val litersSoFar: Double? @Synchronized get() = liters.takeIf { it > 0 }

    /** Litres consommés depuis l'appel précédent (`null` si la voiture ne donne pas sa consommation). */
    @Synchronized
    fun takeLiters(): Double? = liters.takeIf { it > 0 }.also { liters = 0.0 }

    /** Liaison perdue : on ne compte pas le temps sans relevé. */
    fun pause() {
        lastAt = null
    }

    @Synchronized
    private fun integrate(rateLh: Double?, nowMillis: Long) {
        val previous = lastAt
        lastAt = nowMillis
        if (rateLh == null || previous == null) return
        val elapsed = (nowMillis - previous).coerceAtMost(MAX_GAP_MS)
        liters += rateLh * elapsed / MILLIS_PER_HOUR
    }

    private companion object {
        const val MAX_GAP_MS = 30_000L
        const val MILLIS_PER_HOUR = 3_600_000.0
    }
}
