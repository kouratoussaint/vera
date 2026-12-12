package com.fasosoft.vera.support

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.DeviceCode
import com.fasosoft.vera.core.support.DriveFile
import com.fasosoft.vera.core.support.TokenResult
import com.fasosoft.vera.core.support.UpkeepNotes
import com.fasosoft.vera.data.VeraPreferences
import com.fasosoft.vera.databinding.ActivityReadingBinding
import com.fasosoft.vera.ui.Reading
import com.fasosoft.vera.ui.VeraActivity
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Sauvegarde Google Drive (v0.47) : relier Drive avec un code tapé sur le téléphone, envoyer la
 * sauvegarde, restaurer depuis Drive, délier. Rien à taper sur l'autoradio.
 */
class DriveActivity : VeraActivity() {
    private lateinit var reading: Reading
    private var linking: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityReadingBinding.inflate(layoutInflater)
        setContentView(binding.root)
        reading = Reading(this, binding)
        reading.title(R.string.drive_title)
    }

    override fun onResume() {
        super.onResume()
        if (linking?.isActive != true) render()
    }

    private fun render() {
        reading.clear()
        val connected = DriveTokens.connected(this)
        val (state, color) = when {
            !DriveBackup.configured() -> R.string.drive_not_configured to R.attr.veraWarning
            !Online.allowed(this) -> R.string.drive_no_internet to R.attr.veraWarning
            !BackupKeys.isSet(this) -> R.string.drive_no_password to R.attr.veraWarning
            connected -> R.string.drive_connected to R.attr.veraPositive
            else -> R.string.drive_not_connected to R.attr.veraTextSecondary
        }
        reading.row(getString(R.string.drive_title), getString(state), color)
        DriveTokens.lastUpload(this)?.let {
            val day = it.atZone(ZoneId.systemDefault())
            val ago = UpkeepNotes.ago(UpkeepNotes.daysSince(day.toLocalDate(), LocalDate.now()) ?: 0)
            reading.row(getString(R.string.drive_last), "${DATE.format(day)} ($ago)")
        }
        when {
            !DriveBackup.configured() -> reading.action(R.string.drive_back) { finish() }
            // v0.60 : internet s'autorise d'ici, avec la même confirmation
            !Online.allowed(this) -> reading.action(R.string.internet_turn_on) {
                confirmInternet {
                    VeraPreferences(this).internetAllowed = true
                    DiagnosticLog.info(Area.MAJ, "Internet : autorisé par le conducteur (écran Drive)")
                    render()
                }
            }
            !BackupKeys.isSet(this) -> reading.action(R.string.drive_backup_screen) { finish() }
            connected -> {
                reading.action(R.string.drive_upload) { upload() }
                reading.row(getString(R.string.drive_restore), getString(R.string.drive_restore_detail))
                    .setOnClickListener { chooseRestore() }
                reading.row(getString(R.string.drive_disconnect), getString(R.string.drive_disconnect_detail))
                    .setOnClickListener { disconnect() }
            }
            else -> reading.action(R.string.drive_connect) { link() }
        }
        reading.section(getString(R.string.drive_how))
        resources.getStringArray(R.array.drive_how_items).forEach { reading.paragraph("•  $it") }
    }

    /** Demande un code, l'affiche en grand, puis attend que le conducteur l'ait tapé sur son téléphone. */
    private fun link() {
        linking = lifecycleScope.launch {
            val code = DriveBackup.requestCode(this@DriveActivity)
            if (code == null) {
                toast(R.string.drive_unreachable)
                render()
                return@launch
            }
            showCode(code)
            var wait = code.intervalSeconds
            val end = System.currentTimeMillis() + code.expiresInSeconds * MS
            var result: TokenResult = TokenResult.Pending
            while (System.currentTimeMillis() < end &&
                (result == TokenResult.Pending || result == TokenResult.SlowDown)
            ) {
                delay(wait * MS)
                result = DriveBackup.poll(this@DriveActivity, code)
                if (result == TokenResult.SlowDown) wait += SLOW_DOWN_S
            }
            if (result !is TokenResult.Granted) toast(R.string.drive_link_failed)
            render()
            if (DriveTokens.connected(this@DriveActivity)) upload()
        }
    }

    private fun showCode(code: DeviceCode) {
        reading.clear()
        reading.action(R.string.follow_up_cancel) {
            linking?.cancel()
            render()
        }
        reading.section(getString(R.string.drive_code_title))
        reading.paragraph(getString(R.string.drive_code_step1, code.verificationUrl.removePrefix("https://")))
        reading.code(code.userCode)
        reading.paragraph(getString(R.string.drive_code_step2))
    }

    private fun upload() = lifecycleScope.launch {
        toast(R.string.drive_sending)
        val message = when (DriveBackup.upload(this@DriveActivity)) {
            DriveResult.DONE -> R.string.drive_sent
            DriveResult.NO_PASSWORD -> R.string.drive_no_password
            DriveResult.NO_INTERNET -> R.string.drive_no_internet
            else -> R.string.drive_send_failed
        }
        toast(message)
        render()
    }

    /** Liste les sauvegardes sur Drive ; celle choisie est téléchargée puis restaurée avec le mot de passe. */
    private fun chooseRestore() = lifecycleScope.launch {
        val files = DriveBackup.list(this@DriveActivity)
        if (files.isNullOrEmpty()) {
            toast(if (files == null) R.string.drive_unreachable else R.string.drive_none)
            return@launch
        }
        AlertDialog.Builder(this@DriveActivity)
            .setTitle(R.string.drive_restore)
            .setItems(files.map(DriveFile::name).toTypedArray()) { _, which -> restore(files[which]) }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun restore(file: DriveFile) = lifecycleScope.launch {
        val local = DriveBackup.download(this@DriveActivity, file)
        if (local == null) {
            toast(R.string.drive_unreachable)
            return@launch
        }
        startActivity(
            Intent(this@DriveActivity, BackupActivity::class.java).putExtra(BackupActivity.EXTRA_FILE, local.path),
        )
    }

    private fun disconnect() {
        AlertDialog.Builder(this)
            .setMessage(R.string.drive_disconnect_confirm)
            .setPositiveButton(R.string.drive_disconnect) { _, _ ->
                lifecycleScope.launch {
                    DriveBackup.disconnect(this@DriveActivity)
                    render()
                }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private companion object {
        const val MS = 1_000L
        const val SLOW_DOWN_S = 5
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE d MMMM 'à' HH'h'mm", Locale.FRENCH)
    }
}
