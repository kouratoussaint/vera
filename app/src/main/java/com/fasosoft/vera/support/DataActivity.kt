package com.fasosoft.vera.support

import android.Manifest
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.phone.PairedPhones
import com.fasosoft.vera.service.VeraState
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.SystemScreens
import com.fasosoft.vera.ui.VeraActivity
import com.fasosoft.vera.vehicle.Garages

/** Une autorisation : son nom, à quoi elle sert, et si elle est accordée. */
private class Permission(val name: Int, val why: Int, val granted: Boolean)

/**
 * « Tes données » (v0.45) : ce que Vera garde (sur l'autoradio seulement), ce qu'elle ne garde
 * jamais, chaque autorisation et à quoi elle sert, et « Tout effacer ».
 */
class DataActivity : VeraActivity() {
    private lateinit var reading: Reading

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding)
        reading.title(R.string.data_title)
        reading.action(R.string.data_erase) { confirmErase() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        reading.clear()
        reading.section(getString(R.string.data_kept))
        kept().forEach { (title, detail) -> reading.row(title, detail) }
        // v0.62 : positions des trajets, au choix du conducteur, effaçables d'ici
        positionsRow(reading, ::render)
        reading.section(getString(R.string.data_never))
        resources.getStringArray(R.array.data_never_items).forEach { reading.paragraph("•  $it") }
        // v0.46 : internet, coupé par défaut
        val internet = VeraPreferences(this).internetAllowed
        reading.paragraph("•  " + getString(if (internet) R.string.data_internet_on else R.string.data_internet_off))
        reading.section(getString(R.string.data_permissions))
        permissions().forEach { permission ->
            val state = getString(if (permission.granted) R.string.data_granted else R.string.data_refused)
            reading.row(
                getString(permission.name),
                "$state · ${getString(permission.why)}",
                if (permission.granted) R.attr.veraPositive else R.attr.veraTextSecondary,
            ).setOnClickListener { appSettings() }
        }
        reading.row(
            getString(R.string.internet_title),
            getString(if (internet) R.string.internet_tile_on else R.string.internet_tile_off),
            if (internet) R.attr.veraPositive else R.attr.veraTextSecondary,
        ).setOnClickListener { startActivity(Intent(this, InternetActivity::class.java)) }
        reading.paragraph(getString(R.string.data_permissions_change))
        reading.section(getString(R.string.data_erase))
        reading.paragraph(getString(R.string.data_erase_explain))
    }

    private fun kept(): List<Pair<String, String>> {
        val followUp = VeraState.followUp.snapshot.value?.followUp
        val garage = Garages.garage.value
        // v0.47 : la liaison Google Drive, si elle existe
        val drive = (getString(R.string.drive_title) to getString(R.string.data_kept_drive))
            .takeIf { DriveTokens.connected(this) }
        // v0.67 : téléphones associés à Vera Mobile
        val phones = PairedPhones.list(this).count { !it.pending }
            .takeIf { it > 0 }
            ?.let { getString(R.string.phones_title) to getString(R.string.data_kept_phones_value, it) }
        return listOfNotNull(
            getString(R.string.data_kept_followup) to
                getString(R.string.data_kept_followup_value, VeraState.followUp.log.value.size),
            getString(R.string.data_kept_fuel) to getString(R.string.data_count, followUp?.fuel?.size ?: 0),
            getString(R.string.data_kept_trips) to
                getString(R.string.data_kept_trips_value, VeraState.followUp.trips.value.size),
            getString(R.string.data_kept_garage) to
                getString(R.string.data_kept_garage_value, garage.vehicles.size, garage.drivers.size),
            getString(R.string.data_kept_settings) to getString(R.string.data_kept_settings_value),
            getString(R.string.data_kept_log) to getString(R.string.data_kept_log_value),
            getString(R.string.data_kept_backup) to getString(
                if (BackupKeys.isSet(this)) R.string.data_kept_backup_on else R.string.data_kept_backup_off,
            ),
            drive,
            phones,
        )
    }

    private fun permissions(): List<Permission> = listOfNotNull(
        Permission(
            R.string.data_perm_location,
            R.string.data_perm_location_why,
            granted(Manifest.permission.ACCESS_FINE_LOCATION),
        ),
        Permission(R.string.data_perm_mic, R.string.data_perm_mic_why, granted(Manifest.permission.RECORD_AUDIO)),
        Permission(R.string.data_perm_notifications, R.string.data_perm_notifications_why, notificationsAllowed()),
        Permission(R.string.data_perm_bluetooth, R.string.data_perm_bluetooth_why, bluetoothAllowed()),
        Permission(R.string.data_perm_settings, R.string.data_perm_settings_why, Settings.System.canWrite(this)),
        // v0.67 : bandeau d'alerte par-dessus les autres applis
        Permission(R.string.data_perm_overlay, R.string.data_perm_overlay_why, Settings.canDrawOverlays(this)),
        Permission(
            R.string.data_perm_install,
            R.string.data_perm_install_why,
            packageManager.canRequestPackageInstalls(),
        ),
    )

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private fun notificationsAllowed() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || granted(Manifest.permission.POST_NOTIFICATIONS)

    private fun bluetoothAllowed() =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || granted(Manifest.permission.BLUETOOTH_CONNECT)

    private fun appSettings() = SystemScreens.open(
        this,
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
    )

    /** Tout effacer : confirmé, avec la sauvegarde proposée d'abord ; Vera se ferme ensuite. */
    private fun confirmErase() {
        AlertDialog.Builder(this)
            .setTitle(R.string.data_erase_title)
            .setMessage(R.string.data_erase_confirm)
            .setPositiveButton(R.string.data_erase) { _, _ ->
                DiagnosticLog.info(Area.APP, "Tout effacer : demandé par le conducteur")
                getSystemService(ActivityManager::class.java)?.clearApplicationUserData()
            }
            .setNeutralButton(R.string.data_backup_first) { _, _ ->
                startActivity(Intent(this, BackupActivity::class.java))
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }
}
