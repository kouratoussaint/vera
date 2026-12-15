package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.content.Intent
import android.view.LayoutInflater
import android.widget.LinearLayout
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.LinkTestActivity
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.remote.DriveAccount
import com.fasosoft.vera.mobile.sound.Sound

/**
 * Réglages, rangés en 0.14 (Dev Vera Mobile, planche MobileReglagesRanges) : l'essai sous la carte
 * de liaison, les Outils (boîtier OBD, moteur et clim, rapport), Sauvegarde et données (une seule
 * ligne pour la sauvegarde : la copie automatique est dans sa fenêtre ; Google Drive ; lieux des
 * trajets). Une icône différente par ligne.
 */
internal object PracticalRows {
    fun linkTools(card: LinearLayout, inflater: LayoutInflater, actions: ScreenActions) {
        val context = card.context
        val test = Setting(R.drawable.ic_vm_pulse, R.string.settings_test, R.string.settings_test_detail)
        SettingRows.link(inflater, card, test) {
            actions.play(Sound.TAP)
            context.startActivity(Intent(context, LinkTestActivity::class.java))
        }
    }

    fun tools(card: LinearLayout, inflater: LayoutInflater, actions: ScreenActions) {
        val context = card.context
        SettingRows.link(
            inflater,
            card,
            Setting(R.drawable.ic_vm_box_wifi, R.string.scanner_open, R.string.scanner_open_detail),
        ) {
            ToolActions.scanner(context, actions)
        }
        SettingRows.link(
            inflater,
            card,
            Setting(R.drawable.ic_vm_engine_block, R.string.settings_engine, R.string.settings_engine_detail),
        ) {
            ToolActions.engine(context, actions)
        }
        SettingRows.link(
            inflater,
            card,
            Setting(R.drawable.ic_vm_file_pdf, R.string.settings_report, R.string.settings_report_detail),
        ) {
            ToolActions.report(context, actions)
        }
    }

    fun data(card: LinearLayout, inflater: LayoutInflater, actions: ScreenActions) {
        val context = card.context
        val prefs = AppPrefs(context)
        val detail = if (prefs.backup) R.string.settings_backup_auto_on else R.string.settings_backup_auto_off
        SettingRows.value(
            inflater,
            card,
            Setting(R.drawable.ic_vm_file_backup, R.string.settings_backup, detail),
            Shown(backupDate(context), pending = false),
        ) { ToolActions.backup(context, actions) }
        val drive = if (DriveAccount.linked(context)) R.string.drive_state_linked else R.string.drive_state_off
        val driveShown = Shown(context.getString(drive), pending = false)
        SettingRows.value(inflater, card, Setting(R.drawable.ic_vm_cloud, R.string.settings_drive), driveShown) {
            DriveSheet.show(context, actions)
        }
        val export = Setting(R.drawable.ic_vm_file_csv, R.string.export_title, R.string.export_setting_detail)
        SettingRows.link(inflater, card, export) { ExportSheet.show(context, actions) }
        SettingRows.toggle(
            inflater,
            card,
            Setting(R.drawable.ic_vm_place, R.string.settings_places, R.string.settings_places_detail),
            prefs.places,
        ) {
            actions.play(Sound.TAP)
            prefs.places = it
        }
    }

    /** « 13 déc. » : jour de la dernière copie de la sauvegarde, ou « Pas encore ». */
    fun backupDate(context: Context): String = BackupStore.latest(context)
        ?.let { Ages.moment(it.createdAt).substringBefore(" à") }
        ?: context.getString(R.string.backup_none_short)
}
