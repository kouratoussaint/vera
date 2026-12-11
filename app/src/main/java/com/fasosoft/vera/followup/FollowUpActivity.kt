package com.fasosoft.vera.followup

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.widget.ProgressBar
import androidx.annotation.AttrRes
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.data.followup.FollowUpSnapshot
import com.fasosoft.vera.data.followup.setOdometer
import com.fasosoft.vera.databinding.ActivityFollowUpBinding
import com.fasosoft.vera.databinding.ItemDeadlineBinding
import com.fasosoft.vera.databinding.ItemFollowUpTaskBinding
import com.fasosoft.vera.feature.assistant.pro.HealthScore
import com.fasosoft.vera.feature.assistant.pro.ProSpeech
import com.fasosoft.vera.feature.followup.FollowUpPlanner
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.trips.TripsActivity
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.showKmWithMiles
import com.fasosoft.vera.ui.stateColor
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleHealthActivity
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/**
 * Suivi de la voiture (F08, F09) : compteur estimé, échéances, entretiens et carnet.
 * Tout se règle ici à l'arrêt ; en roulant, Vera rappelle et note à la voix.
 */
class FollowUpActivity : VeraActivity() {
    private lateinit var binding: ActivityFollowUpBinding
    private val texts by lazy { FollowUpTexts(this) }
    private val dialogs by lazy { FollowUpDialogs(this, texts) }
    private val repository get() = VeraState.followUp
    private val pro by lazy { ProSpeech.french() }
    private val taskRows = mutableMapOf<String, ItemFollowUpTaskBinding>()
    private val deadlineRows = mutableMapOf<String, ItemDeadlineBinding>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFollowUpBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.CAR)
        // Le score de santé mène à « Mon véhicule », santé (maquette FasoVehicule)
        binding.health.setOnClickListener { startActivity(Intent(this, VehicleHealthActivity::class.java)) }
        // v0.19 : carnet de trajets
        binding.trips.setOnClickListener { startActivity(Intent(this, TripsActivity::class.java)) }
        binding.odometerEdit.setOnClickListener {
            dialogs.odometer(repository.snapshot.value?.followUp?.odometer?.estimateKm) { km ->
                repository.setOdometer(km, LocalDate.now())
            }
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { repository.snapshot.filterNotNull().collect(::render) }
                launch { repository.log.collect { binding.log.text = texts.log(it) } }
            }
        }
    }

    private fun render(snapshot: FollowUpSnapshot) {
        val followUp = snapshot.followUp
        val today = LocalDate.now()
        val report = HealthScore.compute(followUp, VeraState.obd.value.snapshot, today)
        binding.health.text =
            getString(R.string.follow_up_health, Garages.garage.value.vehicle.name, pro.health(report))
        binding.health.stateColor(healthColor(report.score))
        // v0.45 : les miles à côté, plus petits
        val km = followUp.odometer.estimateKm
        if (km != null) {
            binding.odometer.showKmWithMiles(texts.odometer(followUp.odometer), km)
        } else {
            binding.odometer.text = texts.odometer(followUp.odometer)
        }
        binding.odometerDetail.text = texts.odometerDetail(followUp.odometer)

        FollowUpPlanner.deadlines(followUp, today).forEach { status ->
            val row = deadlineRows.getOrPut(status.deadline.id) { deadlineRow(status.deadline.name) }
            row.name.text = status.deadline.name
            texts.deadline(status).let { (text, color) ->
                row.status.text = text
                row.status.stateColor(color)
            }
            row.date.setOnClickListener {
                dialogs.date(status.deadline.dueDate) { repository.setDeadline(status.deadline.id, it) }
            }
        }

        FollowUpPlanner.tasks(followUp, today).forEach { status ->
            val task = status.task
            val row = taskRows.getOrPut(task.id) { taskRow(task.name) }
            row.name.text = task.name
            row.interval.text = texts.interval(task)
            texts.task(status).let { (text, color) ->
                row.status.text = text
                row.status.stateColor(color)
                row.gauge.show(status.wear, color)
            }
            row.done.setOnClickListener {
                val km = followUp.odometer.estimateKm
                dialogs.confirmDone(task, km) { repository.recordDone(task.id, km, LocalDate.now()) }
            }
            // v0.44 : toucher la ligne règle l'entretien ; « Fait » reste le seul bouton
            row.root.setOnClickListener { dialogs.task(task, repository::updateTask) }
        }
    }

    private fun taskRow(name: String): ItemFollowUpTaskBinding {
        val row = ItemFollowUpTaskBinding.inflate(layoutInflater, binding.tasks, false)
        row.done.contentDescription = getString(R.string.cd_task_done, name)
        row.root.contentDescription = getString(R.string.cd_task_edit, name)
        binding.tasks.addView(row.root)
        return row
    }

    private fun deadlineRow(name: String): ItemDeadlineBinding {
        val row = ItemDeadlineBinding.inflate(layoutInflater, binding.deadlines, false)
        row.date.contentDescription = getString(R.string.cd_deadline_date, name)
        binding.deadlines.addView(row.root)
        return row
    }
}

/** v0.44 : jauge d'usure de l'entretien, de la couleur de son état ; vide si rien n'est connu. */
private fun ProgressBar.show(wear: Double?, @AttrRes color: Int) {
    progress = ((wear ?: 0.0).coerceAtMost(1.0) * max).roundToInt()
    progressTintList = ColorStateList.valueOf(context.themeColor(color))
    progressBackgroundTintList = ColorStateList.valueOf(context.themeColor(R.attr.veraTrack))
}

/** Couleur du score de santé : vert, ambre ou rouge. */
private fun healthColor(score: Int): Int = when {
    score >= HEALTH_GOOD -> R.attr.veraPositive
    score >= HEALTH_FAIR -> R.attr.veraWarning
    else -> R.attr.veraDanger
}

private const val HEALTH_GOOD = 80
private const val HEALTH_FAIR = 50
