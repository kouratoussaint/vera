package com.fasosoft.vera.ui

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.widget.LinearLayout
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivitySettingsBinding
import com.fasosoft.vera.databinding.ItemSettingsEntryBinding
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.support.DiagnosticActivity
import com.fasosoft.vera.support.UpdateActivity
import com.fasosoft.vera.vehicle.VehicleActivity

/** Réglages, toujours accessibles depuis la barre latérale : apparence, son, journal, mise à jour. */
class SettingsActivity : VeraActivity() {
    private lateinit var binding: ActivitySettingsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        NavRail.bind(this, binding.rail, NavRail.Destination.SETTINGS)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        binding.left.removeAllViews()
        binding.right.removeAllViews()
        val preferences = VeraPreferences(this)
        val theme = getString(preferences.theme.label)
        val driving =
            getString(
                if (preferences.drivingMode) R.string.settings_hub_driving_on else R.string.settings_hub_driving_off,
            )
        val update = getString(R.string.settings_hub_update_value, BuildConfig.VERSION_NAME)
        entry(
            binding.left,
            R.string.settings_hub_theme,
            getString(R.string.settings_hub_theme_value, theme),
            ThemeSettingsActivity::class.java,
        )
        entry(
            binding.left,
            R.string.settings_hub_sound,
            getString(R.string.settings_hub_sound_value),
            AudioSettingsActivity::class.java,
        )
        entry(
            binding.left,
            R.string.vehicle_title,
            getString(R.string.settings_hub_vehicle_value),
            VehicleActivity::class.java,
        )
        entry(binding.left, R.string.settings_hub_driving, driving) {
            preferences.drivingMode = !preferences.drivingMode
            render()
        }
        entry(
            binding.right,
            R.string.settings_hub_log,
            getString(R.string.settings_hub_log_value),
            DiagnosticActivity::class.java,
        )
        entry(binding.right, R.string.settings_hub_update, update, UpdateActivity::class.java)
        entry(
            binding.right,
            R.string.compat_title,
            getString(R.string.settings_hub_compat_value),
            CompatibilityActivity::class.java,
        )
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun entry(column: LinearLayout, title: Int, value: String, screen: Class<*>) =
        entry(column, title, value) { startActivity(Intent(this, screen)) }

    private fun entry(column: LinearLayout, title: Int, value: String, onClick: () -> Unit) {
        val row = ItemSettingsEntryBinding.inflate(layoutInflater, column, false)
        row.title.setText(title)
        row.value.text = value
        row.root.setOnClickListener { onClick() }
        column.addView(row.root)
    }
}
