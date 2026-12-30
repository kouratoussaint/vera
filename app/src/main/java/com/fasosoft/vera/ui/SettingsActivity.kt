package com.fasosoft.vera.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import com.fasosoft.vera.BuildConfig
import com.fasosoft.vera.R
import com.fasosoft.vera.audio.AudioSettingsActivity
import com.fasosoft.vera.core.sync.SyncProtocol
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityTilesBinding
import com.fasosoft.vera.phone.PairedPhones
import com.fasosoft.vera.phone.PhoneBluetooth
import com.fasosoft.vera.phone.PhonesActivity
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.support.BackupActivity
import com.fasosoft.vera.support.BackupKeys
import com.fasosoft.vera.support.PasswordChecks
import com.fasosoft.vera.support.driveStatus
import com.fasosoft.vera.vehicle.GarageActivity
import com.fasosoft.vera.vehicle.Garages
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")

/**
 * Réglages (v0.43, rangés en v0.58, ADR 0036) : dix tuiles sur deux rangées (v0.69), chacune un seul
 * sujet, dans l'ordre Véhicules, Conduite, Voix, Annonces de Vera, Accueil et apparence, Téléphones
 * associés, Diagnostic, Sauvegarde, Internet et mises à jour, À propos. Il n'y a plus d'écran « Avancé ».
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
        binding.more.visibility = View.GONE
        binding.dock.bind(this, DockView.Destination.SETTINGS)
    }

    override fun onResume() {
        super.onResume()
        fillTiles(binding.tiles, tiles(), COLUMNS)
    }

    private fun tiles(): List<Tile> {
        val garage = Garages.garage.value
        val driver = garage.driver.firstName.ifBlank { getString(R.string.settings_hub_no_name) }
        return listOf(
            Tile(
                R.string.settings_tile_garage_title,
                R.drawable.ic_m_vehicle,
                getString(R.string.settings_tile_garage, garage.vehicle.name, driver),
            ) { open(GarageActivity::class.java) },
            Tile(R.string.settings_tile_driving, R.drawable.ic_m_gauge, drivingValue()) {
                open(DrivingSettingsActivity::class.java)
            },
            Tile(R.string.settings_tile_voice, R.drawable.ic_m_mic, getString(R.string.settings_value_voice)) {
                open(AudioSettingsActivity::class.java)
            },
            Tile(R.string.settings_tile_announce, R.drawable.ic_m_volume, announceValue()) {
                open(AnnouncementsActivity::class.java)
            },
            Tile(
                R.string.settings_tile_home,
                R.drawable.ic_m_home,
                getString(R.string.settings_value_home, getString(preferences.theme.label)),
            ) { open(ThemeSettingsActivity::class.java) },
            // v0.69 : Vera Mobile a sa tuile (maquette 11), elle était dans Diagnostic
            Tile(R.string.phones_title, R.drawable.ic_m_smartphone, phonesValue()) { open(PhonesActivity::class.java) },
            Tile(R.string.settings_tile_diagnostic, R.drawable.ic_m_wrench, trialsSummary(this)) {
                open(DiagnosticSettingsActivity::class.java)
            },
            // v0.58 : une seule tuile pour la sauvegarde sur clé et sur Google Drive
            Tile(R.string.backup_title, R.drawable.ic_m_restore, backupValue()) { open(BackupActivity::class.java) },
            Tile(R.string.settings_tile_online, R.drawable.ic_m_globe, onlineValue()) {
                open(OnlineSettingsActivity::class.java)
            },
            Tile(R.string.settings_tile_about, R.drawable.ic_m_file, getString(R.string.settings_value_about)) {
                open(AboutActivity::class.java)
            },
        )
    }

    private fun onOff(on: Boolean) = getString(if (on) R.string.settings_short_on else R.string.settings_short_off)

    private fun drivingValue(): String {
        val profile = VeraState.speedSettings.value.activeProfile
        return getString(
            R.string.settings_value_driving,
            getString(R.string.speed_profile_chip, profile.name, profile.limitKmh),
            onOff(preferences.drivingMode),
        )
    }

    private fun announceValue(): String {
        val p = preferences
        val all = listOf(
            p.seatbeltReminder,
            p.announceCalls,
            p.announceAir,
            p.tripReportAuto,
            p.checksReminder,
            p.breakReminder,
            p.bluetoothReminder,
        )
        return getString(R.string.settings_value_announce, all.count { it }, all.size)
    }

    private fun onlineValue(): String {
        val internet = onOff(preferences.internetAllowed)
        val available = preferences.availableVersion
        return if (available != null) {
            getString(R.string.settings_value_online_update, internet, available)
        } else {
            getString(R.string.settings_value_online, internet, BuildConfig.VERSION_NAME)
        }
    }

    /** v0.73 : « Bluetooth coupé » si un téléphone est associé et ne peut pas se relier. */
    private fun phonesValue(): String {
        val count = PairedPhones.list(this).count { !it.pending }
        val off = count > 0 && PhoneBluetooth.adapter(this)?.isEnabled != true
        val text = if (off) R.string.settings_hub_phones_bluetooth_off else R.string.settings_hub_phones_value
        return getString(text, count, SyncProtocol.MAX_PHONES)
    }

    private fun backupValue(): String = getString(R.string.settings_value_backup, usbValue(), driveValue())

    private fun usbValue(): String {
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

    private fun driveValue(): String = driveStatus(this)

    private fun open(target: Class<*>) = startActivity(Intent(this, target))

    private companion object {
        const val COLUMNS = 5
    }
}
