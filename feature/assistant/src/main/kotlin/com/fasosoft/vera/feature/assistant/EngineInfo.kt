package com.fasosoft.vera.feature.assistant

import com.fasosoft.vera.feature.obd.EngineReadings
import com.fasosoft.vera.feature.obd.ObdSnapshot
import com.fasosoft.vera.feature.obd.ObdSpeech
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Autres mesures du moteur à la voix (v0.35), lues par le boîtier OBD : régime, niveau du
 * réservoir, température extérieure et d'admission, charge, consommation instantanée, et un bilan
 * (température, batterie, codes défaut).
 */
class EngineInfo(private val phrases: Map<String, String>, private val engine: ObdSpeech) {
    /** Mesure simple : sa valeur, la phrase qui la dit, la phrase quand la voiture ne la donne pas. */
    private class Reading(val value: (EngineReadings) -> Any?, val known: String, val unknown: String)

    private val readings = mapOf(
        "regime" to Reading({ r -> r.rpm?.takeIf { it > 0 } }, "regime", "regimeArret"),
        "exterieur" to Reading({ it.ambientC }, "exterieur", "exterieurInconnu"),
        "admission" to Reading({ it.intakeC }, "admission", "admissionInconnue"),
        "charge" to Reading({ it.loadPercent }, "charge", "chargeInconnue"),
        "instantanee" to Reading(
            { r -> r.instantL100?.let { "%.1f".format(Locale.FRENCH, it) } },
            "instantanee",
            "instantaneeInconnue",
        ),
    )

    fun say(topic: String, obd: ObdSnapshot, tankLiters: Int?): String {
        val r = obd.readings
        val reading = readings[topic]
        return when {
            !obd.connected || r == null -> phrase("obdAbsent")
            topic == "bilan" -> listOf(
                engine.temperature(r.coolantC, true),
                engine.battery(r.voltage, r.rpm, true),
                engine.codes(obd.codes, obd.milOn),
            ).joinToString(" ")
            // v1.1.0 : trop lent pour une valeur aux 100 km, le débit en litres par heure
            topic == "instantanee" && r.instantL100 == null && r.fuelRateLh != null ->
                phrase("instantaneeHeure", "%.1f".format(Locale.FRENCH, r.fuelRateLh))
            reading != null -> reading.value(r)?.let { phrase(reading.known, it) } ?: phrase(reading.unknown)
            else -> fuel(r.fuelLevelPercent, tankLiters)
        }
    }

    private fun fuel(percent: Int?, tank: Int?): String = when {
        percent == null -> phrase("carburantInconnu")
        tank == null -> phrase("carburantSansReservoir").replace("{pct}", percent.toString())
        else -> phrase("carburant").replace("{pct}", percent.toString())
            .replace("{litres}", (tank * percent / PERCENT.toDouble()).roundToInt().toString())
    }

    private fun phrase(key: String, value: Any? = null): String =
        phrases.getValue(key).replace("{n}", value?.toString().orEmpty())

    companion object {
        val TOPICS = setOf("regime", "carburant", "exterieur", "admission", "charge", "instantanee", "bilan")
        private const val PERCENT = 100
    }
}
