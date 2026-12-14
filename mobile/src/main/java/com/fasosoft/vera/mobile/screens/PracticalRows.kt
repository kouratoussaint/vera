package com.fasosoft.vera.mobile.screens

import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.widget.LinearLayout
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.ScannerActivity
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.remote.DriveAccount
import com.fasosoft.vera.mobile.report.Sharing
import com.fasosoft.vera.mobile.sound.Sound

/**
 * Réglages › Pratique (lot M3, maquette MobileReglages) : rappels sur ce téléphone, copie de la
 * sauvegarde de Vera ([BackupSheet]), lecture à distance par Google Drive ([DriveSheet], lot M4),
 * boîtier OBD lu directement par le téléphone (0.9), rapport PDF pour le garagiste.
 */
internal object PracticalRows {
    fun fill(card: LinearLayout, inflater: LayoutInflater, actions: ScreenActions) {
        val context = card.context
        val prefs = AppPrefs(context)
        SettingRows.toggle(
            inflater,
            card,
            Setting(R.drawable.ic_vm_bell, R.string.settings_reminders, R.string.settings_reminders_detail),
            prefs.reminders,
        ) {
            actions.play(Sound.TAP)
            prefs.reminders = it
            if (it) actions.askNotifications()
        }
        SettingRows.toggle(
            inflater,
            card,
            Setting(R.drawable.ic_vm_backup, R.string.settings_backup_copy, R.string.settings_backup_copy_detail),
            prefs.backup,
        ) {
            actions.play(Sound.TAP)
            prefs.backup = it
        }
        val saved = BackupStore.latest(context)
        val value = saved?.let { Shown(Ages.moment(it.createdAt).substringBefore(" à"), pending = false) }
            ?: Shown(context.getString(R.string.backup_none_short), pending = false)
        SettingRows.value(inflater, card, Setting(R.drawable.ic_vm_file_backup, R.string.settings_backup), value) {
            BackupSheet.show(context, actions)
        }
        val drive = if (DriveAccount.linked(context)) R.string.drive_state_linked else R.string.drive_state_off
        val driveShown = Shown(context.getString(drive), pending = false)
        SettingRows.value(inflater, card, Setting(R.drawable.ic_vm_sync, R.string.settings_drive), driveShown) {
            DriveSheet.show(context, actions)
        }
        SettingRows.link(
            inflater,
            card,
            Setting(R.drawable.ic_vm_box_wifi, R.string.scanner_open, R.string.scanner_open_detail),
        ) {
            actions.play(Sound.TAP)
            context.startActivity(Intent(context, ScannerActivity::class.java))
        }
        SettingRows.link(
            inflater,
            card,
            Setting(R.drawable.ic_vm_file_pdf, R.string.settings_report, R.string.settings_report_detail),
        ) {
            actions.play(Sound.TAP)
            actions.toast(context.getString(R.string.report_making))
            val main = Handler(Looper.getMainLooper())
            Thread {
                val file = runCatching { Sharing.report(context) }.getOrNull()
                main.post {
                    if (file != null) ReportSheet.show(context, file, actions) else actions.play(Sound.ERROR)
                }
            }.start()
        }
    }
}
