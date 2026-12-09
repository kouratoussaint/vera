package com.fasosoft.vera.audio

import android.Manifest
import android.view.View
import android.widget.Switch
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import com.fasosoft.vera.R
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.service.MicrophonePermission
import com.fasosoft.vera.service.VeraService
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.themeColor

/**
 * Interrupteur du mot de réveil « Vera » (F07), dans l'écran « Son et mot de réveil » depuis que
 * l'accueil suit les maquettes. Demande le micro avant d'activer l'écoute.
 */
class WakeWordSwitch(
    private val activity: ComponentActivity,
    private val toggle: Switch,
    private val status: TextView,
) {
    private val microphone = activity.registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        VeraService.setWakeWord(activity, granted)
        if (!granted) toggle.isChecked = false
    }

    init {
        toggle.isChecked = VeraPreferences(activity).wakeWordEnabled
        toggle.setOnCheckedChangeListener { _, checked -> onToggled(checked) }
    }

    private fun onToggled(enabled: Boolean) {
        if (enabled && !MicrophonePermission.granted(activity)) {
            microphone.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            VeraService.setWakeWord(activity, enabled)
        }
        show(VeraState.wakeWordActive.value)
    }

    fun show(active: Boolean) {
        val text = when {
            !toggle.isChecked -> null
            active -> R.string.wake_word_listening
            !MicrophonePermission.granted(activity) -> R.string.wake_word_need_mic
            else -> R.string.wake_word_paused
        }
        status.visibility = if (text == null) View.GONE else View.VISIBLE
        text?.let(status::setText)
        status.setTextColor(activity.themeColor(if (active) R.attr.veraPositive else R.attr.veraTextSecondary))
    }
}
