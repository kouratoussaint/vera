package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.AirData
import com.fasosoft.vera.core.sync.EngineData

/** Une mesure du moteur pour sa carte (maquette MobileMoteur) : valeur, unité, jauge, état. */
internal data class Metric(val value: String, val unit: String, val fraction: Double, val state: String, val tone: Tone)

/** Les mesures et la clim copiées de Vera, mises en mots (maquette MobileMoteur). */
internal object EngineWords {
    private const val COLD_C = 60
    private const val HOT_C = 105
    private const val COOLANT_LOW = 40.0
    private const val COOLANT_SPAN = 80.0
    private const val VOLT_LOW = 11.0
    private const val VOLT_SPAN = 4.0
    private const val RUNNING_GOOD_V = 13.2
    private const val OFF_GOOD_V = 12.4
    private const val OFF_FAIR_V = 12.0
    private const val IDLE_RPM = 1000
    private const val LIGHT_LOAD = 35
    private const val MEDIUM_LOAD = 70
    private const val INTAKE_SPAN = 90.0
    private const val INTAKE_HOT = 60
    private const val PERCENT = 100.0
    const val FAN_STEPS = 4
    private const val UNREAD = "non lu"

    fun coolant(engine: EngineData?): Metric {
        val c = engine?.coolantC ?: return unread("°C")
        val (state, tone) = when {
            c < COLD_C -> "Froid" to Tone.ACCENT
            c < HOT_C -> "Normal" to Tone.POSITIVE
            else -> "Trop chaud" to Tone.DANGER
        }
        return Metric(c.toString(), "°C", (c - COOLANT_LOW) / COOLANT_SPAN, state, tone)
    }

    fun battery(engine: EngineData?): Metric {
        val v = engine?.voltage ?: return unread("V")
        val running = (engine.rpm ?: 0) > 0
        val (state, tone) = when {
            running && v >= RUNNING_GOOD_V -> "Charge normale" to Tone.POSITIVE
            running -> "Charge faible" to Tone.DANGER
            v >= OFF_GOOD_V -> "Bonne" to Tone.POSITIVE
            v >= OFF_FAIR_V -> "Correcte" to Tone.WARNING
            else -> "Faible" to Tone.DANGER
        }
        return Metric(Words.decimal(v), "V", (v - VOLT_LOW) / VOLT_SPAN, state, tone)
    }

    fun load(engine: EngineData?): Metric {
        val load = engine?.loadPercent ?: return unread("%")
        val rpm = engine.rpm ?: 0
        val state = when {
            rpm == 0 -> "Moteur arrêté"
            rpm <= IDLE_RPM -> "Au ralenti"
            load <= LIGHT_LOAD -> "Légère"
            load <= MEDIUM_LOAD -> "Moyenne"
            else -> "Forte"
        }
        return Metric(load.toString(), "%", load / PERCENT, state, Tone.ACCENT)
    }

    fun intake(engine: EngineData?): Metric {
        val c = engine?.intakeC ?: return unread("°C")
        val (state, tone) = if (c <= INTAKE_HOT) "Normal" to Tone.ACCENT else "Chaud" to Tone.WARNING
        return Metric(c.toString(), "°C", c / INTAKE_SPAN, state, tone)
    }

    /** « Consigne 24 °C · dehors 34 °C ». */
    fun airDetail(air: AirData, engine: EngineData?): String = listOfNotNull(
        when {
            air.low -> "Consigne LO"
            air.high -> "Consigne HI"
            else -> air.temperatureC?.let { "Consigne ${Words.decimal(it, if (it % 1.0 == 0.0) 0 else 1)} °C" }
        },
        engine?.ambientC?.let { "dehors $it °C" },
    ).joinToString(" · ")

    private fun unread(unit: String) = Metric("—", unit, 0.0, UNREAD, Tone.NEUTRAL)
}
