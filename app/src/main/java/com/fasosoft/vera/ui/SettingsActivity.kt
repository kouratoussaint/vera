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
import com.fasosoft.vera.launcher.LauncherMode
import com.fasosoft.vera.launcher.LauncherSettingsActivity
import com.fasosoft.vera.listening.ListeningActivity
import com.fasosoft.vera.listening.VoiceKeys
import com.fasosoft.vera.support.BackupActivity
import com.fasosoft.vera.support.BackupKeys
import com.fasosoft.vera.support.DiagnosticActivity
import com.fasosoft.vera.support.UpdateActivity
import com.fasosoft.vera.vehicle.GarageActivity
import com.fasosoft.vera.vehicle.GarageReportActivity
import com.fasosoft.vera.vehicle.Garages
import com.fasosoft.vera.vehicle.VehicleActivity
import com.fasosoft.vera.vehicle.VehicleHealthActivity
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/** Une carte de l'écran Réglages : titre, état actuel et action au toucher. */
private class SettingsEntry(val title: Int, val value: String, val onClick: () -> Unit)

/** Réglages, toujours accessibles depuis la barre latérale : véhicules, apparence, son, journal… */
class SettingsActivity : VeraActivity() {
    private lateinit var binding: ActivitySettingsBinding
    private lateinit var preferences: VeraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (VoiceKeys.isVoiceKey(keyCode)) {
            ListeningActivity.open(this)
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun render() {
        fill(binding.left, carEntries())
        fill(binding.right, appEntries())
    }

    /** Colonne de gauche : la voiture et la conduite. */
    private fun carEntries(): List<SettingsEntry> {
        val garage = Garages.garage.value
        val driver = garage.driver.firstName.ifBlank { getString(R.string.settings_hub_no_name) }
        val driving = when (preferences.drivingMode) {
            true -> R.string.settings_hub_driving_on
            false -> R.string.settings_hub_driving_off
        }
        val clock = when (preferences.screenSaver) {
            true -> R.string.settings_hub_clock_on
            false -> R.string.settings_hub_clock_off
        }
        return listOf(
            screen(
                R.string.garage_title,
                getString(R.string.settings_hub_garage_value, garage.vehicle.name, driver),
                GarageActivity::class.java,
            ),
            screen(R.string.vehicle_title, getString(R.string.settings_hub_vehicle_value), VehicleActivity::class.java),
            screen(
                R.string.settings_hub_health,
                getString(R.string.settings_hub_health_value),
                VehicleHealthActivity::class.java,
            ),
            screen(
                R.string.report_title,
                getString(R.string.settings_hub_report_value),
                GarageReportActivity::class.java,
            ),
            SettingsEntry(R.string.settings_hub_driving, getString(driving)) {
                preferences.drivingMode = !preferences.drivingMode
                render()
            },
            SettingsEntry(
                R.string.settings_hub_clock,
                getString(clock),
            ) {
                preferences.screenSaver = !preferences.screenSaver
                render()
            },
        )
    }

    /** Colonne de droite : l'appli elle-même. */
    private fun appEntries(): List<SettingsEntry> = listOf(
        screen(
            R.string.settings_hub_launcher,
            getString(
                if (LauncherMode.enabled(
                        this,
                    )
                ) {
                    R.string.settings_hub_launcher_on
                } else {
                    R.string.settings_hub_launcher_off
                },
            ),
            LauncherSettingsActivity::class.java,
        ),
        screen(R.string.backup_title, backupValue(), BackupActivity::class.java),
        screen(
            R.string.settings_hub_theme,
            getString(R.string.settings_hub_theme_value, getString(preferences.theme.label)),
            ThemeSettingsActivity::class.java,
        ),
        screen(
            R.string.settings_hub_sound,
            getString(R.string.settings_hub_sound_value),
            AudioSettingsActivity::class.java,
        ),
        screen(R.string.settings_hub_log, getString(R.string.settings_hub_log_value), DiagnosticActivity::class.java),
        screen(
            R.string.settings_hub_update,
            getString(R.string.settings_hub_update_value, BuildConfig.VERSION_NAME),
            UpdateActivity::class.java,
        ),
        screen(R.string.compat_title, getString(R.string.settings_hub_compat_value), CompatibilityActivity::class.java),
    )

    private fun backupValue(): String {
        if (!BackupKeys.isSet(this)) return getString(R.string.settings_hub_backup_off)
        val last = BackupKeys.last(this)?.first?.atZone(ZoneId.systemDefault())?.toLocalDate()
        return getString(
            R.string.settings_hub_backup_on,
            last?.format(DATE) ?: getString(R.string.settings_hub_backup_never),
        )
    }

    private fun screen(title: Int, value: String, target: Class<*>) =
        SettingsEntry(title, value) { startActivity(Intent(this, target)) }

    private fun fill(column: LinearLayout, entries: List<SettingsEntry>) {
        column.removeAllViews()
        entries.forEach { entry ->
            val row = ItemSettingsEntryBinding.inflate(layoutInflater, column, false)
            row.title.setText(entry.title)
            row.value.text = entry.value
            row.root.setOnClickListener { entry.onClick() }
            column.addView(row.root)
        }
    }
}
