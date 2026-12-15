package com.fasosoft.vera.audio

import android.app.AlertDialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.VoiceTuning
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityAudioSettingsBinding
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VoiceTuningState
import java.util.Locale
import kotlinx.coroutines.launch

/**
 * Voix de Vera (v0.16) dans « Voix » : vitesse de la voix (0,9 à 1,2), voix plus douce la nuit,
 * choix parmi les voix françaises hors ligne.
 */
class VoiceTuningPanel(private val activity: AudioSettingsActivity, private val binding: ActivityAudioSettingsBinding) {
    init {
        binding.speechSlower.setOnClickListener { changeRate(VoiceTuning::slower) }
        binding.speechFaster.setOnClickListener { changeRate(VoiceTuning::faster) }
        binding.nightSoft.setOnClickListener { VoiceTuningState.update { it.copy(nightSoft = !it.nightSoft) } }
        binding.chooseVoice.setOnClickListener { chooseVoice() }
        // v0.79 : voix plus forte que la musique (+5 crans pendant qu'elle parle)
        val preferences = VeraPreferences(activity)
        binding.voiceBoost.isActivated = preferences.voiceBoost
        binding.voiceBoost.setOnClickListener {
            preferences.voiceBoost = !preferences.voiceBoost
            binding.voiceBoost.isActivated = preferences.voiceBoost
            if (preferences.voiceBoost) VeraService.say(activity, activity.getString(R.string.voice_sample))
        }
    }

    fun observe(owner: LifecycleOwner) {
        owner.lifecycleScope.launch {
            owner.repeatOnLifecycle(Lifecycle.State.STARTED) { VoiceTuningState.current.collect(::show) }
        }
    }

    private fun show(tuning: VoiceTuning) {
        binding.speechRate.text =
            activity.getString(R.string.speech_rate_value, String.format(Locale.FRANCE, "%.2f", tuning.rate))
        binding.speechSlower.isEnabled = tuning.rate > VoiceTuning.MIN_RATE + EPSILON
        binding.speechFaster.isEnabled = tuning.rate < VoiceTuning.MAX_RATE - EPSILON
        binding.nightSoft.isActivated = tuning.nightSoft
    }

    private fun changeRate(step: (VoiceTuning) -> VoiceTuning) {
        VoiceTuningState.update(step)
        VeraService.say(activity, activity.getString(R.string.speech_rate_sample))
    }

    /** Liste des voix : toucher une voix la choisit et la fait entendre. */
    private fun chooseVoice() {
        val voices = VoiceTuningState.voices.value
        val builder = AlertDialog.Builder(activity).setTitle(R.string.voice_choose_title)
        if (voices.isEmpty()) {
            builder.setMessage(R.string.voice_none).setPositiveButton(android.R.string.ok, null).show()
            return
        }
        val names = listOf(activity.getString(R.string.voice_automatic)) + voices.map(::readable)
        val current = VoiceTuningState.current.value.voiceName
        val checked = voices.indexOf(current) + 1
        builder.setSingleChoiceItems(names.toTypedArray(), checked) { _, which ->
            VoiceTuningState.update { it.copy(voiceName = voices.getOrNull(which - 1)) }
            VeraService.say(activity, activity.getString(R.string.voice_sample))
        }
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /** « fr-fr-x-frd-local » devient « FR-FR X FRD » : les moteurs n'ont pas de nom lisible. */
    private fun readable(name: String): String =
        name.removeSuffix("-local").removeSuffix("-network").replace('-', ' ').uppercase(Locale.FRANCE)

    private companion object {
        const val EPSILON = 0.001f
    }
}
