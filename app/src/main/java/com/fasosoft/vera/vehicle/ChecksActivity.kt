package com.fasosoft.vera.vehicle

import android.os.Bundle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.WeeklyChecks
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.support.DiagnosticLog
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * Contrôles avant départ (v0.56) : pneus, niveaux et feux, une fois par semaine. Chaque point se
 * coche d'un appui (le temps de l'écran) ; « C'est fait » garde seulement la date du contrôle.
 * v0.60 : un deuxième appui signale un problème, gardé et rappelé à chaque salutation jusqu'à ce
 * qu'un troisième appui le dise réglé.
 */
class ChecksActivity : VeraActivity() {
    private lateinit var reading: Reading
    private lateinit var preferences: VeraPreferences
    private val ticked = mutableSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        reading = Reading(this, binding, DockView.Destination.CAR)
        reading.title(R.string.checks_title)
        reading.action(R.string.checks_done) { done() }
        savedInstanceState?.getStringArrayList(STATE_TICKED)?.let(ticked::addAll)
        render()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putStringArrayList(STATE_TICKED, ArrayList(ticked))
    }

    private fun render() {
        reading.clear()
        val today = LocalDate.now()
        val last = preferences.checksDone
        reading.row(
            getString(R.string.checks_state),
            statusText(this, last, today),
            if (WeeklyChecks.due(last, today)) R.attr.veraWarning else R.attr.veraPositive,
        )
        val problems = preferences.checksProblems
        if (problems.isNotEmpty()) {
            reading.row(getString(R.string.checks_problems), problems.joinToString(" · "), R.attr.veraWarning)
        }
        SECTIONS.forEach { (title, items) ->
            reading.section(getString(title))
            resources.getStringArray(items).forEach { item -> point(item, problems) }
        }
        reading.paragraph(getString(R.string.checks_note))
    }

    /** v0.60 : un appui coche, le deuxième signale un problème (gardé), le troisième le dit réglé. */
    private fun point(item: String, problems: List<String>) {
        val name = item.substringBefore(" — ")
        val problem = name in problems
        val on = name in ticked
        reading.row(
            when {
                problem -> "⚠  $name"
                on -> "✓  $name"
                else -> "○  $name"
            },
            item.substringAfter(" — ", ""),
            when {
                problem -> R.attr.veraWarning
                on -> R.attr.veraPositive
                else -> R.attr.veraTextSecondary
            },
        ).setOnClickListener {
            when {
                problem -> preferences.checksProblems = problems - name
                on -> {
                    ticked -= name
                    preferences.checksProblems = problems + name
                    DiagnosticLog.info(Area.SUIVI, "Contrôles : problème signalé ($name)")
                }
                else -> ticked += name
            }
            render()
        }
    }

    private fun done() {
        preferences.checksDone = LocalDate.now()
        DiagnosticLog.info(Area.SUIVI, "Contrôles avant départ faits (${ticked.size} points cochés)")
        finish()
    }

    companion object {
        private const val STATE_TICKED = "ticked"
        private val DATE = DateTimeFormatter.ofPattern("dd/MM")
        private val SECTIONS = listOf(
            R.string.checks_tires to R.array.checks_tires_items,
            R.string.checks_levels to R.array.checks_levels_items,
            R.string.checks_lights to R.array.checks_lights_items,
        )

        /** « À faire aujourd'hui » ou « Faits le 05/12 · prochains dans 3 jours ». */
        fun statusText(context: android.content.Context, last: LocalDate?, today: LocalDate): String = when {
            last == null -> context.getString(R.string.checks_never)
            WeeklyChecks.due(last, today) -> context.getString(R.string.checks_due, last.format(DATE))
            else -> context.getString(R.string.checks_next, last.format(DATE), WeeklyChecks.daysLeft(last, today))
        }
    }
}
