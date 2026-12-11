package com.fasosoft.vera.trials

import android.os.Bundle
import android.widget.TextView
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.TrialResult
import com.fasosoft.vera.core.support.Trials
import com.fasosoft.vera.databinding.ActivityTrialsBinding
import com.fasosoft.vera.databinding.ItemTrialBinding
import com.fasosoft.vera.support.ShareKind
import com.fasosoft.vera.support.TrialStore
import com.fasosoft.vera.support.chooseAndShare
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.Motion
import com.fasosoft.vera.ui.VeraActivity

/**
 * Essais sur l'autoradio (v0.40) : les 30 cas à vérifier avant la v1.0, rangés par version. Un
 * appui sur « OK » ou « Problème » note le résultat (un second appui le remet « à faire ») ; le
 * rapport d'essai part par Bluetooth ou sur la clé, avec le journal.
 */
class TrialsActivity : VeraActivity() {
    private lateinit var binding: ActivityTrialsBinding
    private val rows = mutableMapOf<String, ItemTrialBinding>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTrialsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        binding.trialsSend.setOnClickListener { chooseAndShare(this, ShareKind.TRIAL) }
        binding.trialsReset.setOnClickListener {
            TrialStore.clear(this)
            render()
        }
        var version: String? = null
        Trials.all.forEach { case ->
            if (case.version != version) {
                version = case.version
                val label = layoutInflater.inflate(R.layout.item_trial_section, binding.trialsList, false) as TextView
                label.text = getString(R.string.trials_section, case.version)
                binding.trialsList.addView(label)
            }
            val row = ItemTrialBinding.inflate(layoutInflater, binding.trialsList, false)
            row.trialTitle.text = case.title
            row.trialHow.text = case.how
            row.trialOk.setOnClickListener { choose(case.id, TrialResult.OK) }
            row.trialProblem.setOnClickListener { choose(case.id, TrialResult.PROBLEM) }
            Motion.pressable(row.trialOk)
            Motion.pressable(row.trialProblem)
            binding.trialsList.addView(row.root)
            rows[case.id] = row
        }
        render()
    }

    /** Le même choix une seconde fois remet l'essai « à faire ». */
    private fun choose(id: String, result: TrialResult) {
        val current = TrialStore.results(this)[id]
        TrialStore.set(this, id, if (current == result) TrialResult.TODO else result)
        render()
    }

    private fun render() {
        val results = TrialStore.results(this)
        rows.forEach { (id, row) ->
            val result = results[id] ?: TrialResult.TODO
            row.trialOk.isActivated = result == TrialResult.OK
            row.trialProblem.isActivated = result == TrialResult.PROBLEM
        }
        val counts = Trials.counts(results)
        binding.trialsSummary.text = getString(
            R.string.trials_summary,
            counts[TrialResult.OK] ?: 0,
            counts[TrialResult.PROBLEM] ?: 0,
            counts[TrialResult.TODO] ?: 0,
        )
    }
}
