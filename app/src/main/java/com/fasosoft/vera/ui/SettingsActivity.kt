package com.fasosoft.vera.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import com.fasosoft.vera.R
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityTilesBinding
import com.fasosoft.vera.launcher.LauncherMode
import com.fasosoft.vera.launcher.LauncherSettingsActivity
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.speed.SpeedSettingsActivity
import com.fasosoft.vera.support.BackupActivity
import com.fasosoft.vera.support.BackupKeys
import com.fasosoft.vera.support.PasswordChecks
import com.fasosoft.vera.vehicle.GarageActivity
import com.fasosoft.vera.vehicle.Garages
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Réglages (v0.43) : six grandes tuiles (véhicules et conducteurs, vitesse et alertes, son et
 * voix, apparence, écran d'accueil, sauvegarde) et « Avancé » pour le reste
 * ([AdvancedSettingsActivity]).
 */
class SettingsActivity : VeraActivity() {
    private lateinit var binding: ActivityTilesBinding
    private lateinit var preferences: VeraPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTilesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        preferences = VeraPreferences(this)
        binding.title.setText(R.string.settings_hub_title)
        binding.more.visibility = View.VISIBLE
        binding.moreTitle.setText(R.string.settings_advanced)
        binding.moreValue.setText(R.string.settings_advanced_value)
        binding.more.setOnClickListener { open(AdvancedSettingsActivity::class.java) }
        binding.dock.bind(this, DockView.Destination.SETTINGS)
    }

    override fun onResume() {
        super.onResume()
        fillTiles(binding.tiles, tiles(), COLUMNS)
    }

    private fun tiles(): List<Tile> {
        val garage = Garages.garage.value
        val driver = garage.driver.firstName.ifBlank { getString(R.string.settings_hub_no_name) }
        val profile = VeraState.speedSettings.value.activeProfile
        val launcher = if (LauncherMode.enabled(
                this,
            )
        ) {
            R.string.settings_tile_launcher_on
        } else {
            R.string.settings_tile_launcher_off
        }
        return listOf(
            Tile(
                R.string.garage_title,
                R.drawable.ic_m_vehicle,
                getString(R.string.settings_tile_garage, garage.vehicle.name, driver),
            ) {
                open(GarageActivity::class.java)
            },
            Tile(
                R.string.settings_tile_speed,
                R.drawable.ic_m_gauge,
                getString(R.string.speed_profile_chip, profile.name, profile.limitKmh),
            ) {
                open(SpeedSettingsActivity::class.java)
            },
            Tile(R.string.settings_hub_sound, R.drawable.ic_m_volume, getString(R.string.settings_tile_sound)) {
                open(AudioSettingsActivity::class.java)
            },
            Tile(
                R.string.settings_hub_theme,
                R.drawable.ic_m_sun,
                getString(R.string.settings_tile_theme, getString(preferences.theme.label)),
            ) {
                open(ThemeSettingsActivity::class.java)
            },
            Tile(R.string.settings_tile_launcher, R.drawable.ic_m_home, getString(launcher)) {
                open(LauncherSettingsActivity::class.java)
            },
            Tile(R.string.backup_title, R.drawable.ic_m_restore, backupValue()) { open(BackupActivity::class.java) },
        )
    }

    private fun backupValue(): String {
        val last = BackupKeys.last(this)?.first?.atZone(ZoneId.systemDefault())?.toLocalDate()
        return when {
            !BackupKeys.isSet(this) -> getString(R.string.settings_tile_backup_off)
            // v0.45 : rappel du mot de passe tous les 30 jours
            PasswordChecks.due(this) -> getString(R.string.settings_tile_backup_check)
            else -> getString(
                R.string.settings_tile_backup_on,
                last?.format(DATE) ?: getString(R.string.settings_hub_backup_never),
            )
        }
    }

    private fun open(target: Class<*>) = startActivity(Intent(this, target))

    private companion object {
        const val COLUMNS = 3
    }
}
