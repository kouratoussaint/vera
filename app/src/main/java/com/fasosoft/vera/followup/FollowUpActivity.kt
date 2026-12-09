package com.fasosoft.vera.followup

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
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
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.ui.themeColor
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleHealthActivity
import java.time.LocalDate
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
        binding.dock.bind(this, DockView.Destination.FOLLOW_UP)
        // Le score de santé mène à « Mon véhicule », santé (maquette FasoVehicule)
        binding.health.setOnClickListener { startActivity(Intent(this, VehicleHealthActivity::class.java)) }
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

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun render(snapshot: FollowUpSnapshot) {
        val followUp = snapshot.followUp
        val today = LocalDate.now()
        val report = HealthScore.compute(followUp, VeraState.obd.value.snapshot, today)
        binding.health.text =
            getString(R.string.follow_up_health, Garages.garage.value.vehicle.name, pro.health(report))
        binding.health.setTextColor(themeColor(healthColor(report.score)))
        binding.odometer.text = texts.odometer(followUp.odometer)
        binding.odometerDetail.text = texts.odometerDetail(followUp.odometer)

        FollowUpPlanner.deadlines(followUp, today).forEach { status ->
            val row = deadlineRows.getOrPut(status.deadline.id) { deadlineRow(status.deadline.name) }
            row.name.text = status.deadline.name
            texts.deadline(status).let { (text, color) ->
                row.status.text = text
                row.status.setTextColor(themeColor(color))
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
                row.status.setTextColor(themeColor(color))
            }
            row.done.setOnClickListener {
                val km = followUp.odometer.estimateKm
                dialogs.confirmDone(task, km) { repository.recordDone(task.id, km, LocalDate.now()) }
            }
            row.edit.setOnClickListener { dialogs.task(task, repository::updateTask) }
        }
    }

    private fun taskRow(name: String): ItemFollowUpTaskBinding {
        val row = ItemFollowUpTaskBinding.inflate(layoutInflater, binding.tasks, false)
        row.done.contentDescription = getString(R.string.cd_task_done, name)
        row.edit.contentDescription = getString(R.string.cd_task_edit, name)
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

/** Couleur du score de santé : vert, ambre ou rouge. */
private fun healthColor(score: Int): Int = when {
    score >= HEALTH_GOOD -> R.attr.veraPositive
    score >= HEALTH_FAIR -> R.attr.veraWarning
    else -> R.attr.veraDanger
}

private const val HEALTH_GOOD = 80
private const val HEALTH_FAIR = 50
