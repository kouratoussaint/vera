package com.fasosoft.vera.mobile.scanner

import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.WifiAddress
import com.fasosoft.vera.mobile.data.Metric
import com.fasosoft.vera.mobile.data.Tone
import com.fasosoft.vera.mobile.data.Words

/** Les valeurs lues en direct et les enregistrements, mis en mots (Vera Mobile 0.9). Pur. */
internal object ScannerWords {
    private const val UNREAD = "non lu"
    private const val SPEED_SPAN = 160.0
    private const val RPM_SPAN = 6_000.0
    private const val RPM_HIGH = 4_000
    private const val IDLE_RPM = 1_000
    private const val L100_SPAN = 20.0
    private const val LH_SPAN = 10.0
    private const val FUEL_LOW = 15
    private const val PERCENT = 100.0
    private const val SECOND_MS = 1_000L
    private const val MINUTE_S = 60L
    private const val HOUR_MIN = 60L

    /** Les mesures comme celles copiées de Vera, pour reprendre leurs mots (liquide, batterie…). */
    fun engine(r: EngineReadings?): EngineData? = r?.let {
        EngineData(
            connected = true,
            coolantC = it.coolantC,
            rpm = it.rpm,
            speedKmh = it.speedKmh,
            voltage = it.voltage,
            loadPercent = it.loadPercent,
            fuelLevelPercent = it.fuelLevelPercent,
            ambientC = it.ambientC,
            intakeC = it.intakeC,
        )
    }

    fun speed(r: EngineReadings?): Metric {
        val v = r?.speedKmh ?: return unread("km/h")
        return Metric(v.toString(), "km/h", v / SPEED_SPAN, if (v == 0) "À l'arrêt" else "En route", Tone.ACCENT)
    }

    fun rpm(r: EngineReadings?): Metric {
        val v = r?.rpm ?: return unread("tr/min")
        val (state, tone) = when {
            v == 0 -> "Moteur arrêté" to Tone.NEUTRAL
            v <= IDLE_RPM -> "Au ralenti" to Tone.ACCENT
            v >= RPM_HIGH -> "Haut régime" to Tone.WARNING
            else -> "Normal" to Tone.ACCENT
        }
        return Metric(Words.thousands(v), "tr/min", v / RPM_SPAN, state, tone)
    }

    /** En roulant, des L/100 km ; à l'arrêt, des litres par heure. */
    fun consumption(r: EngineReadings?): Metric {
        val l100 = r?.instantL100
        val rate = r?.fuelRateLh
        return when {
            l100 != null -> Metric(Words.decimal(l100), "L/100", l100 / L100_SPAN, "à l'instant", Tone.ACCENT)
            rate != null -> Metric(Words.decimal(rate), "L/h", rate / LH_SPAN, "à l'arrêt", Tone.ACCENT)
            else -> unread("L/100")
        }
    }

    fun fuel(r: EngineReadings?): Metric {
        val v = r?.fuelLevelPercent ?: return unread("%")
        val (state, tone) = if (v <= FUEL_LOW) "Réserve" to Tone.WARNING else "Niveau" to Tone.POSITIVE
        return Metric(v.toString(), "%", v / PERCENT, state, tone)
    }

    /**
     * Pour l'écran : une valeur absente d'un relevé reprend celle du relevé d'avant (le boîtier en
     * perd parfois une) ; absente deux fois de suite, elle s'efface. Le CSV, lui, garde le vide.
     */
    fun hold(previous: EngineReadings?, next: EngineReadings): EngineReadings = previous?.let {
        next.copy(
            coolantC = next.coolantC ?: it.coolantC,
            rpm = next.rpm ?: it.rpm,
            speedKmh = next.speedKmh ?: it.speedKmh,
            voltage = next.voltage ?: it.voltage,
            loadPercent = next.loadPercent ?: it.loadPercent,
            fuelRateLh = next.fuelRateLh ?: it.fuelRateLh,
            fuelLevelPercent = next.fuelLevelPercent ?: it.fuelLevelPercent,
            ambientC = next.ambientC ?: it.ambientC,
            intakeC = next.intakeC ?: it.intakeC,
        )
    } ?: next

    /** « 1 h 05 », « 12 min », « 40 s ». */
    fun duration(ms: Long): String {
        val seconds = ms / SECOND_MS
        val minutes = seconds / MINUTE_S
        return when {
            minutes >= HOUR_MIN -> "${minutes / HOUR_MIN} h ${"%02d".format(minutes % HOUR_MIN)}"
            minutes >= 1 -> "$minutes min"
            else -> "$seconds s"
        }
    }

    /** « 24 min · 18,4 km · 7,1 L/100 · maxi 92 km/h » ; « 3 relevés » s'il n'a pas roulé. */
    fun summary(s: RecordingSummary): String = listOfNotNull(
        duration(s.durationMs),
        s.distanceKm.takeIf { it >= MIN_KM }?.let { "${Words.decimal(it)} km" },
        s.l100?.let { "${Words.decimal(it)} L/100" },
        s.maxSpeedKmh?.takeIf { it > 0 }?.let { "maxi $it km/h" },
        "${Words.thousands(s.points)} relevé${if (s.points > 1) "s" else ""}".takeIf { s.distanceKm < MIN_KM },
    ).joinToString(" · ")

    /** « 192.168.0.10:35000 » ou « 192.168.0.10 » (port 35000) → adresse du boîtier. */
    fun address(text: String): WifiAddress? {
        val parts = text.trim().split(':')
        val port = parts.getOrNull(1) ?: WifiAddress.DEFAULT_PORT.toString()
        return if (parts.size > 2) null else WifiAddress.parse(parts[0], port)
    }

    private const val MIN_KM = 0.1

    private fun unread(unit: String) = Metric("—", unit, 0.0, UNREAD, Tone.NEUTRAL)
}
