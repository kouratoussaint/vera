package com.fasosoft.vera.mobile.screens

import android.content.Context
import android.widget.Button
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.fasosoft.vera.mobile.AppPrefs
import com.fasosoft.vera.mobile.R
import com.fasosoft.vera.mobile.backup.BackupStore
import com.fasosoft.vera.mobile.backup.BackupWords
import com.fasosoft.vera.mobile.data.Ages
import com.fasosoft.vera.mobile.databinding.ViewNoteBinding
import com.fasosoft.vera.mobile.sound.Sound
import com.fasosoft.vera.mobile.ui.Icons
import com.fasosoft.vera.mobile.ui.Sheet

/**
 * La copie de la sauvegarde de Vera (lot M3, protocole 5) : sa date et sa taille ; « Rendre à Vera »
 * l'envoie à l'autoradio, qui la propose ensuite en notification (Vera ne restaure jamais seule) ;
 * « Enregistrer sur le téléphone » ou « Partager » pour la garder ailleurs (0.12). Le fichier reste
 * chiffré par le mot de passe de Vera. L'interrupteur « Copie automatique » est ici depuis 0.14.
 */
internal object BackupSheet {
    private const val TEXT_SP = 15f
    private const val LINE = 1.3f
    private const val ICON_DP = 20

    fun show(context: Context, actions: ScreenActions) {
        actions.play(Sound.SHEET)
        val sheet = Sheet(context, context.getString(R.string.backup_title))
        val saved = BackupStore.latest(context)
        val file = saved?.let {
            SavedFile(
                it.file,
                "application/octet-stream",
                R.drawable.ic_vm_file_backup,
                context.getString(R.string.backup_file_detail, BackupWords.size(it.size)),
            )
        }
        if (saved == null || file == null) {
            val text = TextView(context)
            text.textSize = TEXT_SP
            text.setTextColor(ContextCompat.getColor(context, R.color.vm_text_soft))
            text.setLineSpacing(0f, LINE)
            text.text = BackupWords.missing(BackupStore.reason(context))
            sheet.content.addView(text)
        } else {
            FileSheet.card(sheet, file)
            FileSheet.info(sheet, context.getString(R.string.backup_info_made), Ages.moment(saved.createdAt))
        }
        ViewNoteBinding.inflate(
            android.view.LayoutInflater.from(context),
            sheet.content,
            true,
        ).noteText.setText(R.string.backup_note)
        val prefs = AppPrefs(context)
        val auto = Setting(R.drawable.ic_vm_sync, R.string.backup_auto, R.string.backup_auto_detail)
        SettingRows.toggle(android.view.LayoutInflater.from(context), sheet.content, auto, prefs.backup) {
            actions.play(Sound.TAP)
            prefs.backup = it
            actions.refresh()
        }
        if (file == null) {
            sheet.save.idle(R.drawable.ic_vm_sync, R.string.backup_copy_now) {
                actions.play(Sound.TAP)
                sheet.dismiss()
                actions.link.check(asked = true)
            }
        } else {
            val back = sheet.outline(context.getString(R.string.backup_restore), R.drawable.ic_vm_sync) {}
            back.setOnClickListener { restore(context, back, actions) }
            FileSheet.buttons(sheet, file, actions::play, actions::toast)
        }
        sheet.show()
    }

    /** « Rendre à Vera » : le bouton dit l'envoi, puis la réponse de Vera. */
    private fun restore(context: Context, button: Button, actions: ScreenActions) {
        actions.play(Sound.TAP)
        button.isEnabled = false
        Icons.lead(button, null)
        button.setText(R.string.backup_sending)
        actions.link.restore { problem, stored ->
            val ok = stored?.ok == true
            button.isEnabled = !ok
            button.setText(if (ok) R.string.backup_received else R.string.backup_restore)
            Icons.lead(button, if (ok) R.drawable.ic_vm_done else R.drawable.ic_vm_sync, ICON_DP, R.color.vm_text)
            if (ok) {
                actions.play(Sound.SUCCESS)
                actions.toast(context.getString(R.string.toast_backup_sent))
            } else {
                actions.play(Sound.ERROR)
                actions.toast(problem?.let { context.getString(it.text) } ?: BackupWords.refused(stored?.reason))
            }
        }
    }
}
