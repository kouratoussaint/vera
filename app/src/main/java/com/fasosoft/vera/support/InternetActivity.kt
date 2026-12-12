package com.fasosoft.vera.support

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.UpdateChannel
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity

/**
 * Internet (v0.46) : coupé par défaut. Cet écran dit à quoi il servirait et ce qui n'y passe
 * jamais, l'autorise (après confirmation) ou le coupe, et choisit le canal des mises à jour.
 */
class InternetActivity : VeraActivity() {
    private lateinit var reading: Reading
    private lateinit var preferences: VeraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        reading = Reading(this, binding)
        reading.title(R.string.internet_title)
        render()
    }

    private fun render() {
        val on = preferences.internetAllowed
        reading.action(if (on) R.string.internet_turn_off else R.string.internet_turn_on) { toggle() }
        reading.clear()
        reading.row(
            getString(R.string.internet_title),
            getString(if (on) R.string.internet_state_on else R.string.internet_state_off),
            if (on) R.attr.veraPositive else R.attr.veraTextSecondary,
        )
        reading.section(getString(R.string.internet_uses))
        resources.getStringArray(R.array.internet_uses_items).forEach { reading.paragraph("•  $it") }
        reading.section(getString(R.string.internet_never))
        resources.getStringArray(R.array.internet_never_items).forEach { reading.paragraph("•  $it") }
        reading.section(getString(R.string.internet_channel))
        UpdateChannel.entries.forEach { channel ->
            val chosen = channel == preferences.updateChannel
            val (name, detail) = when (channel) {
                UpdateChannel.STABLE -> R.string.internet_channel_stable to R.string.internet_channel_stable_detail
                UpdateChannel.TRIAL -> R.string.internet_channel_trial to R.string.internet_channel_trial_detail
            }
            reading.row(
                (if (chosen) "✓  " else "") + getString(name),
                getString(detail),
                if (chosen) R.attr.veraPositive else R.attr.veraTextSecondary,
            ).setOnClickListener {
                preferences.updateChannel = channel
                preferences.availableVersion = null
                preferences.lastUpdateCheck = 0L
                render()
            }
        }
        reading.paragraph(getString(R.string.internet_connection))
    }

    /** Autoriser demande confirmation ; couper est immédiat. */
    private fun toggle() {
        if (preferences.internetAllowed) {
            set(false)
            return
        }
        confirmInternet { set(true) }
    }

    private fun set(allowed: Boolean) {
        preferences.internetAllowed = allowed
        if (!allowed) preferences.availableVersion = null
        DiagnosticLog.info(Area.MAJ, "Internet : ${if (allowed) "autorisé" else "coupé"} par le conducteur")
        render()
    }
}

/** Autoriser internet demande toujours confirmation (v0.46) ; v0.60 : aussi depuis l'écran Drive. */
internal fun Activity.confirmInternet(allow: () -> Unit) {
    AlertDialog.Builder(this)
        .setTitle(R.string.internet_confirm_title)
        .setMessage(R.string.internet_confirm)
        .setPositiveButton(R.string.internet_turn_on) { _, _ -> allow() }
        .setNegativeButton(R.string.follow_up_cancel, null)
        .show()
}
