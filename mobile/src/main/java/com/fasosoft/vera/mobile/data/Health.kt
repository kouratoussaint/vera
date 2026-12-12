package com.fasosoft.vera.mobile.data

import com.fasosoft.vera.core.sync.EngineData
import com.fasosoft.vera.core.sync.PaperData
import com.fasosoft.vera.core.sync.TaskData

/**
 * Score de santé sur 100, avec les mêmes règles que celui de Vera (`HealthScore`, F22) : part de
 * 100 et retire des points pour chaque entretien ou papier en retard ou proche, chaque code défaut,
 * le voyant moteur, une batterie faible ou un moteur trop chaud.
 */
internal object Health {
    const val MAX = 100
    private const val TASK_DUE = 15
    private const val TASK_SOON = 5
    private const val PAPER_DUE = 20
    private const val PAPER_SOON = 5
    private const val PER_CODE = 10
    private const val CODES_MAX = 30
    private const val WARNING_LIGHT = 10
    private const val BATTERY = 10
    private const val HOT = 20
    private const val HOT_C = 105
    private const val BATTERY_OFF_V = 12.0
    private const val BATTERY_RUNNING_V = 13.2
    const val VERY_GOOD = 85
    const val GOOD = 70
    const val WATCH = 50

    fun score(tasks: List<TaskData>, papers: List<PaperData>, engine: EngineData?): Int {
        val carnet = tasks.sumOf { penalty(it.urgency, TASK_DUE, TASK_SOON) } +
            papers.sumOf { penalty(it.urgency, PAPER_DUE, PAPER_SOON) }
        return (MAX - carnet - engine(engine)).coerceAtLeast(0)
    }

    /** « Très bon », « Bon », « À surveiller », « À faire réparer ». */
    fun label(score: Int): String = when {
        score >= VERY_GOOD -> "Très bon"
        score >= GOOD -> "Bon"
        score >= WATCH -> "À surveiller"
        else -> "À faire réparer"
    }

    fun tone(score: Int): Tone = when {
        score >= GOOD -> Tone.POSITIVE
        score >= WATCH -> Tone.WARNING
        else -> Tone.DANGER
    }

    private fun penalty(urgency: String, due: Int, soon: Int) = when (Urgency.of(urgency)) {
        Urgency.DUE -> due
        Urgency.SOON -> soon
        else -> 0
    }

    private fun engine(engine: EngineData?): Int {
        if (engine == null || !engine.connected) return 0
        val codes = engine.codes.orEmpty().size
        val running = (engine.rpm ?: 0) > 0
        val volts = engine.voltage
        val weak = volts != null && volts < if (running) BATTERY_RUNNING_V else BATTERY_OFF_V
        return (codes * PER_CODE).coerceAtMost(CODES_MAX) +
            (if (engine.milOn) WARNING_LIGHT else 0) +
            (if (weak) BATTERY else 0) +
            (if ((engine.coolantC ?: 0) >= HOT_C) HOT else 0)
    }
}
