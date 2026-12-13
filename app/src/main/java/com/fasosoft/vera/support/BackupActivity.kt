package com.fasosoft.vera.support

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import com.fasosoft.vera.R
import com.fasosoft.vera.core.support.Area
import com.fasosoft.vera.core.support.BackupError
import com.fasosoft.vera.core.support.BackupException
import com.fasosoft.vera.core.support.BackupFiles
import com.fasosoft.vera.core.support.BackupFormat
import com.fasosoft.vera.core.support.BackupKey
import com.fasosoft.vera.core.support.PasswordReminder
import com.fasosoft.vera.databinding.ActivityBackupBinding
import com.fasosoft.vera.databinding.DialogPasswordBinding
import com.fasosoft.vera.ui.DockView
import com.fasosoft.vera.ui.TypingGuard
import com.fasosoft.vera.ui.VeraActivity
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Sauvegarde chiffrée (F30) : mot de passe, sauvegarde immédiate ou dans un fichier choisi, et
 * restauration, par exemple sur un second autoradio.
 */
class BackupActivity : VeraActivity() {
    private lateinit var binding: ActivityBackupBinding

    private val saveElsewhere =
        registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) {
            it?.let(::saveTo)
        }
    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { load { contentResolver.openInputStream(it)?.use { input -> input.readBytes() } } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBackupBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.dock.bind(this, DockView.Destination.SETTINGS)
        binding.password.setOnClickListener { choosePassword() }
        binding.backupNow.setOnClickListener { backup { Backups.toRemovable(this) } }
        binding.backupSend.setOnClickListener { share(this, ShareKind.BACKUP) }
        binding.backupElsewhere.setOnClickListener {
            if (BackupKeys.isSet(
                    this,
                )
            ) {
                // v0.30 : sans sélecteur de fichiers, sauvegarde sur la clé
                if (!saveElsewhere.tryLaunch(BackupFiles.name(LocalDate.now()))) backup { Backups.toRemovable(this) }
            } else {
                toast(R.string.backup_no_password)
            }
        }
        binding.restore.setOnClickListener { chooseBackup() }
        binding.checkPassword.setOnClickListener { PasswordCheckDialog.show(this) { render() } }
        // v0.47 : Google Drive ; une sauvegarde téléchargée de Drive arrive ici pour être restaurée
        binding.drive.setOnClickListener { startActivity(Intent(this, DriveActivity::class.java)) }
        intent.getStringExtra(EXTRA_FILE)?.takeIf {
            savedInstanceState == null
        }?.let { path -> load { File(path).readBytes() } }
        binding.stop.setOnClickListener {
            AlertDialog.Builder(this)
                .setMessage(R.string.backup_stop_confirm)
                .setPositiveButton(R.string.backup_stop) { _, _ ->
                    BackupKeys.clear(this)
                    render()
                }
                .setNegativeButton(R.string.follow_up_cancel, null)
                .show()
        }
    }

    override fun onResume() {
        super.onResume()
        render()
        binding.drive.text = driveButton(this)
    }

    private fun render() {
        val set = BackupKeys.isSet(this)
        val last = BackupKeys.last(this)?.let { (at, place) ->
            getString(R.string.backup_status_last, DATE_TIME.format(at.atZone(ZoneId.systemDefault())), place)
        } ?: getString(R.string.backup_status_never)
        val storages = Backups.removableDirs(this).map { Backups.volumeName(this, it) }
        val storage = storages.takeIf { it.isNotEmpty() }
            ?.let { getString(R.string.backup_status_storage, it.joinToString()) }
            ?: getString(R.string.backup_status_no_storage)
        // v0.45 : rappel du mot de passe tous les 30 jours
        val reminder = PasswordChecks.lastCheck(this)
            ?.let { PasswordReminder.daysSince(it, System.currentTimeMillis()) }
            ?.let { days -> resources.getQuantityString(R.plurals.backup_check_due, days.toInt(), days.toInt()) }
            ?: getString(R.string.backup_check_never)
        binding.status.text = listOfNotNull(
            getString(if (set) R.string.backup_status_on else R.string.backup_status_off),
            last,
            storage,
            reminder.takeIf { PasswordChecks.due(this) },
        ).joinToString("\n")
        binding.checkPassword.visibility = if (set) View.VISIBLE else View.GONE
        binding.password.setText(if (set) R.string.backup_change_password else R.string.backup_set_password)
        binding.stop.visibility = if (set) View.VISIBLE else View.GONE
    }

    private fun choosePassword() {
        val view = DialogPasswordBinding.inflate(layoutInflater)
        val builder = AlertDialog.Builder(this)
            .setTitle(R.string.backup_set_password)
            .setView(view.root)
            .setPositiveButton(R.string.follow_up_save) { _, _ ->
                val password = view.password.text.toString().toCharArray()
                val confirm = view.confirm.text.toString().toCharArray()
                when {
                    !BackupFormat.isValidPassword(password) -> toast(R.string.backup_password_short)
                    !password.contentEquals(confirm) -> toast(R.string.backup_password_mismatch)
                    else -> savePassword(password)
                }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(this, builder)
    }

    private fun savePassword(password: CharArray) = lifecycleScope.launch {
        toast(R.string.backup_working)
        val key = withContext(Dispatchers.Default) { BackupFormat.newKey(password) }
        password.fill(' ')
        BackupKeys.save(this@BackupActivity, key)
        PasswordChecks.mark(this@BackupActivity)
        DiagnosticLog.info(Area.APP, "Mot de passe de sauvegarde choisi")
        toast(R.string.backup_password_saved)
        render()
    }

    private fun saveTo(uri: Uri) = backup {
        contentResolver.openOutputStream(uri)?.use { Backups.toStream(this, it, uri.lastPathSegment.orEmpty()) }
            ?: BackupResult.FAILED
    }

    private fun backup(block: suspend () -> BackupResult) = lifecycleScope.launch {
        toast(R.string.backup_working)
        val result = try {
            block()
        } catch (error: IOException) {
            DiagnosticLog.error(Area.APP, "Sauvegarde impossible", error)
            BackupResult.FAILED
        }
        toast(
            when (result) {
                BackupResult.DONE -> R.string.backup_done
                BackupResult.NO_PASSWORD -> R.string.backup_no_password
                BackupResult.NO_STORAGE -> R.string.backup_no_storage
                BackupResult.FAILED -> R.string.backup_failed
            },
        )
        render()
    }

    /** Les sauvegardes du dossier de Vera sur la clé d'abord, puis n'importe quel fichier. */
    private fun chooseBackup() {
        val found = BackupRestore.found(this)
        if (found.isEmpty()) {
            openBackup.orExplain(this)
            return
        }
        val labels = found.map(File::getName) + getString(R.string.backup_other_file)
        AlertDialog.Builder(this)
            .setTitle(R.string.backup_choose)
            .setItems(labels.toTypedArray()) { _, which ->
                found.getOrNull(which)?.let { file -> load { file.readBytes() } } ?: openBackup.orExplain(this)
            }
            .show()
    }

    private fun load(read: () -> ByteArray?) = lifecycleScope.launch {
        val data = withContext(Dispatchers.IO) { runCatching(read).getOrNull() }
        if (data == null) {
            toast(R.string.vehicle_file_error)
            return@launch
        }
        val view = DialogPasswordBinding.inflate(layoutInflater)
        view.confirm.visibility = View.GONE
        val builder = AlertDialog.Builder(this@BackupActivity)
            .setTitle(R.string.backup_restore_password)
            .setView(view.root)
            .setPositiveButton(R.string.backup_restore) { _, _ ->
                decrypt(data, view.password.text.toString().toCharArray())
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
        TypingGuard.show(this@BackupActivity, builder)
    }

    private fun decrypt(data: ByteArray, password: CharArray) = lifecycleScope.launch {
        toast(R.string.backup_working)
        val result = withContext(Dispatchers.Default) {
            runCatching { BackupFormat.decrypt(data, password) }.also { password.fill(' ') }
        }
        result.onSuccess { (files, key) ->
            confirmRestore(files.filterKeys(BackupFormat::restorable), key)
        }.onFailure { error ->
            val reason = (error as? BackupException)?.reason
            DiagnosticLog.warn(Area.APP, "Restauration refusée : ${reason ?: error.javaClass.simpleName}")
            toast(
                when (reason) {
                    BackupError.NOT_A_BACKUP -> R.string.backup_not_a_backup
                    BackupError.UNSAFE_CONTENT -> R.string.backup_unsafe
                    else -> R.string.backup_wrong_password
                },
            )
        }
    }

    private fun confirmRestore(files: Map<String, ByteArray>, key: BackupKey) {
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.backup_restore_confirm, files.size))
            .setPositiveButton(R.string.backup_restore_go) { _, _ ->
                lifecycleScope.launch {
                    withContext(Dispatchers.IO) { BackupRestore.stage(this@BackupActivity, files) }
                    // Les sauvegardes automatiques reprennent avec le même mot de passe
                    BackupKeys.save(this@BackupActivity, key)
                    DiagnosticLog.info(Area.APP, "Restauration de ${files.size} fichiers au redémarrage")
                    BackupRestore.restart(this@BackupActivity)
                }
            }
            .setNegativeButton(R.string.follow_up_cancel, null)
            .show()
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    companion object {
        /** v0.47 : chemin d'une sauvegarde à restaurer (téléchargée de Google Drive). */
        const val EXTRA_FILE = "file"
        private val DATE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMMM yyyy 'à' HH:mm", Locale.FRENCH)
    }
}

/** Sans sélecteur de fichiers (autoradio), seules les sauvegardes du dossier de Vera sont lisibles. */
private fun ActivityResultLauncher<Array<String>>.orExplain(context: Context) {
    if (!tryLaunch(arrayOf("*/*"))) Toast.makeText(context, R.string.backup_no_picker, Toast.LENGTH_LONG).show()
}
